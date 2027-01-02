// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.MatchSquad
import com.cricketlivescore.data.model.SquadPlayer
import com.cricketlivescore.data.model.SquadPlayerSkill
import com.cricketlivescore.data.model.TeamSquad
import com.cricketlivescore.ui.components.BattingMilestoneBadge
import com.cricketlivescore.ui.components.BowlerPerformance
import com.cricketlivescore.ui.components.LeadershipRole
import com.cricketlivescore.ui.components.classifyBowlerPerformance
import com.cricketlivescore.ui.components.computeYetToBatPlayers
import com.cricketlivescore.ui.components.isRetiredHurt
import com.cricketlivescore.ui.components.parsePlayerNameMarkers
import com.cricketlivescore.ui.components.resolveBattingMilestone
import com.cricketlivescore.ui.components.resolvePurpleCapBowlerIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestonesAndSquadTest {

    @Test
    fun resolveBattingMilestone_handlesGoldenCenturyLettersAndDucks() {
        assertEquals(BattingMilestoneBadge.CENTURY_1, resolveBattingMilestone(100, 90, true, "not out"))
        assertEquals("C", BattingMilestoneBadge.CENTURY_1.letters)
        assertEquals(BattingMilestoneBadge.CENTURY_2, resolveBattingMilestone(204, 210, false, "b Starc"))
        assertEquals("CC", BattingMilestoneBadge.CENTURY_2.letters)
        assertEquals(BattingMilestoneBadge.CENTURY_3, resolveBattingMilestone(312, 340, true, "not out"))
        assertEquals("CCC", BattingMilestoneBadge.CENTURY_3.letters)
        assertEquals(BattingMilestoneBadge.CENTURY_4, resolveBattingMilestone(400, 500, true, "not out"))
        assertEquals("CCCC", BattingMilestoneBadge.CENTURY_4.letters)
        assertEquals(BattingMilestoneBadge.GOLDEN_DUCK, resolveBattingMilestone(0, 1, false, "lbw b Bumrah"))
        assertEquals(BattingMilestoneBadge.DUCK, resolveBattingMilestone(0, 6, false, "c Pant b Lyon"))
        assertNull(resolveBattingMilestone(0, 0, true, "not out"))
        assertNull(resolveBattingMilestone(0, 0, false, "did not bat"))
        assertNull(resolveBattingMilestone(0, 3, false, "retired hurt"))
        assertNull(resolveBattingMilestone(88, 70, true, "not out"))
    }

    @Test
    fun isRetiredHurt_detectsAllCommonVariants() {
        assertTrue(isRetiredHurt("retired hurt"))
        assertTrue(isRetiredHurt("Ret Hurt"))
        assertTrue(isRetiredHurt("retired - hurt"))
        assertTrue(isRetiredHurt("ret. hurt"))
        assertFalse(isRetiredHurt("not out"))
        assertFalse(isRetiredHurt("c Pant b Starc"))
    }

    @Test
    fun resolvePurpleCapAndBowlerPerformance_classifyBestAndExpensive() {
        val noWickets = listOf(
            BowlingRow("b1", "A", 4.0, 0, 20, 0, 5.0),
            BowlingRow("b2", "B", 4.0, 0, 30, 0, 7.5)
        )
        assertNull(resolvePurpleCapBowlerIndex(noWickets))

        val bowling = listOf(
            BowlingRow("b1", "Pacer A", 4.0, 0, 32, 2, 8.0),
            BowlingRow("b2", "Spinner B", 4.0, 1, 20, 3, 5.0),
            BowlingRow("b3", "Expensive C", 3.0, 0, 36, 0, 12.0)
        )
        assertEquals(1, resolvePurpleCapBowlerIndex(bowling))

        val perf = classifyBowlerPerformance(bowling)
        assertEquals(BowlerPerformance.BEST, perf[1])
        assertEquals(BowlerPerformance.EXPENSIVE, perf[2])
        assertEquals(BowlerPerformance.NEUTRAL, perf[0])
    }

    @Test
    fun parsePlayerNameMarkers_detectsLowercaseCaptainViceCaptainAndWk() {
        val c = parsePlayerNameMarkers("Rohit Sharma (c)")
        assertEquals("Rohit Sharma", c.cleanName)
        assertEquals(LeadershipRole.CAPTAIN, c.leadership)
        assertEquals("c", c.leadership?.badge)

        val vc = parsePlayerNameMarkers("Jasprit Bumrah (vc)")
        assertEquals("Jasprit Bumrah", vc.cleanName)
        assertEquals(LeadershipRole.VICE_CAPTAIN, vc.leadership)
        assertEquals("vc", vc.leadership?.badge)

        val cwk = parsePlayerNameMarkers("Rishabh Pant (c & wk) †")
        assertEquals("Rishabh Pant", cwk.cleanName)
        assertEquals(LeadershipRole.CAPTAIN, cwk.leadership)
        assertTrue(cwk.isWicketkeeper)
    }

    @Test
    fun computeYetToBatPlayers_strictlyFiltersPlayingXiAndExcludesBench() {
        val inning = InningCard(
            inning = "India Inning 1",
            batting = listOf(BattingRow("p1", "Rohit Sharma (c)", "b Starc", 35, 22, 4, 2, 159.1)),
            bowling = emptyList(),
            extras = null,
            totalRuns = 35,
            totalWickets = 1,
            totalOvers = 3.4,
            runRate = 9.5
        )
        val playingXiSquad = MatchSquad(
            matchId = "m-1",
            teams = listOf(
                TeamSquad(
                    teamName = "India",
                    shortName = "IND",
                    players = listOf(
                        SquadPlayer("p1", "Rohit Sharma (c)", "Batter"),
                        SquadPlayer("p2", "Virat Kohli", "Batter"),
                        SquadPlayer("p3", "Rishabh Pant (wk)", "WK-Batsman"),
                        SquadPlayer("p4", "Jasprit Bumrah (vc)", "Bowler"),
                        SquadPlayer("p12", "Reserve Player", "Substitute")
                    )
                )
            )
        )
        val ytb = computeYetToBatPlayers(inning, listOf(inning), matchSquad = playingXiSquad)
        assertEquals(3, ytb.size)
        assertTrue(ytb.none { it.name.contains("Rohit") })
        assertTrue(ytb.none { it.name.contains("Reserve") })
        assertEquals(SquadPlayerSkill.WICKETKEEPER, ytb.first { it.name.contains("Pant") }.skill)
        assertEquals(SquadPlayerSkill.BOWLER, ytb.first { it.name.contains("Bumrah") }.skill)

        // Oversized 15-player tour squad must NOT dump bench players into Yet to Bat
        val oversizedSquad = MatchSquad(
            matchId = "m-2",
            teams = listOf(
                TeamSquad(
                    teamName = "India",
                    shortName = "IND",
                    players = (1..15).map { idx -> SquadPlayer("p$idx", "Player $idx", "Batter") }
                )
            )
        )
        assertTrue(computeYetToBatPlayers(inning, listOf(inning), matchSquad = oversizedSquad).isEmpty())
    }
}
