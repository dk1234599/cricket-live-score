// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.repository

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.PlayerProfile
import com.cricketlivescore.data.model.PlayerSearchItem
import com.cricketlivescore.data.model.mergeMatchSources
import com.cricketlivescore.data.model.sortMatchesSmartly
import java.util.Locale

interface CricketRepository {
    suspend fun getCurrentMatches(
        server: DataSourceServer = DataSourceServer.AUTO_MERGE,
        forceRefresh: Boolean = false
    ): ApiResult<MatchesResult>

    suspend fun getMatchScorecard(
        matchId: String,
        isLive: Boolean = false,
        forceRefresh: Boolean = false
    ): ApiResult<MatchScorecard> = ApiResult.Error(ApiError.ApiFailure("Scorecard unavailable"))

    suspend fun getMatchCommentary(
        matchId: String,
        isLive: Boolean = false,
        forceRefresh: Boolean = false
    ): ApiResult<com.cricketlivescore.data.model.MatchCommentary> =
        ApiResult.Error(ApiError.ApiFailure("Commentary unavailable"))

    suspend fun searchPlayers(
        query: String
    ): ApiResult<List<PlayerSearchItem>> = ApiResult.Success(emptyList())

    suspend fun getPlayerInfo(
        playerId: String
    ): ApiResult<PlayerProfile> = ApiResult.Error(ApiError.ApiFailure("Player profile unavailable"))
}

/**
 * Fetches match data from CricketData.org using paginated `/v1/currentMatches`
 * and `/v1/cricScore` as backup/merge source, plus on-demand `/v1/match_scorecard`,
 * `/v1/players`, and `/v1/players_info` with in-memory TTL caching to conserve the
 * 100 hits/day free quota.
 */
class NetworkCricketRepository(
    private val apiClient: CricketApiClient,
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : CricketRepository {

    private data class CachedEntry<T>(
        val value: T,
        val storedAtMillis: Long
    )

    private val matchesCache = mutableMapOf<DataSourceServer, CachedEntry<MatchesResult>>()
    private val scorecardCache = mutableMapOf<String, CachedEntry<MatchScorecard>>()
    private val commentaryCache = mutableMapOf<String, CachedEntry<com.cricketlivescore.data.model.MatchCommentary>>()
    private val playerSearchCache = mutableMapOf<String, CachedEntry<List<PlayerSearchItem>>>()
    private val playerInfoCache = mutableMapOf<String, CachedEntry<PlayerProfile>>()

    override suspend fun getCurrentMatches(
        server: DataSourceServer,
        forceRefresh: Boolean
    ): ApiResult<MatchesResult> {
        val now = clockMillis()
        val cached = matchesCache[server]
        if (!forceRefresh && cached != null && (now - cached.storedAtMillis) < cacheTtlMillis) {
            return ApiResult.Success(cached.value.copy(fromCache = true))
        }

        val freshResult = when (server) {
            DataSourceServer.PRIMARY -> {
                when (val primary = apiClient.fetchCurrentMatchesPaginated(maxPages = 2)) {
                    is ApiResult.Success -> primary
                    is ApiResult.Error -> {
                        if (primary.error is ApiError.MissingApiKey ||
                            primary.error is ApiError.QuotaExceeded
                        ) {
                            primary
                        } else {
                            when (val backup = apiClient.fetchCricScore()) {
                                is ApiResult.Success -> ApiResult.Success(
                                    backup.value.copy(activeSourceLabel = "Backup (cricScore fallback)")
                                )
                                is ApiResult.Error -> primary
                            }
                        }
                    }
                }
            }

            DataSourceServer.BACKUP -> apiClient.fetchCricScore()

            DataSourceServer.AUTO_MERGE -> {
                val primary = apiClient.fetchCurrentMatchesPaginated(maxPages = 2)
                if (primary is ApiResult.Error &&
                    (primary.error is ApiError.MissingApiKey ||
                        primary.error is ApiError.QuotaExceeded)
                ) {
                    return primary
                }

                val backup = apiClient.fetchCricScore()
                when {
                    primary is ApiResult.Success && backup is ApiResult.Success -> {
                        val merged = mergeMatchSources(primary.value.matches, backup.value.matches)
                        val quota = backup.value.quota ?: primary.value.quota
                        ApiResult.Success(
                            MatchesResult(
                                matches = sortMatchesSmartly(merged, clockMillis()),
                                quota = quota,
                                activeSourceLabel = "Auto (currentMatches + cricScore)"
                            )
                        )
                    }
                    primary is ApiResult.Success -> primary
                    backup is ApiResult.Success -> ApiResult.Success(
                        backup.value.copy(activeSourceLabel = "Backup (cricScore fallback)")
                    )
                    else -> primary
                }
            }
        }

        if (freshResult is ApiResult.Success) {
            matchesCache[server] = CachedEntry(value = freshResult.value, storedAtMillis = clockMillis())
        }
        return freshResult
    }

    override suspend fun getMatchScorecard(
        matchId: String,
        isLive: Boolean,
        forceRefresh: Boolean
    ): ApiResult<MatchScorecard> {
        val now = clockMillis()
        val ttl = if (isLive) LIVE_SCORECARD_TTL_MS else FINISHED_SCORECARD_TTL_MS
        val cached = scorecardCache[matchId]
        if (!forceRefresh && cached != null && (now - cached.storedAtMillis) < ttl) {
            return ApiResult.Success(cached.value.copy(fromCache = true))
        }

        val fresh = apiClient.fetchMatchScorecard(matchId)
        if (fresh is ApiResult.Success) {
            scorecardCache[matchId] = CachedEntry(value = fresh.value, storedAtMillis = clockMillis())
        }
        return fresh
    }

    override suspend fun getMatchCommentary(
        matchId: String,
        isLive: Boolean,
        forceRefresh: Boolean
    ): ApiResult<com.cricketlivescore.data.model.MatchCommentary> {
        val now = clockMillis()
        val ttl = if (isLive) LIVE_COMMENTARY_TTL_MS else FINISHED_SCORECARD_TTL_MS
        val cached = commentaryCache[matchId]
        if (!forceRefresh && cached != null && (now - cached.storedAtMillis) < ttl) {
            return ApiResult.Success(cached.value.copy(fromCache = true))
        }

        val fresh = apiClient.fetchMatchCommentary(matchId)
        if (fresh is ApiResult.Success) {
            commentaryCache[matchId] = CachedEntry(value = fresh.value, storedAtMillis = clockMillis())
        }
        return fresh
    }

    override suspend fun searchPlayers(query: String): ApiResult<List<PlayerSearchItem>> {
        val key = query.trim().lowercase(Locale.US)
        if (key.length < 2) return ApiResult.Success(emptyList())

        val now = clockMillis()
        val cached = playerSearchCache[key]
        if (cached != null && (now - cached.storedAtMillis) < PLAYER_CACHE_TTL_MS) {
            return ApiResult.Success(cached.value)
        }

        val fresh = apiClient.searchPlayers(query.trim())
        if (fresh is ApiResult.Success) {
            playerSearchCache[key] = CachedEntry(value = fresh.value, storedAtMillis = clockMillis())
        }
        return fresh
    }

    override suspend fun getPlayerInfo(playerId: String): ApiResult<PlayerProfile> {
        val key = playerId.trim()
        if (key.isEmpty()) return ApiResult.Error(ApiError.ApiFailure("No CricAPI player ID available."))

        val now = clockMillis()
        val cached = playerInfoCache[key]
        if (cached != null && (now - cached.storedAtMillis) < PLAYER_CACHE_TTL_MS) {
            return ApiResult.Success(cached.value)
        }

        val fresh = apiClient.fetchPlayerInfo(key)
        if (fresh is ApiResult.Success) {
            playerInfoCache[key] = CachedEntry(value = fresh.value, storedAtMillis = clockMillis())
        }
        return fresh
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 3L * 60L * 1000L // 3 minutes
        const val LIVE_SCORECARD_TTL_MS = 2L * 60L * 1000L // 2 minutes for live scorecard
        const val LIVE_COMMENTARY_TTL_MS = 90L * 1000L // 90 seconds for live ball-by-ball
        const val FINISHED_SCORECARD_TTL_MS = 30L * 60L * 1000L // 30 minutes for completed scorecard
        const val PLAYER_CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes for player searches/profiles
    }
}
