package com.cricketlivescore

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.repository.NetworkCricketRepository
import com.cricketlivescore.ui.components.countryFlagEmoji
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ScorecardAndPlayerTest {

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
    fun fetchMatchScorecard_parsesFullBattingBowlingExtrasTotalsAndCaches() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "status": "success",
                  "info": { "hitsToday": 12, "hitsLimit": 100 },
                  "data": {
                    "id": "match-101",
                    "name": "India vs Australia, 2nd T20I",
                    "matchType": "t20",
                    "status": "India won by 6 wickets",
                    "venue": "Wankhede Stadium, Mumbai",
                    "date": "2026-12-31",
                    "tossWinner": "India",
                    "tossChoice": "bowl",
                    "playerOfTheMatch": "Suryakumar Yadav",
                    "umpires": ["Nitin Menon", "Richard Illingworth"],
                    "scorecard": [
                      {
                        "inning": "Australia Inning 1",
                        "batting": [
                          {
                            "batsman": { "id": "p1", "name": "Travis Head" },
                            "dismissal-text": "c Pant b Bumrah",
                            "r": 42, "b": 24, "4s": 5, "6s": 2, "sr": 175.0
                          },
                          {
                            "batsman": { "id": "p2", "name": "Glenn Maxwell" },
                            "dismissal-text": "not out",
                            "r": 55, "b": 31, "4s": 4, "6s": 3, "sr": 177.4
                          }
                        ],
                        "bowling": [
                          {
                            "bowler": { "id": "b1", "name": "Jasprit Bumrah" },
                            "o": 4.0, "m": 0, "r": 24, "w": 3, "eco": 6.0
                          }
                        ],
                        "extras": { "r": 8, "lb": 2, "w": 5, "nb": 1 },
                        "totals": { "R": 167, "W": 5, "O": 20.0, "RR": 8.35 }
                      }
                    ]
                  }
                }
                """.trimIndent()
            )
        )

        val client = CricketApiClient(apiKey = "k", baseUrl = server.url("/"))
        val repo = NetworkCricketRepository(client)

        val res = repo.getMatchScorecard("match-101", isLive = false, forceRefresh = false)
        assertTrue(res is ApiResult.Success)
        val sc = (res as ApiResult.Success).value
        assertEquals("India opted to bowl", sc.tossSummary)
        assertEquals("Suryakumar Yadav", sc.playerOfTheMatch)
        assertEquals(2, sc.umpires.size)
        assertTrue(sc.hasDetailedTables)

        val inn = sc.innings[0]
        assertEquals("Travis Head", inn.batting[0].name)
        assertEquals("c Pant b Bumrah", inn.batting[0].dismissalText)
        assertEquals(5, inn.batting[0].fours)
        assertEquals(2, inn.batting[0].sixes)
        assertTrue(inn.batting[1].isNotOut)
        assertEquals("Jasprit Bumrah", inn.bowling[0].name)
        assertEquals(3, inn.bowling[0].wickets)
        assertEquals("8 (lb 2, w 5, nb 1)", inn.extras?.breakdownText)
        assertEquals(167, inn.totalRuns)

        // Cached second call makes zero extra requests
        val cached = repo.getMatchScorecard("match-101", isLive = false, forceRefresh = false)
        assertTrue((cached as ApiResult.Success).value.fromCache)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun searchPlayersAndFetchInfo_parseAndCache() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "status": "success",
                  "data": [
                    { "id": "vk-1", "name": "Virat Kohli", "country": "India" }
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
                  "data": {
                    "id": "vk-1",
                    "name": "Virat Kohli",
                    "country": "India",
                    "role": "Batsman",
                    "battingStyle": "Right Handed Bat",
                    "bowlingStyle": "Right-arm medium",
                    "stats": [
                      { "fn": "batting", "matchtype": "odi", "stat": "m", "value": "295" },
                      { "fn": "batting", "matchtype": "odi", "stat": "runs", "value": "13906" },
                      { "fn": "batting", "matchtype": "odi", "stat": "avg", "value": "58.2" },
                      { "fn": "batting", "matchtype": "odi", "stat": "sr", "value": "93.5" }
                    ]
                  }
                }
                """.trimIndent()
            )
        )

        val client = CricketApiClient(apiKey = "k", baseUrl = server.url("/"))
        val repo = NetworkCricketRepository(client)

        val search = repo.searchPlayers("Kohli")
        assertTrue(search is ApiResult.Success)
        assertEquals("vk-1", (search as ApiResult.Success).value[0].id)

        val info = repo.getPlayerInfo("vk-1")
        assertTrue(info is ApiResult.Success)
        val profile = (info as ApiResult.Success).value
        assertEquals("Virat Kohli", profile.name)
        assertEquals("13906", profile.formatStats.first { it.formatLabel == "ODI" }.runs)

        // Cached repeat calls skip network
        repo.searchPlayers("kohli")
        repo.getPlayerInfo("vk-1")
        assertEquals(2, server.requestCount)
    }

    @Test
    fun countryFlagEmoji_resolvesInternationalAndReturnsNullForLeagues() {
        assertEquals("🇮🇳", countryFlagEmoji("India"))
        assertEquals("🇮🇳", countryFlagEmoji("India Women"))
        assertEquals("🇱🇰", countryFlagEmoji("Sri Lanka Women"))
        assertEquals("🇦🇺", countryFlagEmoji("Australia"))
        assertNotNull(countryFlagEmoji("England"))
        assertNotNull(countryFlagEmoji("West Indies"))
        assertNull(countryFlagEmoji("Adelaide Strikers"))
        assertNull(countryFlagEmoji("Mumbai Indians"))
    }
}
