// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.api.EspnLiveScoresRssClient
import com.cricketlivescore.data.api.InMemoryApiKeyManager
import com.cricketlivescore.data.model.ActiveApiSource
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.repository.NetworkCricketRepository
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class FailoverAndRssTest {

    @Test
    fun inMemoryApiKeyManager_failsOverAndResetsNextUtcDay() {
        var day = "2027-01-01"
        val manager = InMemoryApiKeyManager(
            primaryKey = "key-1",
            backupKey = "key-2",
            dayProvider = { day }
        )

        assertEquals(ActiveApiSource.PRIMARY_KEY, manager.currentActiveSource())
        assertEquals("key-1", manager.currentActiveKey())

        manager.markExhausted(ActiveApiSource.PRIMARY_KEY)
        assertEquals(ActiveApiSource.BACKUP_KEY, manager.currentActiveSource())
        assertEquals("key-2", manager.currentActiveKey())

        manager.markExhausted(ActiveApiSource.BACKUP_KEY)
        assertEquals(ActiveApiSource.RSS_FALLBACK, manager.currentActiveSource())
        assertNull(manager.currentActiveKey())

        // Next UTC day restores primary key automatically
        day = "2027-01-02"
        assertEquals(ActiveApiSource.PRIMARY_KEY, manager.currentActiveSource())
        assertEquals("key-1", manager.currentActiveKey())
    }

    @Test
    fun apiClient_automaticallySwitchesToBackupKeyOnQuotaExceeded() = runTest {
        val server = MockWebServer()
        val seenKeys = mutableListOf<String?>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val key = request.requestUrl?.queryParameter("apikey")
                seenKeys.add(key)
                return if (key == "primary-key") {
                    MockResponse().setResponseCode(200).setBody(
                        """{"status":"failure","reason":"Blocked for day — hits limit reached","info":{"hitsToday":100,"hitsLimit":100}}"""
                    )
                } else {
                    MockResponse().setResponseCode(200).setBody(
                        """
                        {
                          "status": "success",
                          "info": { "hitsToday": 5, "hitsLimit": 100, "totalRows": 50 },
                          "data": [
                            {
                              "id": "m-1",
                              "name": "India vs Australia",
                              "matchType": "odi",
                              "status": "India batting",
                              "venue": "MCG",
                              "date": "2027-01-01",
                              "teams": ["India", "Australia"],
                              "score": [{ "r": 210, "w": 3, "o": 34.2, "inning": "India Inning 1" }],
                              "matchStarted": true,
                              "matchEnded": false
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                }
            }
        }
        server.start()
        try {
            val client = CricketApiClient(
                apiKey = "primary-key",
                backupApiKey = "backup-key",
                baseUrl = server.url("/")
            )
            val res = client.fetchCurrentMatches(offset = 0)
            assertTrue(res is ApiResult.Success)
            val value = (res as ApiResult.Success).value
            assertEquals(ActiveApiSource.BACKUP_KEY, value.activeKeySource)
            assertTrue(value.hasMore)
            assertEquals(1, value.nextOffset)
            assertEquals(listOf("primary-key", "backup-key"), seenKeys)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun espnLiveScoresRss_parsesLiveTestAndUpcomingItems() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Cricinfo Live Scores</title>
                <item>
                  <title>India 276/4 (45.2 ov) * v Australia 275/5</title>
                  <description>India need 10 runs to win</description>
                  <link>https://www.espncricinfo.com/live/1</link>
                  <guid>12345</guid>
                </item>
                <item>
                  <title>England 320 &amp; 145/3 * v South Africa 290</title>
                  <description>Day 4 Test match</description>
                  <link>https://www.espncricinfo.com/live/2</link>
                  <guid>12346</guid>
                </item>
                <item>
                  <title>Pakistan v New Zealand</title>
                  <description>Starts later today</description>
                  <link>https://www.espncricinfo.com/live/3</link>
                  <guid>12347</guid>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val matches = EspnLiveScoresRssClient.parseLiveScoresRssXml(xml)
        assertEquals(3, matches.size)

        val odiLive = matches[0]
        assertEquals("espn_rss", odiLive.sourceTag)
        assertEquals(MatchLifecycle.LIVE, odiLive.lifecycle)
        assertEquals(listOf("India", "Australia"), odiLive.teams)
        assertEquals(276, odiLive.innings[0].runs)
        assertEquals(4, odiLive.innings[0].wickets)
        assertEquals(45.2, odiLive.innings[0].overs, 0.01)

        val testMatch = matches[1]
        assertEquals(MatchFormat.TEST, testMatch.format)
        assertEquals(MatchLifecycle.LIVE, testMatch.lifecycle)

        val upcoming = matches[2]
        assertEquals(MatchLifecycle.UPCOMING, upcoming.lifecycle)
    }

    @Test
    fun repository_fallsBackToEspnRssAndCachesWithoutExtraApiHits() = runTest {
        val server = MockWebServer()
        val apiCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (request.path?.contains("livescores.xml") == true) {
                    MockResponse().setResponseCode(200).setBody(
                        """
                        <rss version="2.0"><channel>
                          <item>
                            <title>India 180/2 * v England 175/8</title>
                            <description>Live T20 match</description>
                            <guid>rss-1</guid>
                          </item>
                        </channel></rss>
                        """.trimIndent()
                    )
                } else {
                    apiCalls.incrementAndGet()
                    MockResponse().setResponseCode(429).setBody("""{"status":"failure","reason":"limit reached"}""")
                }
            }
        }
        server.start()
        try {
            val apiClient = CricketApiClient(
                apiKey = "k1",
                backupApiKey = "k2",
                baseUrl = server.url("/")
            )
            val rssClient = EspnLiveScoresRssClient(feedUrl = server.url("/livescores.xml").toString())
            val repo = NetworkCricketRepository(
                apiClient = apiClient,
                cacheTtlMillis = 3 * 60 * 1000L,
                rssClient = rssClient
            )

            // First call exhausts both keys -> falls back cleanly to ESPN RSS with amber notice
            val first = repo.getCurrentMatches(DataSourceServer.AUTO_MERGE, forceRefresh = false)
            assertTrue(first is ApiResult.Success)
            val v1 = (first as ApiResult.Success).value
            assertEquals(ActiveApiSource.RSS_FALLBACK, v1.activeKeySource)
            assertEquals(NetworkCricketRepository.LIMIT_REACHED_BANNER, v1.fallbackNotice)
            assertEquals(1, v1.matches.size)
            assertEquals(2, apiCalls.get())

            // Second call within 3 minutes returns cache -> 0 additional API hits!
            val second = repo.getCurrentMatches(DataSourceServer.AUTO_MERGE, forceRefresh = false)
            assertTrue(second is ApiResult.Success)
            assertTrue((second as ApiResult.Success).value.fromCache)
            assertFalse(second.value.hasMore)
            assertEquals(2, apiCalls.get())
        } finally {
            server.shutdown()
        }
    }
}
