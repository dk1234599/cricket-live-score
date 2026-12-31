package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.CricketApiResponse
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
    private val json: Json = defaultJson()
) {
    suspend fun fetchCurrentMatches(offset: Int = 0): ApiResult<MatchesResult> =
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

                    if (response.code == 429) {
                        return@withContext ApiResult.Error(
                            ApiError.QuotaExceeded(
                                "Daily free API quota reached (100 calls/day). Try again after reset."
                            )
                        )
                    }

                    if (!response.isSuccessful) {
                        val parsedReason = runCatching {
                            json.decodeFromString<CricketApiResponse>(body).reason
                        }.getOrNull()?.takeIf { it.isNotBlank() }

                        val errorMessage = parsedReason
                            ?: "Server returned HTTP ${response.code}."

                        return@withContext if (isQuotaExceededMessage(errorMessage)) {
                            ApiResult.Error(ApiError.QuotaExceeded(errorMessage))
                        } else {
                            ApiResult.Error(ApiError.NetworkError(errorMessage))
                        }
                    }

                    val parsed = try {
                        json.decodeFromString<CricketApiResponse>(body)
                    } catch (e: SerializationException) {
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
                        val reason = parsed.reason?.trim().orEmpty()
                        val isQuota = isQuotaExceededMessage(reason) || (quota?.isExhausted == true)
                        return@withContext if (isQuota) {
                            ApiResult.Error(
                                ApiError.QuotaExceeded(
                                    reason.ifBlank {
                                        "Daily API quota exhausted (${quota?.displayText ?: "100/day limit"})."
                                    }
                                )
                            )
                        } else {
                            ApiResult.Error(
                                ApiError.ApiFailure(
                                    reason.ifBlank {
                                        "API returned status \"${parsed.status.ifBlank { "unknown" }}\"."
                                    }
                                )
                            )
                        }
                    }

                    val matches = sortMatchesSmartly(
                        parsed.data
                            .orEmpty()
                            .map { it.toDomain() }
                    )

                    ApiResult.Success(MatchesResult(matches = matches, quota = quota))
                }
            } catch (e: IOException) {
                ApiResult.Error(
                    ApiError.NetworkError(
                        "Unable to reach CricketData.org. Check your internet connection and pull to retry."
                    )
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
