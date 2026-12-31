package com.cricketlivescore.data.repository

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.mergeMatchSources
import com.cricketlivescore.data.model.sortMatchesSmartly

interface CricketRepository {
    suspend fun getCurrentMatches(
        server: DataSourceServer = DataSourceServer.AUTO_MERGE,
        forceRefresh: Boolean = false
    ): ApiResult<MatchesResult>
}

/**
 * Fetches match data from CricketData.org using paginated `/v1/currentMatches`
 * and `/v1/cricScore` as backup/merge source, with an in-memory TTL cache to protect
 * the 100 hits/day free quota.
 */
class NetworkCricketRepository(
    private val apiClient: CricketApiClient,
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : CricketRepository {

    private data class CachedEntry(
        val result: MatchesResult,
        val storedAtMillis: Long
    )

    private val cache = mutableMapOf<DataSourceServer, CachedEntry>()

    override suspend fun getCurrentMatches(
        server: DataSourceServer,
        forceRefresh: Boolean
    ): ApiResult<MatchesResult> {
        val now = clockMillis()
        val cached = cache[server]
        if (!forceRefresh && cached != null && (now - cached.storedAtMillis) < cacheTtlMillis) {
            return ApiResult.Success(cached.result.copy(fromCache = true))
        }

        val freshResult = when (server) {
            DataSourceServer.PRIMARY -> {
                when (val primary = apiClient.fetchCurrentMatchesPaginated(maxPages = 2)) {
                    is ApiResult.Success -> primary
                    is ApiResult.Error -> {
                        // Fall back cleanly to backup server if primary fails (except missing key/quota)
                        if (primary.error is com.cricketlivescore.data.api.ApiError.MissingApiKey ||
                            primary.error is com.cricketlivescore.data.api.ApiError.QuotaExceeded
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
                    (primary.error is com.cricketlivescore.data.api.ApiError.MissingApiKey ||
                        primary.error is com.cricketlivescore.data.api.ApiError.QuotaExceeded)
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
            cache[server] = CachedEntry(result = freshResult.value, storedAtMillis = clockMillis())
        }
        return freshResult
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 3L * 60L * 1000L // 3 minutes
    }
}
