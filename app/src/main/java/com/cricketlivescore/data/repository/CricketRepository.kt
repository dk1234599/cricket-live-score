// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.repository

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.api.EspnLiveScoresRssClient
import com.cricketlivescore.data.model.ActiveApiSource
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.MatchCommentary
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

    suspend fun loadMoreMatches(
        offset: Int,
        server: DataSourceServer = DataSourceServer.AUTO_MERGE
    ): ApiResult<MatchesResult> = ApiResult.Error(ApiError.ApiFailure("No more matches available."))

    suspend fun getMatchScorecard(
        matchId: String,
        isLive: Boolean = false,
        forceRefresh: Boolean = false
    ): ApiResult<MatchScorecard> = ApiResult.Error(ApiError.ApiFailure("Scorecard unavailable"))

    suspend fun getMatchCommentary(
        matchId: String,
        isLive: Boolean = false,
        forceRefresh: Boolean = false
    ): ApiResult<MatchCommentary> = ApiResult.Error(ApiError.ApiFailure("Commentary unavailable"))

    suspend fun searchPlayers(
        query: String
    ): ApiResult<List<PlayerSearchItem>> = ApiResult.Success(emptyList())

    suspend fun getPlayerInfo(
        playerId: String
    ): ApiResult<PlayerProfile> = ApiResult.Error(ApiError.ApiFailure("Player profile unavailable"))

    fun getAllStaticMatchInfo(): Map<String, com.cricketlivescore.data.model.MatchStaticInfo> = emptyMap()

    fun saveStaticMatchInfo(info: com.cricketlivescore.data.model.MatchStaticInfo) = Unit

    suspend fun getMatchSquad(matchId: String): ApiResult<com.cricketlivescore.data.model.MatchSquad> =
        ApiResult.Error(ApiError.ApiFailure("Squad unavailable"))

    fun getArchivedMatchCount(): Int = 0

    fun getArchivedScorecardCount(): Int = 0
}

/**
 * Quota-saving repository with:
 * - Persistent SharedPreferences cache (3-min TTL for matches/scorecards/commentary -> 0 API hits on tab switches/reopens)
 * - Single-page default fetch (never fires offset=25 automatically; only via explicit [loadMoreMatches])
 * - Primary -> Backup API key failover handled transparently inside [CricketApiClient]
 * - Zero-API-key ESPNcricinfo live scores RSS fallback + stale cache preservation with amber notice banner
 */
class NetworkCricketRepository(
    private val apiClient: CricketApiClient,
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val localCache: LocalCricketCache = NoOpLocalCricketCache,
    private val rssClient: EspnLiveScoresRssClient = EspnLiveScoresRssClient(),
    private val archive: PermanentMatchArchive = NoOpPermanentMatchArchive
) : CricketRepository {

    private data class CachedEntry<T>(
        val value: T,
        val storedAtMillis: Long
    )

    private val matchesCache = mutableMapOf<DataSourceServer, CachedEntry<MatchesResult>>()
    private val scorecardCache = mutableMapOf<String, CachedEntry<MatchScorecard>>()
    private val commentaryCache = mutableMapOf<String, CachedEntry<MatchCommentary>>()
    private val playerSearchCache = mutableMapOf<String, CachedEntry<List<PlayerSearchItem>>>()
    private val playerInfoCache = mutableMapOf<String, CachedEntry<PlayerProfile>>()

    private fun mergeWithArchive(incoming: List<com.cricketlivescore.data.model.CricketMatch>): List<com.cricketlivescore.data.model.CricketMatch> {
        val now = clockMillis()
        archive.saveMatches(incoming, now)
        val archivedResults = archive.loadAllMatches()
            .filter { it.lifecycle == com.cricketlivescore.data.model.MatchLifecycle.RESULT }
        if (archivedResults.isEmpty()) return sortMatchesSmartly(incoming, now)
        val merged = LinkedHashMap<String, com.cricketlivescore.data.model.CricketMatch>()
        incoming.forEach { m ->
            val arch = archive.loadMatch(m.id)
            merged[m.id] = mergeArchivedMatch(arch, m)
        }
        archivedResults.forEach { arch ->
            if (!merged.containsKey(arch.id)) {
                merged[arch.id] = arch
            }
        }
        return sortMatchesSmartly(merged.values.toList(), now)
    }

    override suspend fun getCurrentMatches(
        server: DataSourceServer,
        forceRefresh: Boolean
    ): ApiResult<MatchesResult> {
        val now = clockMillis()
        val memEntry = matchesCache[server]
            ?: localCache.loadMatches(server.name)?.let {
                CachedEntry(it.value, it.storedAtMillis).also { loaded -> matchesCache[server] = loaded }
            }

        if (!forceRefresh && memEntry != null && (now - memEntry.storedAtMillis) < cacheTtlMillis) {
            return ApiResult.Success(
                memEntry.value.copy(
                    matches = mergeWithArchive(memEntry.value.matches),
                    fromCache = true
                )
            )
        }

        // If both API keys are exhausted for today, offload directly to free ESPNcricinfo RSS or cached scores
        if (apiClient.currentActiveSource() == ActiveApiSource.RSS_FALLBACK) {
            return fallbackToRssOrStale(server, fallbackNotice = LIMIT_REACHED_BANNER)
        }

        val freshResult = when (server) {
            DataSourceServer.PRIMARY -> {
                when (val primary = apiClient.fetchCurrentMatches(offset = 0)) {
                    is ApiResult.Success -> primary
                    is ApiResult.Error -> handleMatchesError(server, primary)
                }
            }

            DataSourceServer.BACKUP -> {
                when (val backup = apiClient.fetchCricScore()) {
                    is ApiResult.Success -> backup
                    is ApiResult.Error -> handleMatchesError(server, backup)
                }
            }

            DataSourceServer.AUTO_MERGE -> {
                // Quota-saving: fetch ONLY page 1 of currentMatches (1 API hit instead of 3!)
                when (val primary = apiClient.fetchCurrentMatches(offset = 0)) {
                    is ApiResult.Success -> primary
                    is ApiResult.Error -> {
                        if (primary.error is ApiError.QuotaExceeded || primary.error is ApiError.MissingApiKey) {
                            handleMatchesError(server, primary)
                        } else {
                            when (val backup = apiClient.fetchCricScore()) {
                                is ApiResult.Success -> ApiResult.Success(
                                    backup.value.copy(activeSourceLabel = "Backup (cricScore fallback)")
                                )
                                is ApiResult.Error -> handleMatchesError(server, primary)
                            }
                        }
                    }
                }
            }
        }

        if (freshResult is ApiResult.Success && freshResult.value.fallbackNotice == null) {
            val withArchive = freshResult.value.copy(matches = mergeWithArchive(freshResult.value.matches))
            val storedAt = clockMillis()
            matchesCache[server] = CachedEntry(value = withArchive, storedAtMillis = storedAt)
            localCache.saveMatches(server.name, withArchive, storedAt)
            return ApiResult.Success(withArchive)
        }
        return if (freshResult is ApiResult.Success) {
            ApiResult.Success(freshResult.value.copy(matches = mergeWithArchive(freshResult.value.matches)))
        } else {
            freshResult
        }
    }

    override suspend fun loadMoreMatches(
        offset: Int,
        server: DataSourceServer
    ): ApiResult<MatchesResult> {
        if (apiClient.currentActiveSource() == ActiveApiSource.RSS_FALLBACK) {
            return ApiResult.Error(ApiError.QuotaExceeded(LIMIT_REACHED_BANNER))
        }
        val nextPage = apiClient.fetchCurrentMatches(offset = offset)
        return when (nextPage) {
            is ApiResult.Success -> {
                val existing = matchesCache[server]?.value
                val merged = if (existing != null) {
                    mergeMatchSources(existing.matches, nextPage.value.matches)
                } else {
                    nextPage.value.matches
                }
                val combined = nextPage.value.copy(
                    matches = mergeWithArchive(merged),
                    activeSourceLabel = "Primary (currentMatches, loaded ${merged.size})"
                )
                val storedAt = clockMillis()
                matchesCache[server] = CachedEntry(combined, storedAt)
                localCache.saveMatches(server.name, combined, storedAt)
                ApiResult.Success(combined)
            }
            is ApiResult.Error -> nextPage
        }
    }

    private suspend fun handleMatchesError(
        server: DataSourceServer,
        originalError: ApiResult.Error
    ): ApiResult<MatchesResult> {
        if (originalError.error is ApiError.QuotaExceeded ||
            originalError.error is ApiError.MissingApiKey
        ) {
            val notice = if (originalError.error is ApiError.QuotaExceeded) {
                LIMIT_REACHED_BANNER
            } else {
                "No API key configured — showing live RSS / cached scores."
            }
            return fallbackToRssOrStale(server, fallbackNotice = notice)
        }
        // On transient network failure, prefer stale cache or RSS over a blank screen
        val stale = matchesCache[server]?.value ?: localCache.loadMatches(server.name)?.value
        if (stale != null && stale.matches.isNotEmpty()) {
            return ApiResult.Success(
                stale.copy(
                    fromCache = true,
                    fallbackNotice = "Network unavailable — showing cached scores."
                )
            )
        }
        return originalError
    }

    private suspend fun fallbackToRssOrStale(
        server: DataSourceServer,
        fallbackNotice: String
    ): ApiResult<MatchesResult> {
        val rssResult = rssClient.fetchLiveScores()
        if (rssResult is ApiResult.Success && rssResult.value.isNotEmpty()) {
            val result = MatchesResult(
                matches = rssResult.value,
                quota = matchesCache[server]?.value?.quota,
                activeSourceLabel = "ESPNcricinfo Live RSS (0 API hits)",
                fromCache = false,
                activeKeySource = ActiveApiSource.RSS_FALLBACK,
                hasMore = false,
                nextOffset = 0,
                fallbackNotice = fallbackNotice
            )
            val storedAt = clockMillis()
            matchesCache[server] = CachedEntry(result, storedAt)
            localCache.saveMatches(server.name, result, storedAt)
            return ApiResult.Success(result)
        }

        val stale = matchesCache[server]?.value ?: localCache.loadMatches(server.name)?.value
        if (stale != null && stale.matches.isNotEmpty()) {
            return ApiResult.Success(
                stale.copy(
                    fromCache = true,
                    activeKeySource = ActiveApiSource.RSS_FALLBACK,
                    fallbackNotice = fallbackNotice
                )
            )
        }

        return ApiResult.Error(ApiError.QuotaExceeded(fallbackNotice))
    }

    override suspend fun getMatchScorecard(
        matchId: String,
        isLive: Boolean,
        forceRefresh: Boolean
    ): ApiResult<MatchScorecard> {
        val now = clockMillis()
        val archived = archive.loadScorecard(matchId)

        // For completed matches, load permanently archived detailed scorecard immediately (0 API hits)
        if (!isLive && !forceRefresh && archived != null && archived.hasDetailedTables) {
            return ApiResult.Success(archived.copy(fromCache = true, fromArchive = true))
        }

        val ttl = if (isLive) DEFAULT_CACHE_TTL_MS else FINISHED_SCORECARD_TTL_MS
        val cached = scorecardCache[matchId]
            ?: localCache.loadScorecard(matchId)?.let {
                CachedEntry(it.value, it.storedAtMillis).also { loaded -> scorecardCache[matchId] = loaded }
            }
        if (!forceRefresh && cached != null && (now - cached.storedAtMillis) < ttl) {
            return ApiResult.Success(cached.value.copy(fromCache = true, fromArchive = archived != null))
        }

        val fresh = apiClient.fetchMatchScorecard(matchId)
        if (fresh is ApiResult.Success) {
            val storedAt = clockMillis()
            // Protect permanent detailed archive from being squashed by an empty/partial API response
            if (!fresh.value.hasDetailedTables && archived != null && archived.hasDetailedTables) {
                return ApiResult.Success(archived.copy(fromCache = true, fromArchive = true))
            }
            scorecardCache[matchId] = CachedEntry(value = fresh.value, storedAtMillis = storedAt)
            localCache.saveScorecard(matchId, fresh.value, storedAt)
            archive.saveScorecard(matchId, fresh.value, storedAt)
            return fresh
        }
        if (archived != null) {
            return ApiResult.Success(archived.copy(fromCache = true, fromArchive = true))
        }
        if (cached != null) {
            return ApiResult.Success(cached.value.copy(fromCache = true))
        }
        return fresh
    }

    override suspend fun getMatchCommentary(
        matchId: String,
        isLive: Boolean,
        forceRefresh: Boolean
    ): ApiResult<MatchCommentary> {
        val now = clockMillis()
        val ttl = if (isLive) DEFAULT_CACHE_TTL_MS else FINISHED_SCORECARD_TTL_MS
        val cached = commentaryCache[matchId]
            ?: localCache.loadCommentary(matchId)?.let {
                CachedEntry(it.value, it.storedAtMillis).also { loaded -> commentaryCache[matchId] = loaded }
            }
        if (!forceRefresh && cached != null && (now - cached.storedAtMillis) < ttl) {
            return ApiResult.Success(cached.value.copy(fromCache = true))
        }

        val fresh = apiClient.fetchMatchCommentary(matchId)
        if (fresh is ApiResult.Success) {
            val storedAt = clockMillis()
            commentaryCache[matchId] = CachedEntry(value = fresh.value, storedAtMillis = storedAt)
            localCache.saveCommentary(matchId, fresh.value, storedAt)
            return fresh
        }
        if (cached != null) {
            return ApiResult.Success(cached.value.copy(fromCache = true))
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

    override fun getAllStaticMatchInfo(): Map<String, com.cricketlivescore.data.model.MatchStaticInfo> =
        localCache.loadAllStaticMatchInfo()

    override fun saveStaticMatchInfo(info: com.cricketlivescore.data.model.MatchStaticInfo) {
        localCache.saveStaticMatchInfo(info)
    }

    override suspend fun getMatchSquad(matchId: String): ApiResult<com.cricketlivescore.data.model.MatchSquad> {
        val cleanId = matchId.trim()
        if (cleanId.isEmpty()) return ApiResult.Error(ApiError.ApiFailure("Invalid match ID."))
        val cached = localCache.loadMatchSquad(cleanId)
        if (cached != null && cached.teams.isNotEmpty()) {
            return ApiResult.Success(cached)
        }
        val fresh = apiClient.fetchMatchSquad(cleanId)
        if (fresh is ApiResult.Success && fresh.value.teams.isNotEmpty()) {
            localCache.saveMatchSquad(fresh.value)
        }
        return fresh
    }

    override fun getArchivedMatchCount(): Int = archive.archivedMatchCount()

    override fun getArchivedScorecardCount(): Int = archive.archivedScorecardCount()

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 3L * 60L * 1000L // 3 minutes
        const val LIVE_SCORECARD_TTL_MS = 3L * 60L * 1000L // 3 minutes
        const val LIVE_COMMENTARY_TTL_MS = 3L * 60L * 1000L // 3 minutes
        const val FINISHED_SCORECARD_TTL_MS = 30L * 60L * 1000L // 30 minutes
        const val PLAYER_CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes
        const val LIMIT_REACHED_BANNER = "API limit reached — showing live RSS / cached scores."
    }
}
