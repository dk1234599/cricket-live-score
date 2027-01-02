// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.api.OpenMeteoWeatherClient
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.NewsArticle
import com.cricketlivescore.data.model.WeatherConditionType
import com.cricketlivescore.data.model.computePostMatchSummary
import com.cricketlivescore.data.model.computeWinProbability
import com.cricketlivescore.data.model.evaluateRainAlert
import com.cricketlivescore.data.model.extractCityFromVenue
import com.cricketlivescore.data.model.mapWmoWeatherCode
import com.cricketlivescore.data.repository.FilePermanentMatchArchive
import com.cricketlivescore.data.repository.InMemoryPermanentMatchArchive
import com.cricketlivescore.data.repository.NetworkCricketRepository
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ArchivePredictorWeatherTest {

    private fun sampleMatch(
        id: String = "m-1",
        format: MatchFormat = MatchFormat.T20I,
        lifecycle: MatchLifecycle = MatchLifecycle.RESULT,
        innings: List<InningScore> = listOf(
            InningScore(185, 6, 20.0, "India Inning 1"),
            InningScore(162, 8, 20.0, "Australia Inning 1")
        ),
        status: String = "India won by 23 runs"
    ) = CricketMatch(
        id = id,
        name = "India vs Australia",
        format = format,
        rawMatchType = format.badgeLabel.lowercase(),
        status = status,
        venue = "Melbourne Cricket Ground, Melbourne",
        date = "2027-01-01",
        dateTimeGmt = "2027-01-01T08:00:00",
        seriesName = "Border-Gavaskar T20",
        teams = listOf("India", "Australia"),
        teamShortCodes = mapOf("india" to "IND", "australia" to "AUS"),
        innings = innings,
        lifecycle = lifecycle,
        category = MatchCategory.INTERNATIONAL,
        isWomen = false
    )

    private fun sampleScorecard(matchId: String = "m-1") = MatchScorecard(
        matchId = matchId,
        status = "India won by 23 runs",
        venue = "Melbourne Cricket Ground, Melbourne",
        tossSummary = "India opted to bat",
        matchWinner = "India",
        playerOfTheMatch = "Suryakumar Yadav",
        playerOfTheSeries = "Jasprit Bumrah",
        postMatchQuotes = listOf("Rohit Sharma: \"We executed our death bowling plans brilliantly.\""),
        umpires = listOf("Richard Kettleborough", "Nitin Menon"),
        innings = listOf(
            InningCard(
                inning = "India Inning 1",
                batting = listOf(
                    BattingRow("p1", "Suryakumar Yadav", "not out", 84, 48, 7, 5, 175.0),
                    BattingRow("p2", "Virat Kohli", "c Carey b Starc", 42, 34, 4, 1, 123.5)
                ),
                bowling = listOf(
                    BowlingRow("b1", "Mitchell Starc", 4.0, 0, 38, 2, 9.5)
                ),
                extras = null,
                totalRuns = 185,
                totalWickets = 6,
                totalOvers = 20.0,
                runRate = 9.25
            ),
            InningCard(
                inning = "Australia Inning 1",
                batting = listOf(
                    BattingRow("p3", "Travis Head", "b Bumrah", 56, 35, 6, 2, 160.0)
                ),
                bowling = listOf(
                    BowlingRow("b2", "Jasprit Bumrah", 4.0, 0, 22, 3, 5.5)
                ),
                extras = null,
                totalRuns = 162,
                totalWickets = 8,
                totalOvers = 20.0,
                runRate = 8.10
            )
        )
    )

    @Test
    fun filePermanentArchive_persistsAcrossInstancesAndProtectsDetailedScorecards() {
        val tempDir = Files.createTempDirectory("cricket_archive_test").toFile()
        try {
            val archive1 = FilePermanentMatchArchive(tempDir)
            val match = sampleMatch()
            val sc = sampleScorecard()

            archive1.saveMatch(match)
            archive1.saveScorecard(match.id, sc)

            // Overwriting with an empty/partial scorecard must NOT squash the detailed archive
            archive1.saveScorecard(
                match.id,
                MatchScorecard(
                    matchId = match.id,
                    status = "India won by 23 runs",
                    venue = null,
                    tossSummary = null,
                    matchWinner = "India",
                    playerOfTheMatch = null,
                    umpires = emptyList(),
                    innings = emptyList()
                )
            )

            // Re-open from disk (simulates cold launch months/years later)
            val archive2 = FilePermanentMatchArchive(tempDir)
            assertEquals(1, archive2.archivedMatchCount())
            assertEquals(1, archive2.archivedScorecardCount())
            val loadedSc = archive2.loadScorecard(match.id)
            assertNotNull(loadedSc)
            assertTrue(loadedSc!!.fromArchive)
            assertTrue(loadedSc.hasDetailedTables)
            assertEquals("Suryakumar Yadav", loadedSc.playerOfTheMatch)
            assertEquals("Jasprit Bumrah", loadedSc.playerOfTheSeries)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun repository_loadsCompletedScorecardFromArchiveWithZeroApiHitsAndKeepsRecentMatches() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val archive = InMemoryPermanentMatchArchive()
            val completed = sampleMatch(id = "old-1")
            archive.saveMatch(completed)
            archive.saveScorecard(completed.id, sampleScorecard(completed.id))

            // Feed returns a completely different live match — pull-to-refresh must NOT drop old-1
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "status": "success",
                      "data": [
                        {
                          "id": "live-2",
                          "name": "England vs South Africa",
                          "matchType": "odi",
                          "status": "Match in progress",
                          "venue": "Lord's, London",
                          "date": "2027-01-02",
                          "teams": ["England", "South Africa"],
                          "matchStarted": true,
                          "matchEnded": false,
                          "score": [{ "r": 120, "w": 2, "o": 22.0, "inning": "England Inning 1" }]
                        }
                      ]
                    }
                    """.trimIndent()
                )
            )

            val client = CricketApiClient(apiKey = "k", baseUrl = server.url("/"))
            val repo = NetworkCricketRepository(apiClient = client, archive = archive)

            val listRes = repo.getCurrentMatches(forceRefresh = true)
            assertTrue(listRes is ApiResult.Success)
            val ids = (listRes as ApiResult.Success).value.matches.map { it.id }
            assertTrue(ids.contains("live-2"))
            assertTrue(ids.contains("old-1"))
            assertEquals(1, server.requestCount)

            // Opening archived completed match makes ZERO extra API calls
            val scRes = repo.getMatchScorecard("old-1", isLive = false, forceRefresh = false)
            assertTrue(scRes is ApiResult.Success)
            assertTrue((scRes as ApiResult.Success).value.fromArchive)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun postMatchSummary_computesAwardsRecordsAndQuotes() {
        val summary = computePostMatchSummary(
            match = sampleMatch(),
            scorecard = sampleScorecard(),
            newsArticles = emptyList()
        )
        assertEquals("Suryakumar Yadav", summary.playerOfTheMatch?.name)
        assertEquals("84* (48)", summary.playerOfTheMatch?.statLine)
        assertEquals("Jasprit Bumrah", summary.playerOfTheSeries?.name)
        assertTrue(summary.records.any { it.label == "Highest Score" && it.value == "84* (48)" })
        assertTrue(summary.records.any { it.label == "Best Bowling" && it.value.startsWith("3/22") })
        assertTrue(summary.records.any { it.label == "Most Sixes" && it.value == "5 sixes" })
        assertTrue(summary.records.any { it.label == "Run-Rate Swing" })
        assertEquals(1, summary.quotes.size)
        assertEquals("Rohit Sharma", summary.quotes.first().speaker)

        // Fallback RSS quote matching when API has no quotes
        val noQuoteSc = sampleScorecard().copy(postMatchQuotes = emptyList())
        val rssSummary = computePostMatchSummary(
            match = sampleMatch(),
            scorecard = noQuoteSc,
            newsArticles = listOf(
                NewsArticle("n1", "India captain says bowlers won the game vs Australia", "https://example.com", "ESPNcricinfo", "ESPNcricinfo", 100L, "")
            )
        )
        assertEquals(1, rssSummary.quotes.size)
    }

    @Test
    fun winPredictor_handlesFirstAndSecondInningsAndClampsBounds() {
        val inn1 = sampleMatch(
            lifecycle = MatchLifecycle.LIVE,
            innings = listOf(InningScore(110, 1, 10.0, "India Inning 1")),
            status = "India batting"
        )
        val p1 = computeWinProbability(inn1)
        assertNotNull(p1)
        assertTrue(p1!!.team1Percent > 50)
        assertEquals(100, p1.team1Percent + p1.team2Percent)

        val inn2Tough = sampleMatch(
            lifecycle = MatchLifecycle.LIVE,
            innings = listOf(
                InningScore(210, 4, 20.0, "India Inning 1"),
                InningScore(100, 8, 16.0, "Australia Inning 1")
            ),
            status = "Australia need 111 runs in 24 balls"
        )
        val p2 = computeWinProbability(inn2Tough)
        assertNotNull(p2)
        assertTrue(p2!!.team1Percent >= 80)
        assertTrue(p2.team2Percent in 5..95)

        // Finished match returns null
        assertNull(computeWinProbability(sampleMatch(lifecycle = MatchLifecycle.RESULT)))
    }

    @Test
    fun weatherModels_extractCityAndTriggerRainAlert() {
        assertEquals("Melbourne", extractCityFromVenue("Melbourne Cricket Ground, Melbourne"))
        assertEquals("Mumbai", extractCityFromVenue("Wankhede Stadium, Mumbai, India"))
        assertEquals(WeatherConditionType.RAIN, mapWmoWeatherCode(61))
        assertEquals(WeatherConditionType.STORM, mapWmoWeatherCode(95))

        val alert = evaluateRainAlert(
            venueLabel = "MCG",
            hourlyProbabilities = listOf(15, 65, 80),
            hourlyCodes = listOf(2, 61, 63),
            hourlyCloudCover = listOf(40, 92, 95)
        )
        assertNotNull(alert)
        assertEquals(2, alert!!.hoursAhead)
        assertTrue(alert.message.contains("MCG"))
        assertTrue(alert.message.contains("~2 hours"))

        val clearAlert = evaluateRainAlert("MCG", listOf(5, 10, 0), listOf(0, 1, 2), listOf(10, 20, 15))
        assertNull(clearAlert)
    }

    @Test
    fun openMeteoWeatherClient_parsesForecastAndCaches30Minutes() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "current": {
                    "temperature_2m": 24.5,
                    "relative_humidity_2m": 68,
                    "is_day": 1,
                    "weather_code": 2,
                    "cloud_cover": 55,
                    "wind_speed_10m": 18.2
                  },
                  "hourly": {
                    "precipitation_probability": [10, 55, 70, 20],
                    "weather_code": [2, 61, 63, 3],
                    "cloud_cover": [50, 90, 95, 60],
                    "uv_index": [6.4, 4.1, 2.0, 1.0]
                  }
                }
                """.trimIndent()
            )
        )
        server.start()
        try {
            var now = 1_000_000L
            val client = OpenMeteoWeatherClient(
                geocodingBaseUrl = server.url("/search"),
                forecastBaseUrl = server.url("/forecast"),
                clockMillis = { now }
            )
            // Known city (Mumbai) skips geocoding call and hits /forecast once
            val res1 = client.getWeatherForVenue("Wankhede Stadium, Mumbai")
            assertTrue(res1 is ApiResult.Success)
            val w = (res1 as ApiResult.Success).value
            assertEquals(24.5, w.temperatureC, 0.01)
            assertEquals(68, w.humidityPercent)
            assertEquals(6.4, w.uvIndex!!, 0.01)
            assertNotNull(w.rainAlert)
            assertEquals(1, server.requestCount)

            // Within 30 minutes -> cached (0 extra requests)
            now += 10L * 60L * 1000L
            val res2 = client.getWeatherForVenue("Wankhede Stadium, Mumbai")
            assertTrue(res2 is ApiResult.Success)
            assertEquals(1, server.requestCount)
            assertFalse((res2 as ApiResult.Success).value.rainAlert == null)
        } finally {
            server.shutdown()
        }
    }
}
