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
import com.cricketlivescore.ui.components.LeadershipRole
import com.cricketlivescore.ui.components.computeYetToBatPlayers
import com.cricketlivescore.ui.components.parsePlayerNameMarkers
import com.cricketlivescore.ui.components.resolveBattingMilestone
import com.cricketlivescore.ui.components.resolvePurpleCapBowlerIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestonesAndSquadTest {

    @Test
    fun resolveBattingMilestone_handlesCapsAndDucks() {
        assertEquals(BattingMilestoneBadge.CAP_100, resolveBattingMilestone(100, 90, true, "not out"))
        assertEquals(BattingMilestoneBadge.CAP_200, resolveBattingMilestone(204, 210, false, "b Starc"))
        assertEquals(BattingMilestoneBadge.CAP_300, resolveBattingMilestone(312, 340, true, "not out"))
        assertEquals(BattingMilestoneBadge.CAP_400, resolveBattingMilestone(400, 500, true, "not out"))
        assertEquals(BattingMilestoneBadge.GOLDEN_DUCK, resolveBattingMilestone(0, 1, false, "lbw b Bumrah"))
        assertEquals(BattingMilestoneBadge.DUCK, resolveBattingMilestone(0, 6, false, "c Pant b Lyon"))
        assertNull(resolveBattingMilestone(0, 0, true, "not out"))
        assertNull(resolveBattingMilestone(0, 0, false, "did not bat"))
        assertNull(resolveBattingMilestone(88, 70, true, "not out"))
    }

    @Test
    fun resolvePurpleCapBowlerIndex_prefersMostWicketsThenBestEconomy() {
        val noWickets = listOf(
            BowlingRow("b1", "A", 4.0, 0, 20, 0, 5.0),
            BowlingRow("b2", "B", 4.0, 0, 30, 0, 7.5)
        )
        assertNull(resolvePurpleCapBowlerIndex(noWickets))

        val bowling = listOf(
            BowlingRow("b1", "Pacer A", 4.0, 0, 32, 3, 8.0),
            BowlingRow("b2", "Spinner B", 4.0, 1, 20, 3, 5.0),
            BowlingRow("b3", "Bowler C", 3.0, 0, 25, 1, 8.3)
        )
        assertEquals(1, resolvePurpleCapBowlerIndex(bowling))
    }

    @Test
    fun parsePlayerNameMarkers_detectsCaptainViceCaptainAndWk() {
        val c = parsePlayerNameMarkers("Rohit Sharma (c)")
        assertEquals("Rohit Sharma", c.cleanName)
        assertEquals(LeadershipRole.CAPTAIN, c.leadership)

        val vc = parsePlayerNameMarkers("Jasprit Bumrah (vc)")
        assertEquals("Jasprit Bumrah", vc.cleanName)
        assertEquals(LeadershipRole.VICE_CAPTAIN, vc.leadership)

        val cwk = parsePlayerNameMarkers("Rishabh Pant (c & wk) †")
        assertEquals("Rishabh Pant", cwk.cleanName)
        assertEquals(LeadershipRole.CAPTAIN, cwk.leadership)
        assertTrue(cwk.isWicketkeeper)
    }

    @Test
    fun computeYetToBatPlayers_pullsFromMatchSquadAndFiltersBatted() {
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
        val squad = MatchSquad(
            matchId = "m-1",
            teams = listOf(
                TeamSquad(
                    teamName = "India",
                    shortName = "IND",
                    players = listOf(
                        SquadPlayer("p1", "Rohit Sharma (c)", "Batter"),
                        SquadPlayer("p2", "Virat Kohli", "Batter"),
                        SquadPlayer("p3", "Rishabh Pant (wk)", "WK-Batsman"),
                        SquadPlayer("p4", "Jasprit Bumrah (vc)", "Bowler")
                    )
                )
            )
        )
        val ytb = computeYetToBatPlayers(inning, listOf(inning), matchSquad = squad)
        assertEquals(3, ytb.size)
        assertTrue(ytb.none { it.name.contains("Rohit") })
        assertEquals(SquadPlayerSkill.WICKETKEEPER, ytb.first { it.name.contains("Pant") }.skill)
        assertEquals(SquadPlayerSkill.BOWLER, ytb.first { it.name.contains("Bumrah") }.skill)
    }
}
