// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.detectTestMatchDay
import com.cricketlivescore.ui.components.ActiveBatterRole
import com.cricketlivescore.ui.components.resolveActiveBatterRoles
import com.cricketlivescore.ui.components.resolveCurrentBowlerIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TestDayAndScorecardRolesTest {

    @Test
    fun detectTestMatchDay_parsesStatusAndOrdinalAndFallback() {
        val now = 1_700_000_000_000L
        val oneDayMs = 24L * 60L * 60L * 1000L

        assertEquals(
            3,
            detectTestMatchDay(
                format = MatchFormat.TEST,
                lifecycle = MatchLifecycle.LIVE,
                status = "Day 3: Stumps",
                name = "India vs Australia",
                startMillis = now - 2 * oneDayMs,
                nowMillis = now
            )
        )
        assertEquals(
            4,
            detectTestMatchDay(
                format = MatchFormat.TEST,
                lifecycle = MatchLifecycle.LIVE,
                status = "4th day - Tea Break",
                name = "England vs South Africa",
                startMillis = 0L,
                nowMillis = now
            )
        )
        assertEquals(
            5,
            detectTestMatchDay(
                format = MatchFormat.TEST,
                lifecycle = MatchLifecycle.LIVE,
                status = "Live",
                name = "2nd Test, Day 5",
                startMillis = 0L,
                nowMillis = now
            )
        )
        // Timestamp fallback when status has no "Day X" text
        assertEquals(
            2,
            detectTestMatchDay(
                format = MatchFormat.TEST,
                lifecycle = MatchLifecycle.LIVE,
                status = "Australia lead by 112 runs",
                name = "India vs Australia",
                startMillis = now - (26L * 60L * 60L * 1000L),
                nowMillis = now
            )
        )
        // Non-Test formats always return null
        assertNull(
            detectTestMatchDay(
                format = MatchFormat.ODI,
                lifecycle = MatchLifecycle.LIVE,
                status = "Day 1: Live",
                name = "India vs Australia",
                startMillis = now,
                nowMillis = now
            )
        )
    }

    @Test
    fun resolveActiveBatterRoles_defaultsAndUsesCommentary() {
        val batting = listOf(
            BattingRow("p1", "Jack Edwards", "not out", 42, 30, 5, 1, 140.0),
            BattingRow("p2", "Moises Henriques", "c Marsh b Starc", 18, 12, 2, 0, 150.0),
            BattingRow("p3", "Jordan Silk", "batting", 27, 20, 3, 0, 135.0)
        )

        val fallback = resolveActiveBatterRoles(batting, latestCommentaryBatsman = null)
        assertEquals(ActiveBatterRole.ON_STRIKE, fallback[0])
        assertEquals(ActiveBatterRole.NON_STRIKER, fallback[2])
        assertNull(fallback[1])

        val fromComm = resolveActiveBatterRoles(batting, latestCommentaryBatsman = "Jordan Silk")
        assertEquals(ActiveBatterRole.ON_STRIKE, fromComm[2])
        assertEquals(ActiveBatterRole.NON_STRIKER, fromComm[0])
    }

    @Test
    fun resolveCurrentBowlerIndex_prefersCommentaryThenPartialOver() {
        val bowling = listOf(
            BowlingRow("b1", "Mitchell Starc", 4.0, 0, 28, 1, 7.0),
            BowlingRow("b2", "Pat Cummins", 3.2, 0, 21, 0, 6.3),
            BowlingRow("b3", "Josh Hazlewood", 3.0, 1, 14, 1, 4.7)
        )

        assertEquals(1, resolveCurrentBowlerIndex(bowling, latestCommentaryBowler = null, isLiveInning = true))
        assertEquals(0, resolveCurrentBowlerIndex(bowling, latestCommentaryBowler = "Starc", isLiveInning = true))
        assertNull(resolveCurrentBowlerIndex(bowling, latestCommentaryBowler = "Starc", isLiveInning = false))
    }
}
