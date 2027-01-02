// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.ActiveApiSource
import com.cricketlivescore.data.model.CricScoreResponse
import com.cricketlivescore.data.model.CricketApiResponse
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.MatchCommentary
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.MatchScorecardResponse
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.PlayerInfoResponse
import com.cricketlivescore.data.model.PlayerProfile
import com.cricketlivescore.data.model.PlayerSearchItem
import com.cricketlivescore.data.model.PlayerSearchResponse
import com.cricketlivescore.data.model.QuotaInfo
import com.cricketlivescore.data.model.isQuotaExceededMessage
import com.cricketlivescore.data.model.parseMatchCommentaryResponse
import com.cricketlivescore.data.model.sortMatchesSmartly
import com.cricketlivescore.data.model.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>()
    data class Error(val error: ApiError) : ApiResult<Nothing>()
}

sealed class ApiError(open val message: String) {
    data object MissingApiKey : ApiError(
        "CRICKET_API_KEY is not configured in this build. Add it as a GitHub Actions secret or environment variable and rebuild."
    )

    data class QuotaExceeded(override val message: String) : ApiError(message)
    data class ApiFailure(override val message: String) : ApiError(message)
    data class NetworkError(override val message: String) : ApiError(message)
    data class ParseError(override val message: String) : ApiError(message)
}

class CricketApiClient(
    private val apiKey: String,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL.toHttpUrl(),
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val json: Json = defaultJson(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val backupApiKey: String = "",
    private val apiKeyManager: ApiKeyManager = InMemoryApiKeyManager(apiKey, backupApiKey)
) {
    fun currentActiveSource(): ActiveApiSource = apiKeyManager.currentActiveSource()
    fun hasBackupKey(): Boolean = apiKeyManager.hasBackupKey()

    /**
     * Runs an API call using the currently active key (`PRIMARY_KEY` or `BACKUP_KEY`).
     * If a `QuotaExceeded` error occurs on the Primary key and a Backup key is available,
     * marks Primary exhausted for today and seamlessly retries once with the Backup key.
     */
    private suspend fun <T> executeWithKeyFailover(
        block: suspend (activeKey: String, activeSource: ActiveApiSource) -> ApiResult<T>
    ): ApiResult<T> {
        var attempts = 0
        while (attempts < 2) {
            val activeSource = apiKeyManager.currentActiveSource()
            val activeKey = apiKeyManager.currentActiveKey()
                ?: return if (!apiKeyManager.hasAnyKey()) {
                    ApiResult.Error(ApiError.MissingApiKey)
                } else {
                    ApiResult.Error(
                        ApiError.QuotaExceeded("Daily API limit reached on all configured keys.")
                    )
                }

            val result = block(activeKey, activeSource)
            if (result is ApiResult.Error && result.error is ApiError.QuotaExceeded) {
                apiKeyManager.markExhausted(activeSource)
                if (apiKeyManager.currentActiveKey() != null) {
                    attempts++
                    continue
                }
            }
            return result
        }
        return ApiResult.Error(
            ApiError.QuotaExceeded("Daily API limit reached on all configured keys.")
        )
    }

    /**
     * Fetches a single page of `/v1/currentMatches` (never auto-paginates beyond [offset]).
     */
    suspend fun fetchCurrentMatches(offset: Int = 0): ApiResult<MatchesResult> =
        executeWithKeyFailover { activeKey, activeSource ->
            when (val pageResult = fetchCurrentMatchesPage(offset = offset, key = activeKey)) {
                is ApiResult.Success -> {
                    val page = pageResult.value
                    if (page.quota?.isExhausted == true) {
                        apiKeyManager.markExhausted(activeSource)
                    }
                    val nextOff = offset + page.matches.size
                    val hasMore = page.matches.isNotEmpty() &&
                        page.totalRows != null &&
                        nextOff < page.totalRows
                    ApiResult.Success(
                        MatchesResult(
                            matches = sortMatchesSmartly(page.matches, clockMillis()),
                            quota = page.quota,
                            activeSourceLabel = "Primary (currentMatches)",
                            activeKeySource = activeSource,
                            hasMore = hasMore,
                            nextOffset = nextOff
                        )
                    )
                }
                is ApiResult.Error -> pageResult
            }
        }

    /**
     * Explicit paginated fetch helper (kept for backwards compatibility & unit tests).
     */
    suspend fun fetchCurrentMatchesPaginated(maxPages: Int = 2): ApiResult<MatchesResult> {
        val collected = LinkedHashMap<String, CricketMatch>()
        var offset = 0
        var latestQuota: QuotaInfo? = null
        var pagesFetched = 0
        var finalSource = apiKeyManager.currentActiveSource()

        while (pagesFetched < maxPages) {
            when (val pageResult = executeWithKeyFailover { key, source ->
                finalSource = source
                fetchCurrentMatchesPage(offset = offset, key = key)
            }) {
                is ApiResult.Error -> {
                    if (collected.isNotEmpty()) break
                    return pageResult
                }
                is ApiResult.Success -> {
                    val page = pageResult.value
                    pagesFetched++
                    if (page.quota != null) latestQuota = page.quota
                    if (page.quota?.isExhausted == true) apiKeyManager.markExhausted(finalSource)
                    val before = collected.size
                    page.matches.forEach { collected[it.id] = it }

                    val fetchedCount = page.matches.size
                    val totalRows = page.totalRows
                    val hasMore = fetchedCount > 0 &&
                        totalRows != null &&
                        (offset + fetchedCount) < totalRows &&
                        collected.size > before

                    if (!hasMore || latestQuota?.isExhausted == true) break
                    offset += fetchedCount
                }
            }
        }

        val label = if (pagesFetched > 1) {
            "Primary (currentMatches, $pagesFetched pages)"
        } else {
            "Primary (currentMatches)"
        }
        return ApiResult.Success(
            MatchesResult(
                matches = sortMatchesSmartly(collected.values.toList(), clockMillis()),
                quota = latestQuota,
                activeSourceLabel = label,
                activeKeySource = finalSource
            )
        )
    }

    /**
     * Fetches matches from `/v1/cricScore` with automatic Primary -> Backup key failover.
     */
    suspend fun fetchCricScore(): ApiResult<MatchesResult> =
        executeWithKeyFailover { activeKey, activeSource ->
            withContext(Dispatchers.IO) {
                val url = baseUrl.newBuilder()
                    .addPathSegments("v1/cricScore")
                    .addQueryParameter("apikey", activeKey)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                        if (httpError != null) return@withContext ApiResult.Error(httpError)

                        val parsed = try {
                            json.decodeFromString<CricScoreResponse>(body)
                        } catch (_: SerializationException) {
                            return@withContext ApiResult.Error(
                                ApiError.ParseError("Unable to read score data from cricScore response.")
                            )
                        }

                        val quota = parsed.info?.toQuota()
                        if (!parsed.status.equals("success", ignoreCase = true)) {
                            return@withContext ApiResult.Error(
                                buildStatusError(parsed.status, parsed.reason, quota)
                            )
                        }

                        if (quota?.isExhausted == true) {
                            apiKeyManager.markExhausted(activeSource)
                        }

                        val now = clockMillis()
                        val matches = parsed.data.orEmpty().map { it.toDomain(now) }
                        ApiResult.Success(
                            MatchesResult(
                                matches = sortMatchesSmartly(matches, now),
                                quota = quota,
                                activeSourceLabel = "Backup (cricScore)",
                                activeKeySource = activeSource
                            )
                        )
                    }
                } catch (_: IOException) {
                    ApiResult.Error(
                        ApiError.NetworkError(
                            "Unable to reach CricketData.org backup server. Check your internet connection."
                        )
                    )
                }
            }
        }

    /**
     * Fetches complete match scorecard from `/v1/match_scorecard?apikey={KEY}&id={MATCH_ID}`.
     */
    suspend fun fetchMatchScorecard(matchId: String): ApiResult<MatchScorecard> {
        if (matchId.isBlank()) {
            return ApiResult.Error(ApiError.ApiFailure("Invalid match ID."))
        }
        return executeWithKeyFailover { activeKey, activeSource ->
            withContext(Dispatchers.IO) {
                val url = baseUrl.newBuilder()
                    .addPathSegments("v1/match_scorecard")
                    .addQueryParameter("apikey", activeKey)
                    .addQueryParameter("id", matchId.trim())
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                        if (httpError != null) return@withContext ApiResult.Error(httpError)

                        val parsed = try {
                            json.decodeFromString<MatchScorecardResponse>(body)
                        } catch (_: SerializationException) {
                            return@withContext ApiResult.Error(
                                ApiError.ParseError("Unable to parse full match scorecard response.")
                            )
                        }

                        val quota = parsed.info?.toQuota()
                        if (!parsed.status.equals("success", ignoreCase = true)) {
                            return@withContext ApiResult.Error(
                                buildStatusError(parsed.status, parsed.reason, quota)
                            )
                        }

                        if (quota?.isExhausted == true) {
                            apiKeyManager.markExhausted(activeSource)
                        }

                        val data = parsed.data
                            ?: return@withContext ApiResult.Error(
                                ApiError.ApiFailure("Scorecard data is not available for this match yet.")
                            )

                        ApiResult.Success(data.toDomain(quota = quota))
                    }
                } catch (_: IOException) {
                    ApiResult.Error(
                        ApiError.NetworkError("Unable to load scorecard. Check your internet connection.")
                    )
                }
            }
        }
    }

    /**
     * Fetches playing squads from `/v1/match_squad?apikey={KEY}&id={MATCH_ID}`.
     * Callers cache the result permanently per match ID to conserve API quota.
     */
    suspend fun fetchMatchSquad(matchId: String): ApiResult<com.cricketlivescore.data.model.MatchSquad> {
        if (matchId.isBlank()) {
            return ApiResult.Error(ApiError.ApiFailure("Invalid match ID."))
        }
        return executeWithKeyFailover { activeKey, activeSource ->
            withContext(Dispatchers.IO) {
                val url = baseUrl.newBuilder()
                    .addPathSegments("v1/match_squad")
                    .addQueryParameter("apikey", activeKey)
                    .addQueryParameter("id", matchId.trim())
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                        if (httpError != null) return@withContext ApiResult.Error(httpError)

                        val parsed = try {
                            json.decodeFromString<com.cricketlivescore.data.model.MatchSquadResponse>(body)
                        } catch (_: SerializationException) {
                            return@withContext ApiResult.Error(
                                ApiError.ParseError("Unable to parse match squad response.")
                            )
                        }

                        val quota = parsed.info?.toQuota()
                        if (!parsed.status.equals("success", ignoreCase = true)) {
                            return@withContext ApiResult.Error(
                                buildStatusError(parsed.status, parsed.reason, quota)
                            )
                        }
                        if (quota?.isExhausted == true) {
                            apiKeyManager.markExhausted(activeSource)
                        }

                        val teams = parsed.data.orEmpty().map { dto ->
                            com.cricketlivescore.data.model.TeamSquad(
                                teamName = dto.teamName.trim(),
                                shortName = dto.shortname?.trim().orEmpty(),
                                players = dto.players.mapNotNull { p ->
                                    if (p.name.isBlank()) null
                                    else com.cricketlivescore.data.model.SquadPlayer(
                                        id = p.id,
                                        name = p.name.trim(),
                                        role = p.role?.trim().orEmpty(),
                                        battingStyle = p.battingStyle?.trim().orEmpty(),
                                        bowlingStyle = p.bowlingStyle?.trim().orEmpty(),
                                        imgUrl = (p.playerImg ?: p.img)?.trim()?.takeIf {
                                            it.startsWith("https://") && !it.contains("icon512", ignoreCase = true)
                                        }
                                    )
                                }
                            )
                        }
                        ApiResult.Success(
                            com.cricketlivescore.data.model.MatchSquad(
                                matchId = matchId.trim(),
                                teams = teams
                            )
                        )
                    }
                } catch (_: IOException) {
                    ApiResult.Error(
                        ApiError.NetworkError("Unable to load match squad. Check your internet connection.")
                    )
                }
            }
        }
    }

    /**
     * Fetches ball-by-ball commentary from `/v1/match_bbb?apikey={KEY}&id={MATCH_ID}`.
     */
    suspend fun fetchMatchCommentary(matchId: String): ApiResult<MatchCommentary> {
        if (matchId.isBlank()) {
            return ApiResult.Error(ApiError.ApiFailure("Invalid match ID."))
        }
        return executeWithKeyFailover { activeKey, activeSource ->
            withContext(Dispatchers.IO) {
                val url = baseUrl.newBuilder()
                    .addPathSegments("v1/match_bbb")
                    .addQueryParameter("apikey", activeKey)
                    .addQueryParameter("id", matchId.trim())
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                        if (httpError != null) return@withContext ApiResult.Error(httpError)

                        val parsed = parseMatchCommentaryResponse(
                            json = json,
                            body = body,
                            fallbackMatchId = matchId.trim()
                        )

                        if (!parsed.status.equals("success", ignoreCase = true)) {
                            return@withContext ApiResult.Error(
                                buildStatusError(parsed.status, parsed.reason, parsed.quota)
                            )
                        }

                        if (parsed.quota?.isExhausted == true) {
                            apiKeyManager.markExhausted(activeSource)
                        }

                        ApiResult.Success(
                            parsed.commentary ?: MatchCommentary(
                                matchId = matchId.trim(),
                                balls = emptyList(),
                                quota = parsed.quota
                            )
                        )
                    }
                } catch (_: IOException) {
                    ApiResult.Error(
                        ApiError.NetworkError("Unable to load live commentary. Check your internet connection.")
                    )
                }
            }
        }
    }

    /**
     * Searches players via `/v1/players?apikey={KEY}&offset=0&search={QUERY}`.
     */
    suspend fun searchPlayers(query: String): ApiResult<List<PlayerSearchItem>> {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return ApiResult.Success(emptyList())

        return executeWithKeyFailover { activeKey, activeSource ->
            withContext(Dispatchers.IO) {
                val url = baseUrl.newBuilder()
                    .addPathSegments("v1/players")
                    .addQueryParameter("apikey", activeKey)
                    .addQueryParameter("offset", "0")
                    .addQueryParameter("search", cleanQuery)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                        if (httpError != null) return@withContext ApiResult.Error(httpError)

                        val parsed = try {
                            json.decodeFromString<PlayerSearchResponse>(body)
                        } catch (_: SerializationException) {
                            return@withContext ApiResult.Error(
                                ApiError.ParseError("Unable to parse player search response.")
                            )
                        }

                        val quota = parsed.info?.toQuota()
                        if (!parsed.status.equals("success", ignoreCase = true)) {
                            return@withContext ApiResult.Error(
                                buildStatusError(parsed.status, parsed.reason, quota)
                            )
                        }

                        if (quota?.isExhausted == true) {
                            apiKeyManager.markExhausted(activeSource)
                        }

                        val items = parsed.data.orEmpty().mapNotNull { dto ->
                            if (dto.id.isBlank() || dto.name.isBlank()) null
                            else PlayerSearchItem(
                                id = dto.id,
                                name = dto.name.trim(),
                                country = dto.country?.trim().orEmpty()
                            )
                        }
                        ApiResult.Success(items)
                    }
                } catch (_: IOException) {
                    ApiResult.Error(
                        ApiError.NetworkError("Unable to search players. Check your internet connection.")
                    )
                }
            }
        }
    }

    /**
     * Fetches player details & stats via `/v1/players_info?apikey={KEY}&id={PLAYER_ID}`.
     */
    suspend fun fetchPlayerInfo(playerId: String): ApiResult<PlayerProfile> {
        if (playerId.isBlank()) {
            return ApiResult.Error(ApiError.ApiFailure("No player ID available."))
        }
        return executeWithKeyFailover { activeKey, activeSource ->
            withContext(Dispatchers.IO) {
                val url = baseUrl.newBuilder()
                    .addPathSegments("v1/players_info")
                    .addQueryParameter("apikey", activeKey)
                    .addQueryParameter("id", playerId.trim())
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                        if (httpError != null) return@withContext ApiResult.Error(httpError)

                        val parsed = try {
                            json.decodeFromString<PlayerInfoResponse>(body)
                        } catch (_: SerializationException) {
                            return@withContext ApiResult.Error(
                                ApiError.ParseError("Unable to parse player profile response.")
                            )
                        }

                        val quota = parsed.info?.toQuota()
                        if (!parsed.status.equals("success", ignoreCase = true)) {
                            return@withContext ApiResult.Error(
                                buildStatusError(parsed.status, parsed.reason, quota)
                            )
                        }

                        if (quota?.isExhausted == true) {
                            apiKeyManager.markExhausted(activeSource)
                        }

                        val data = parsed.data
                            ?: return@withContext ApiResult.Error(
                                ApiError.ApiFailure("Player profile not found.")
                            )

                        ApiResult.Success(data.toDomain())
                    }
                } catch (_: IOException) {
                    ApiResult.Error(
                        ApiError.NetworkError("Unable to load player profile. Check your internet connection.")
                    )
                }
            }
        }
    }

    private data class PageData(
        val matches: List<CricketMatch>,
        val quota: QuotaInfo?,
        val totalRows: Int?
    )

    private suspend fun fetchCurrentMatchesPage(offset: Int, key: String): ApiResult<PageData> =
        withContext(Dispatchers.IO) {
            val url = baseUrl.newBuilder()
                .addPathSegments("v1/currentMatches")
                .addQueryParameter("apikey", key)
                .addQueryParameter("offset", offset.toString())
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    val httpError = checkHttpFailure(response.code, response.isSuccessful, body)
                    if (httpError != null) return@withContext ApiResult.Error(httpError)

                    val parsed = try {
                        json.decodeFromString<CricketApiResponse>(body)
                    } catch (_: SerializationException) {
                        return@withContext ApiResult.Error(
                            ApiError.ParseError("Unable to read score data from the API response.")
                        )
                    }

                    val quota = parsed.info?.toQuota()
                    if (!parsed.status.equals("success", ignoreCase = true)) {
                        return@withContext ApiResult.Error(
                            buildStatusError(parsed.status, parsed.reason, quota)
                        )
                    }

                    val now = clockMillis()
                    val matches = parsed.data.orEmpty().map { it.toDomain(now) }
                    ApiResult.Success(
                        PageData(
                            matches = matches,
                            quota = quota,
                            totalRows = parsed.info?.totalRows
                        )
                    )
                }
            } catch (_: IOException) {
                ApiResult.Error(
                    ApiError.NetworkError(
                        "Unable to reach CricketData.org. Check your internet connection and pull to retry."
                    )
                )
            }
        }

    private fun com.cricketlivescore.data.model.ApiInfoDto.toQuota(): QuotaInfo? {
        val today = hitsToday
        val limit = hitsLimit
        return if (today != null && limit != null) QuotaInfo(today, limit) else null
    }

    private fun checkHttpFailure(code: Int, isSuccessful: Boolean, body: String): ApiError? {
        if (code == 429) {
            return ApiError.QuotaExceeded(
                "Daily free API quota reached (100 calls/day). Try again after reset."
            )
        }
        if (!isSuccessful) {
            val parsedReason = runCatching {
                json.decodeFromString<CricketApiResponse>(body).reason
            }.getOrNull()?.takeIf { it.isNotBlank() }

            val errorMessage = parsedReason ?: "Server returned HTTP $code."
            return if (isQuotaExceededMessage(errorMessage)) {
                ApiError.QuotaExceeded(errorMessage)
            } else {
                ApiError.NetworkError(errorMessage)
            }
        }
        return null
    }

    private fun buildStatusError(status: String, reason: String?, quota: QuotaInfo?): ApiError {
        val cleanReason = reason?.trim().orEmpty()
        val isQuota = isQuotaExceededMessage(cleanReason) || (quota?.isExhausted == true)
        return if (isQuota) {
            ApiError.QuotaExceeded(
                cleanReason.ifBlank {
                    "Daily API quota exhausted (${quota?.displayText ?: "100/day limit"})."
                }
            )
        } else {
            ApiError.ApiFailure(
                cleanReason.ifBlank {
                    "API returned status \"${status.ifBlank { "unknown" }}\"."
                }
            )
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.cricapi.com/"

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }
}
