package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.CricScoreResponse
import com.cricketlivescore.data.model.CricketApiResponse
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.QuotaInfo
import com.cricketlivescore.data.model.isQuotaExceededMessage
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
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    /**
     * Fetches a single page of `/v1/currentMatches`.
     */
    suspend fun fetchCurrentMatches(offset: Int = 0): ApiResult<MatchesResult> =
        when (val page = fetchCurrentMatchesPage(offset)) {
            is ApiResult.Success -> ApiResult.Success(
                MatchesResult(
                    matches = sortMatchesSmartly(page.value.matches, clockMillis()),
                    quota = page.value.quota,
                    activeSourceLabel = "Primary (currentMatches)"
                )
            )
            is ApiResult.Error -> page
        }

    /**
     * Fetches `/v1/currentMatches` across up to [maxPages] pages so active leagues (e.g. Big Bash)
     * beyond page 1 are captured while keeping free-tier quota consumption bounded.
     */
    suspend fun fetchCurrentMatchesPaginated(maxPages: Int = 2): ApiResult<MatchesResult> {
        val collected = LinkedHashMap<String, CricketMatch>()
        var offset = 0
        var latestQuota: QuotaInfo? = null
        var pagesFetched = 0

        while (pagesFetched < maxPages) {
            when (val pageResult = fetchCurrentMatchesPage(offset)) {
                is ApiResult.Error -> {
                    // Return whatever we already collected if a later page fails
                    if (collected.isNotEmpty()) break
                    return pageResult
                }
                is ApiResult.Success -> {
                    val page = pageResult.value
                    pagesFetched++
                    if (page.quota != null) latestQuota = page.quota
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
                activeSourceLabel = label
            )
        )
    }

    /**
     * Fetches backup live/recent/upcoming matches from `/v1/cricScore` (often includes BBL & active series).
     */
    suspend fun fetchCricScore(): ApiResult<MatchesResult> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ApiResult.Error(ApiError.MissingApiKey)
        }

        val url = baseUrl.newBuilder()
            .addPathSegments("v1/cricScore")
            .addQueryParameter("apikey", cleanKey)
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

                val quota = parsed.info?.let { info ->
                    val today = info.hitsToday
                    val limit = info.hitsLimit
                    if (today != null && limit != null) QuotaInfo(today, limit) else null
                }

                if (!parsed.status.equals("success", ignoreCase = true)) {
                    return@withContext ApiResult.Error(
                        buildStatusError(parsed.status, parsed.reason, quota)
                    )
                }

                val now = clockMillis()
                val matches = parsed.data.orEmpty().map { it.toDomain(now) }
                ApiResult.Success(
                    MatchesResult(
                        matches = sortMatchesSmartly(matches, now),
                        quota = quota,
                        activeSourceLabel = "Backup (cricScore)"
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

    private data class PageData(
        val matches: List<CricketMatch>,
        val quota: QuotaInfo?,
        val totalRows: Int?
    )

    private suspend fun fetchCurrentMatchesPage(offset: Int): ApiResult<PageData> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext ApiResult.Error(ApiError.MissingApiKey)
            }

            val url = baseUrl.newBuilder()
                .addPathSegments("v1/currentMatches")
                .addQueryParameter("apikey", cleanKey)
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

                    val quota = parsed.info?.let { info ->
                        val today = info.hitsToday
                        val limit = info.hitsLimit
                        if (today != null && limit != null) QuotaInfo(today, limit) else null
                    }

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
