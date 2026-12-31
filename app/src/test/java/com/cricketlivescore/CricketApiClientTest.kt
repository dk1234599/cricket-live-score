package com.cricketlivescore

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CricketApiClientTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchCurrentMatches_parsesSuccessPayloadAndSendsQueryParams() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": "success",
                      "info": {
                        "hitsToday": 7,
                        "hitsLimit": 100
                      },
                      "data": [
                        {
                          "id": "match-done",
                          "name": "England vs Pakistan",
                          "matchType": "odi",
                          "status": "England won by 4 wickets",
                          "venue": "Lord's, London",
                          "date": "2026-12-30",
                          "teams": ["England", "Pakistan"],
                          "score": [
                            { "r": 270, "w": 8, "o": 50.0, "inning": "Pakistan Inning 1" },
                            { "r": 271, "w": 6, "o": 48.3, "inning": "England Inning 1" }
                          ]
                        },
                        {
                          "id": "match-live",
                          "name": "India vs Australia",
                          "matchType": "t20",
                          "status": "Match in progress",
                          "venue": "Stadium Name",
                          "date": "2026-12-31",
                          "teams": ["India", "Australia"],
                          "score": [
                            { "r": 155, "w": 4, "o": 16.2, "inning": "India Inning 1" }
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val client = CricketApiClient(
            apiKey = "test-secret-key",
            baseUrl = server.url("/")
        )

        val result = client.fetchCurrentMatches(offset = 0)
        assertTrue(result is ApiResult.Success)
        val value = (result as ApiResult.Success).value

        val request = server.takeRequest()
        assertEquals("/v1/currentMatches", request.requestUrl?.encodedPath)
        assertEquals("test-secret-key", request.requestUrl?.queryParameter("apikey"))
        assertEquals("0", request.requestUrl?.queryParameter("offset"))

        assertEquals(7, value.quota?.hitsToday)
        assertEquals(100, value.quota?.hitsLimit)
        assertEquals(2, value.matches.size)

        // Live matches are sorted before results
        val liveMatch = value.matches[0]
        assertEquals("match-live", liveMatch.id)
        assertEquals(MatchFormat.T20I, liveMatch.format)
        assertEquals(MatchLifecycle.LIVE, liveMatch.lifecycle)
        assertEquals("155/4", liveMatch.innings[0].formattedScore)
        assertEquals("9.49", liveMatch.innings[0].formattedRunRate)

        val finishedMatch = value.matches[1]
        assertEquals("match-done", finishedMatch.id)
        assertEquals(MatchLifecycle.RESULT, finishedMatch.lifecycle)
    }

    @Test
    fun fetchCurrentMatches_blankKey_returnsMissingApiKeyWithoutNetworkCall() = runTest {
        val client = CricketApiClient(
            apiKey = "   ",
            baseUrl = server.url("/")
        )

        val result = client.fetchCurrentMatches()
        assertTrue(result is ApiResult.Error)
        assertEquals(ApiError.MissingApiKey, (result as ApiResult.Error).error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun fetchCurrentMatches_failureStatusWithQuotaReason_returnsQuotaExceeded() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": "failure",
                      "reason": "Blocked for 15 minutes - Hits Limit exceeded"
                    }
                    """.trimIndent()
                )
        )

        val client = CricketApiClient(apiKey = "test-key", baseUrl = server.url("/"))
        val result = client.fetchCurrentMatches()

        assertTrue(result is ApiResult.Error)
        assertTrue((result as ApiResult.Error).error is ApiError.QuotaExceeded)
    }

    @Test
    fun fetchCurrentMatches_http429_returnsQuotaExceeded() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))

        val client = CricketApiClient(apiKey = "test-key", baseUrl = server.url("/"))
        val result = client.fetchCurrentMatches()

        assertTrue(result is ApiResult.Error)
        assertTrue((result as ApiResult.Error).error is ApiError.QuotaExceeded)
    }

    @Test
    fun fetchCurrentMatches_failureStatusNonQuota_returnsApiFailure() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{ "status": "failure", "reason": "Invalid API Key" }""")
        )

        val client = CricketApiClient(apiKey = "bad-key", baseUrl = server.url("/"))
        val result = client.fetchCurrentMatches()

        assertTrue(result is ApiResult.Error)
        val error = (result as ApiResult.Error).error
        assertTrue(error is ApiError.ApiFailure)
        assertEquals("Invalid API Key", error.message)
    }

    @Test
    fun fetchCurrentMatches_malformedJson_returnsParseError() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{not valid json"))

        val client = CricketApiClient(apiKey = "test-key", baseUrl = server.url("/"))
        val result = client.fetchCurrentMatches()

        assertTrue(result is ApiResult.Error)
        assertTrue((result as ApiResult.Error).error is ApiError.ParseError)
    }
}
