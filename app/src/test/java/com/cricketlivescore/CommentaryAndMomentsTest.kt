// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.BallEventType
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.MatchMomentKind
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.classifyWicketKind
import com.cricketlivescore.data.model.detectMomentEventsFromCommentary
import com.cricketlivescore.data.model.detectMomentEventsFromScorecard
import com.cricketlivescore.data.model.parseMatchCommentaryResponse
import com.cricketlivescore.widget.CricketAppWidgetProvider
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentaryAndMomentsTest {

    @Test
    fun parseMatchCommentaryResponse_parsesAndReversesLatestFirst() {
        val jsonStr = """
            {
              "status": "success",
              "info": { "hitsToday": 12, "hitsLimit": 100 },
              "data": {
                "id": "m-bbb-1",
                "status": "Live",
                "bbb": [
                  {
                    "inning": "IND Inning 1",
                    "over": 18,
                    "ball": 1,
                    "batsman": { "name": "Virat Kohli" },
                    "bowler": { "name": "Mitchell Starc" },
                    "r": 4,
                    "commentary": "Crisp cover drive for four!"
                  },
                  {
                    "inning": "IND Inning 1",
                    "over": 18,
                    "ball": 2,
                    "batsman": { "name": "Virat Kohli" },
                    "bowler": { "name": "Mitchell Starc" },
                    "r": 0,
                    "wicket": true,
                    "dismissal": "c Carey b Starc",
                    "commentary": "Edged and caught behind!"
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = parseMatchCommentaryResponse(
            json = CricketApiClient.defaultJson(),
            body = jsonStr,
            fallbackMatchId = "fallback"
        )
        assertEquals("success", parsed.status)
        assertEquals(12, parsed.quota?.hitsToday)
        val balls = parsed.commentary?.balls.orEmpty()
        assertEquals(2, balls.size)
        // Latest ball first
        assertEquals("18.2", balls[0].overLabel)
        assertEquals(BallEventType.WICKET, balls[0].eventType)
        assertEquals("W", balls[0].badgeText)
        assertEquals("18.1", balls[1].overLabel)
        assertEquals(BallEventType.FOUR, balls[1].eventType)
        assertEquals("4", balls[1].badgeText)
    }

    @Test
    fun parseMatchCommentaryResponse_handlesEmptyBbbGracefully() {
        val parsed = parseMatchCommentaryResponse(
            json = CricketApiClient.defaultJson(),
            body = """{"status":"success","data":{"id":"m-empty","status":"Live"}}""",
            fallbackMatchId = "m-empty"
        )
        assertEquals("success", parsed.status)
        assertFalse(parsed.commentary!!.hasBalls)
    }

    @Test
    fun classifyWicketKind_distinguishesDismissalTypes() {
        assertEquals(MatchMomentKind.WICKET_CAUGHT, classifyWicketKind("c Carey b Starc"))
        assertEquals(MatchMomentKind.WICKET_CAUGHT, classifyWicketKind("c & b Ashwin"))
        assertEquals(MatchMomentKind.WICKET_BOWLED, classifyWicketKind("b Bumrah"))
        assertEquals(MatchMomentKind.WICKET_BOWLED, classifyWicketKind("Bowled by Cummins"))
        assertEquals(MatchMomentKind.WICKET_LBW, classifyWicketKind("lbw b Hazlewood"))
        assertEquals(MatchMomentKind.WICKET_RUN_OUT, classifyWicketKind("run out (Jadeja)"))
        assertEquals(MatchMomentKind.WICKET_STUMPED, classifyWicketKind("st Pant b Kuldeep"))
    }

    @Test
    fun detectMomentEventsFromScorecard_detects50_100_andLatestWicket() {
        val sc = MatchScorecard(
            matchId = "m-1",
            status = "Live",
            venue = "MCG",
            tossSummary = null,
            matchWinner = null,
            playerOfTheMatch = null,
            umpires = emptyList(),
            innings = listOf(
                InningCard(
                    inning = "IND Inning 1",
                    batting = listOf(
                        BattingRow("p1", "Rohit Sharma", "c Marsh b Starc", 64, 48, 8, 2, 133.3),
                        BattingRow("p2", "Virat Kohli", "not out", 102, 84, 10, 2, 121.4)
                    ),
                    bowling = emptyList(),
                    extras = null,
                    totalRuns = 172,
                    totalWickets = 1,
                    totalOvers = 22.0,
                    runRate = 7.81
                )
            )
        )

        val events = detectMomentEventsFromScorecard("m-1", sc)
        assertTrue(events.any { it.kind == MatchMomentKind.HALF_CENTURY && it.subtitle.contains("Rohit") })
        assertTrue(events.any { it.kind == MatchMomentKind.CENTURY && it.subtitle.contains("Virat") })
        assertTrue(events.any { it.kind == MatchMomentKind.WICKET_CAUGHT && it.subtitle.contains("Rohit") })
    }

    @Test
    fun fetchMatchCommentary_viaMockWebServer_returnsBalls() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": "success",
                      "data": {
                        "id": "m-99",
                        "bbb": [
                          {
                            "over": 10,
                            "ball": 4,
                            "batsman": { "name": "Gill" },
                            "bowler": { "name": "Lyon" },
                            "r": 6,
                            "commentary": "Massive hit down the ground, brings up fifty!"
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
        )
        server.start()
        try {
            val client = CricketApiClient(apiKey = "test-key", baseUrl = server.url("/"))
            val res = client.fetchMatchCommentary("m-99")
            assertTrue(res is ApiResult.Success)
            val comm = (res as ApiResult.Success).value
            assertEquals(1, comm.balls.size)
            assertEquals(BallEventType.SIX, comm.balls[0].eventType)

            val moments = detectMomentEventsFromCommentary("m-99", comm)
            assertTrue(moments.any { it.kind == MatchMomentKind.HALF_CENTURY })
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun widgetPendingIntentRequestCodes_areUnique() {
        val codes = setOf(
            CricketAppWidgetProvider.REQUEST_CODE_OPEN,
            CricketAppWidgetProvider.REQUEST_CODE_REFRESH,
            CricketAppWidgetProvider.REQUEST_CODE_PREV,
            CricketAppWidgetProvider.REQUEST_CODE_NEXT
        )
        assertEquals(4, codes.size)
    }
}
