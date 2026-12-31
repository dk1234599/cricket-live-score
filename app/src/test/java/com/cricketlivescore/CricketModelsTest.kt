package com.cricketlivescore

import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchDto
import com.cricketlivescore.data.model.MatchFilter
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.ScoreDto
import com.cricketlivescore.data.model.calculateRunRate
import com.cricketlivescore.data.model.formatDisplayDate
import com.cricketlivescore.data.model.formatOvers
import com.cricketlivescore.data.model.inferLifecycle
import com.cricketlivescore.data.model.isQuotaExceededMessage
import com.cricketlivescore.data.model.teamInitials
import com.cricketlivescore.data.model.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class CricketModelsTest {

    @Test
    fun calculateRunRate_usesCricketBallNotation() {
        // 155 runs in 16.2 overs = 98 balls -> 155 * 6 / 98 = 9.489795...
        val rr = calculateRunRate(runs = 155, overs = 16.2)
        assertEquals(9.49, rr!!, 0.005)

        val exactOverRr = calculateRunRate(runs = 120, overs = 20.0)
        assertEquals(6.0, exactOverRr!!, 0.001)

        assertNull(calculateRunRate(runs = 0, overs = 0.0))
    }

    @Test
    fun formatOvers_formatsCleanly() {
        assertEquals("16.2", formatOvers(16.2))
        assertEquals("20", formatOvers(20.0))
        assertEquals("0", formatOvers(0.0))
        assertEquals("49.5", formatOvers(49.5))
    }

    @Test
    fun formatDisplayDate_convertsIsoDate() {
        assertEquals("31 Dec 2026", formatDisplayDate("2026-12-31"))
        assertEquals("5 Jan 2027", formatDisplayDate("2027-01-05"))
        assertEquals("Date TBD", formatDisplayDate(""))
    }

    @Test
    fun matchFormatAndFilter_mapAllInternationalFormats() {
        assertEquals(MatchFormat.TEST, MatchFormat.fromApiType("test"))
        assertEquals(MatchFormat.ODI, MatchFormat.fromApiType("ODI"))
        assertEquals(MatchFormat.T20I, MatchFormat.fromApiType("t20"))
        assertEquals(MatchFormat.T20I, MatchFormat.fromApiType("t20i"))
        assertEquals(MatchFormat.OTHER, MatchFormat.fromApiType("firstclass"))

        assertTrue(MatchFilter.ALL.matches(MatchFormat.TEST))
        assertTrue(MatchFilter.ALL.matches(MatchFormat.ODI))
        assertTrue(MatchFilter.ALL.matches(MatchFormat.T20I))
        assertTrue(MatchFilter.ALL.matches(MatchFormat.OTHER))

        assertTrue(MatchFilter.TEST.matches(MatchFormat.TEST))
        assertFalse(MatchFilter.TEST.matches(MatchFormat.ODI))
        assertTrue(MatchFilter.ODI.matches(MatchFormat.ODI))
        assertTrue(MatchFilter.T20I.matches(MatchFormat.T20I))
    }

    @Test
    fun inningsForTeam_groupsMultiInningsTestMatches() {
        val match = MatchDto(
            id = "test-1",
            name = "India vs Australia, 4th Test",
            matchType = "test",
            status = "Day 4: Australia need 120 runs",
            venue = "MCG, Melbourne",
            date = "2026-12-31",
            teams = listOf("India", "Australia"),
            score = listOf(
                ScoreDto(r = 320, w = 10, o = 98.4, inning = "India Inning 1"),
                ScoreDto(r = 280, w = 10, o = 85.0, inning = "Australia Inning 1"),
                ScoreDto(r = 245, w = 10, o = 72.1, inning = "India Inning 2"),
                ScoreDto(r = 166, w = 4, o = 44.3, inning = "Australia Inning 2")
            )
        ).toDomain()

        assertEquals(2, match.inningsForTeam("India").size)
        assertEquals(2, match.inningsForTeam("Australia").size)
        assertTrue(match.unmatchedInnings().isEmpty())
        assertEquals(MatchLifecycle.LIVE, match.lifecycle)
    }

    @Test
    fun inferLifecycle_handlesFlagsAndMinimalStatusText() {
        assertEquals(
            MatchLifecycle.LIVE,
            inferLifecycle(matchStarted = null, matchEnded = null, status = "Match in progress", hasScores = true)
        )
        assertEquals(
            MatchLifecycle.RESULT,
            inferLifecycle(matchStarted = null, matchEnded = null, status = "India won by 6 wickets", hasScores = true)
        )
        assertEquals(
            MatchLifecycle.UPCOMING,
            inferLifecycle(matchStarted = false, matchEnded = false, status = "Match starts at 14:00 GMT", hasScores = false)
        )
        assertEquals(
            MatchLifecycle.RESULT,
            inferLifecycle(matchStarted = true, matchEnded = true, status = "Match drawn", hasScores = true)
        )
    }

    @Test
    fun inningScore_formatsScoreAndRunRate() {
        val inning = InningScore(runs = 155, wickets = 4, overs = 16.2, inning = "India Inning 1")
        assertEquals("155/4", inning.formattedScore)
        assertEquals("16.2", inning.formattedOvers)
        assertEquals("9.49", inning.formattedRunRate)
    }

    @Test
    fun teamInitials_handlesKnownAndCustomNames() {
        assertEquals("IND", teamInitials("India"))
        assertEquals("SA", teamInitials("South Africa"))
        assertEquals("NZ", teamInitials("New Zealand"))
        assertEquals("ENG", teamInitials("England"))
        assertEquals("WI", teamInitials("West Indies"))
        assertEquals("AUS", teamInitials("Australia"))
    }

    @Test
    fun isQuotaExceededMessage_detectsCommonQuotaResponses() {
        assertTrue(isQuotaExceededMessage("Hits Limit exceeded"))
        assertTrue(isQuotaExceededMessage("Blocked for 15 minutes"))
        assertTrue(isQuotaExceededMessage("Daily quota reached"))
        assertFalse(isQuotaExceededMessage("Invalid API Key"))
    }
}
