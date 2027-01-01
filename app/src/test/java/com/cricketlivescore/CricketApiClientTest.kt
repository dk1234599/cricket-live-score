package com.cricketlivescore

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.parseMatchTimestampMillis
import com.cricketlivescore.data.repository.NetworkCricketRepository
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
    private val fixedNow = parseMatchTimestampMillis("2026-12-31T17:00:00", "2026-12-31")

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
                      "info": { "hitsToday": 7, "hitsLimit": 100 },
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
            baseUrl = server.url("/"),
            clockMillis = { fixedNow }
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

        val liveMatch = value.matches[0]
        assertEquals("match-live", liveMatch.id)
        assertEquals(MatchFormat.T20I, liveMatch.format)
        assertEquals(MatchLifecycle.LIVE, liveMatch.lifecycle)
        assertEquals("155/4", liveMatch.innings[0].formattedScore)
        assertEquals("9.49", liveMatch.innings[0].formattedRunRate)

        assertEquals("match-done", value.matches[1].id)
        assertEquals(MatchLifecycle.RESULT, value.matches[1].lifecycle)
    }

    @Test
    fun fetchCurrentMatchesPaginated_fetchesSecondPageWhenTotalRowsHigher() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "status": "success",
                  "info": { "hitsToday": 1, "hitsLimit": 100, "totalRows": 2 },
                  "data": [
                    { "id": "m1", "name": "India vs Australia", "matchType": "t20", "status": "Match in progress", "date": "2026-12-31", "teams": ["India", "Australia"] }
                  ]
                }
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "status": "success",
                  "info": { "hitsToday": 2, "hitsLimit": 100, "totalRows": 2 },
                  "data": [
                    { "id": "m2", "name": "Adelaide Strikers vs Melbourne Stars", "matchType": "t20", "status": "Match in progress", "date": "2026-12-31", "series": "Big Bash League", "teams": ["Adelaide Strikers", "Melbourne Stars"] }
                  ]
                }
                """.trimIndent()
            )
        )

        val client = CricketApiClient(apiKey = "k", baseUrl = server.url("/"), clockMillis = { fixedNow })
        val result = client.fetchCurrentMatchesPaginated(maxPages = 2)
        assertTrue(result is ApiResult.Success)
        val value = (result as ApiResult.Success).value
        assertEquals(2, value.matches.size)
        assertEquals("0", server.takeRequest().requestUrl?.queryParameter("offset"))
        assertEquals("1", server.takeRequest().requestUrl?.queryParameter("offset"))
    }

    @Test
    fun repositoryAutoMerge_fetchesSinglePageAndCachesWithoutExtraPaginationOrBackupHits() = runTest {
        // Page 1 of currentMatches (totalRows=50 verifies auto-pagination does NOT fire)
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "status": "success",
                  "info": { "hitsToday": 3, "hitsLimit": 100, "totalRows": 50 },
                  "data": [
                    { "id": "m-intl", "name": "India vs Australia", "matchType": "test", "status": "Day 2: Tea", "date": "2026-12-31", "teams": ["India", "Australia"] }
                  ]
                }
                """.trimIndent()
            )
        )
        // cricScore backup fetched only when explicitly selected via DataSourceServer.BACKUP
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "status": "success",
                  "info": { "hitsToday": 4, "hitsLimit": 100 },
                  "data": [
                    {
                      "id": "m-bbl",
                      "dateTimeGMT": "2026-12-31T08:15:00",
                      "matchType": "t20",
                      "status": "Strikers need 10 runs",
                      "ms": "live",
                      "t1": "Adelaide Strikers [ADS]",
                      "t2": "Melbourne Stars [MLS]",
                      "t1s": "167-5 (20)",
                      "t2s": "158-4 (18.2)",
                      "series": "Big Bash League 2026-27"
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val client = CricketApiClient(apiKey = "k", baseUrl = server.url("/"), clockMillis = { fixedNow })
        val repo = NetworkCricketRepository(client, cacheTtlMillis = 180_000L, clockMillis = { fixedNow })

        val primaryOnly = repo.getCurrentMatches(server = DataSourceServer.AUTO_MERGE, forceRefresh = true)
        assertTrue(primaryOnly is ApiResult.Success)
        val pVal = (primaryOnly as ApiResult.Success).value
        assertEquals(1, pVal.matches.size)
        assertTrue(pVal.hasMore)
        assertEquals(1, pVal.nextOffset)
        assertEquals(1, server.requestCount)

        // Cached read skips HTTP completely
        val cached = repo.getCurrentMatches(server = DataSourceServer.AUTO_MERGE, forceRefresh = false)
        assertTrue((cached as ApiResult.Success).value.fromCache)
        assertEquals(1, server.requestCount)

        // Explicit Backup server selection fetches cricScore
        val backupRes = repo.getCurrentMatches(server = DataSourceServer.BACKUP, forceRefresh = true)
        assertTrue(backupRes is ApiResult.Success)
        val bbl = (backupRes as ApiResult.Success).value.matches.first { it.id == "m-bbl" }
        assertEquals(MatchCategory.LEAGUE, bbl.category)
        assertEquals("ADS", bbl.shortCodeForTeam("Adelaide Strikers"))
        assertEquals("167-5 (20)", bbl.innings[0].formattedScoreWithOvers)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun fetchCurrentMatches_blankKey_returnsMissingApiKeyWithoutNetworkCall() = runTest {
        val client = CricketApiClient(apiKey = "   ", baseUrl = server.url("/"))
        val result = client.fetchCurrentMatches()
        assertTrue(result is ApiResult.Error)
        assertEquals(ApiError.MissingApiKey, (result as ApiResult.Error).error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun fetchCurrentMatches_failureStatusWithQuotaReason_returnsQuotaExceeded() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{ "status": "failure", "reason": "Blocked for 15 minutes - Hits Limit exceeded" }""")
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
            MockResponse().setResponseCode(200)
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
