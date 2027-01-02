// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.model.BallEventType
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.CommentaryBall
import com.cricketlivescore.data.model.MatchCommentary
import com.cricketlivescore.data.model.MatchMomentKind
import com.cricketlivescore.data.model.detectMomentEventsFromCommentary
import com.cricketlivescore.ui.components.BowlerSkill
import com.cricketlivescore.ui.components.GroundBallOutcome
import com.cricketlivescore.ui.components.ShotDirection
import com.cricketlivescore.ui.components.outcomeFromBall
import com.cricketlivescore.ui.components.parseShotDirection
import com.cricketlivescore.ui.components.resolveBowlerSkill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveGroundAndSkillsTest {

    @Test
    fun resolveBowlerSkill_prefersApiStyleKeywords() {
        assertEquals(BowlerSkill.SPINNER, resolveBowlerSkill("Unknown Bowler", apiRoleOrStyle = "Right-arm offbreak"))
        assertEquals(BowlerSkill.SPINNER, resolveBowlerSkill("Unknown Bowler", apiRoleOrStyle = "Left-arm orthodox spin"))
        assertEquals(BowlerSkill.PACER, resolveBowlerSkill("Unknown Bowler", apiRoleOrStyle = "Right-arm fast-medium"))
        assertEquals(BowlerSkill.ALL_ROUNDER, resolveBowlerSkill("Unknown Bowler", apiRoleOrStyle = "Bowling Allrounder"))
    }

    @Test
    fun resolveBowlerSkill_usesKnownPlayersAndBattingOrderFallback() {
        assertEquals(BowlerSkill.SPINNER, resolveBowlerSkill("Kuldeep Yadav"))
        assertEquals(BowlerSkill.PACER, resolveBowlerSkill("Jasprit Bumrah"))
        assertEquals(BowlerSkill.ALL_ROUNDER, resolveBowlerSkill("Hardik Pandya"))

        val batting = List(6) { idx ->
            BattingRow(
                playerId = "p$idx",
                name = if (idx == 4) "Local Player" else "Batter $idx",
                dismissalText = "not out",
                runs = 28,
                balls = 20,
                fours = 2,
                sixes = 1,
                strikeRate = 140.0,
                isNotOut = true
            )
        }
        assertEquals(BowlerSkill.ALL_ROUNDER, resolveBowlerSkill("Local Player", battingRows = batting))
        assertEquals(BowlerSkill.PACER, resolveBowlerSkill("Tail Bowler", battingRows = batting))
    }

    @Test
    fun detectMomentEventsFromCommentary_detectsFourAndSix() {
        val comm = MatchCommentary(
            matchId = "m-1",
            balls = listOf(
                CommentaryBall(
                    id = "b-6",
                    overLabel = "18.2",
                    runs = 6,
                    isWicket = false,
                    text = "Launched straight over long-on!",
                    batsman = "Kohli",
                    bowler = "Starc",
                    eventType = BallEventType.SIX
                ),
                CommentaryBall(
                    id = "b-4",
                    overLabel = "18.1",
                    runs = 4,
                    isWicket = false,
                    text = "Crisp drive through extra cover",
                    batsman = "Kohli",
                    bowler = "Starc",
                    eventType = BallEventType.FOUR
                )
            )
        )
        val events = detectMomentEventsFromCommentary("m-1", comm)
        assertTrue(events.any { it.kind == MatchMomentKind.BOUNDARY_SIX && it.title.contains("6") })
        assertTrue(events.any { it.kind == MatchMomentKind.BOUNDARY_FOUR && it.title.contains("4") })
    }

    @Test
    fun parseShotDirection_mapsCommonCommentaryDirections() {
        assertEquals(ShotDirection.EXTRA_COVER, parseShotDirection("Driven sweetly through extra cover"))
        assertEquals(ShotDirection.DEEP_MIDWICKET, parseShotDirection("Pulled hard into deep midwicket"))
        assertEquals(ShotDirection.LONG_ON, parseShotDirection("Lofted cleanly over long-on"))
        assertEquals(ShotDirection.THIRD_MAN, parseShotDirection("Guided down to third man"))
        assertEquals(ShotDirection.FINE_LEG, parseShotDirection("Flicked away to fine leg"))
        assertEquals(ShotDirection.STRAIGHT, parseShotDirection("Punched straight down the ground"))
    }

    @Test
    fun outcomeFromBall_mapsEventTypesAndRuns() {
        fun ball(type: BallEventType, runs: Int) = CommentaryBall(
            id = "id-$type-$runs",
            overLabel = "1.1",
            runs = runs,
            isWicket = type == BallEventType.WICKET,
            text = "",
            batsman = "A",
            bowler = "B",
            eventType = type
        )
        assertEquals(GroundBallOutcome.DOT, outcomeFromBall(ball(BallEventType.DOT, 0)))
        assertEquals(GroundBallOutcome.SINGLE, outcomeFromBall(ball(BallEventType.SINGLE, 1)))
        assertEquals(GroundBallOutcome.DOUBLE, outcomeFromBall(ball(BallEventType.DOUBLE, 2)))
        assertEquals(GroundBallOutcome.TRIPLE, outcomeFromBall(ball(BallEventType.TRIPLE, 3)))
        assertEquals(GroundBallOutcome.FOUR, outcomeFromBall(ball(BallEventType.FOUR, 4)))
        assertEquals(GroundBallOutcome.SIX, outcomeFromBall(ball(BallEventType.SIX, 6)))
        assertEquals(GroundBallOutcome.WICKET, outcomeFromBall(ball(BallEventType.WICKET, 0)))
        assertEquals(GroundBallOutcome.FOUR, outcomeFromBall(ball(BallEventType.NORMAL, 4)))
        assertEquals(GroundBallOutcome.TRIPLE, outcomeFromBall(ball(BallEventType.NORMAL, 3)))
    }
}
