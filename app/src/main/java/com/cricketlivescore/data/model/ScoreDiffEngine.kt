// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.model

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Compact score snapshot used to diff live scorecard/match refreshes with zero extra API calls.
 */
data class ScoreSnapshot(
    val matchId: String,
    val inningIndex: Int,
    val inningLabel: String,
    val teamCode: String,
    val runs: Int,
    val wickets: Int,
    val balls: Int,
    val oversDisplay: String
)

/**
 * Delta event emitted whenever a live match score advances between two snapshots.
 */
data class ScoreDeltaEvent(
    val eventId: String,
    val matchId: String,
    val eventType: BallEventType,
    val runsDelta: Int,
    val wicketsDelta: Int,
    val ballsDelta: Int,
    val inningChanged: Boolean,
    val commentaryBall: CommentaryBall,
    val momentEvent: MatchMomentEvent?
)

/**
 * Converts cricket overs notation (e.g., `16.2` = 16 overs, 2 balls) to total legal balls (`98`).
 */
fun oversToBalls(overs: Double): Int {
    if (overs <= 0.0 || overs.isNaN() || overs.isInfinite()) return 0
    val wholeOvers = floor(overs).toInt()
    val fracBalls = ((overs - wholeOvers) * 10.0).roundToInt().coerceIn(0, 5)
    return wholeOvers * 6 + fracBalls
}

/**
 * Converts total legal balls back to cricket overs notation (e.g., `290` -> `"48.2"`).
 */
fun ballsToOversLabel(balls: Int): String {
    val safe = balls.coerceAtLeast(0)
    return "${safe / 6}.${safe % 6}"
}

/**
 * Extracts a normalized [ScoreSnapshot] from the latest inning of a match/scorecard pair.
 */
fun buildScoreSnapshot(
    match: CricketMatch,
    scorecard: MatchScorecard? = null
): ScoreSnapshot? {
    val scInnings = scorecard?.innings.orEmpty()
    if (scInnings.isNotEmpty()) {
        val idx = scInnings.lastIndex
        val inn = scInnings[idx]
        val runs = inn.totalRuns ?: inn.batting.sumOf { it.runs } + (inn.extras?.total ?: 0)
        val wickets = inn.totalWickets ?: inn.batting.count { !it.isNotOut }
        val overs = inn.totalOvers ?: inn.bowling.sumOf { it.overs }
        val balls = oversToBalls(overs)
        val teamCode = inferInningTeamCode(match, inn.inning)
        return ScoreSnapshot(
            matchId = match.id,
            inningIndex = idx,
            inningLabel = inn.inning.ifBlank { "Innings ${idx + 1}" },
            teamCode = teamCode,
            runs = runs,
            wickets = wickets,
            balls = balls,
            oversDisplay = if (balls > 0) ballsToOversLabel(balls) else formatOvers(overs)
        )
    }

    val matchInnings = match.innings
    if (matchInnings.isNotEmpty()) {
        val idx = matchInnings.lastIndex
        val inn = matchInnings[idx]
        val balls = oversToBalls(inn.overs)
        return ScoreSnapshot(
            matchId = match.id,
            inningIndex = idx,
            inningLabel = inn.inning.ifBlank { "Innings ${idx + 1}" },
            teamCode = inferInningTeamCode(match, inn.inning),
            runs = inn.runs,
            wickets = inn.wickets,
            balls = balls,
            oversDisplay = if (balls > 0) ballsToOversLabel(balls) else formatOvers(inn.overs)
        )
    }
    return null
}

private fun inferInningTeamCode(match: CricketMatch, inningLabel: String): String {
    val lower = inningLabel.lowercase()
    val matchedTeam = match.teams.firstOrNull { team ->
        val tLower = team.trim().lowercase()
        tLower.isNotEmpty() && lower.contains(tLower)
    }
    if (matchedTeam != null) return match.shortCodeForTeam(matchedTeam)
    val prefix = inningLabel.substringBefore("Inning", missingDelimiterValue = "")
        .substringBefore("inning", missingDelimiterValue = "")
        .trim()
    if (prefix.isNotEmpty()) return match.shortCodeForTeam(prefix)
    return match.teams.firstOrNull()?.let { match.shortCodeForTeam(it) }.orEmpty().ifBlank { "BAT" }
}

/**
 * Diffs [previous] and [current] snapshots to emit an instant local ball-by-ball commentary line,
 * live ground animation trigger, and optional floating pop-up event without extra API calls.
 */
fun diffScoreSnapshots(
    previous: ScoreSnapshot?,
    current: ScoreSnapshot,
    sequenceId: Long
): ScoreDeltaEvent? {
    if (previous == null) return null
    if (previous.matchId != current.matchId) return null

    // Innings changed (new innings started)
    if (current.inningIndex > previous.inningIndex) {
        val overTag = current.oversDisplay.ifBlank { "0.0" }
        val text = "Innings break! ${current.teamCode} start ${current.inningLabel} at ${current.runs}/${current.wickets}"
        val ball = CommentaryBall(
            id = "${current.matchId}_diff_inn_${sequenceId}",
            overLabel = overTag,
            inning = current.inningLabel,
            batsman = "",
            bowler = "",
            runs = current.runs,
            text = text,
            eventType = BallEventType.OTHER
        )
        return ScoreDeltaEvent(
            eventId = ball.id,
            matchId = current.matchId,
            eventType = BallEventType.OTHER,
            runsDelta = 0,
            wicketsDelta = 0,
            ballsDelta = 0,
            inningChanged = true,
            commentaryBall = ball,
            momentEvent = null
        )
    }

    // Ignore stale/regressed snapshots
    val runsDelta = current.runs - previous.runs
    val wicketsDelta = current.wickets - previous.wickets
    val ballsDelta = current.balls - previous.balls
    if (runsDelta <= 0 && wicketsDelta <= 0 && ballsDelta <= 0) return null

    val overLabel = current.oversDisplay.ifBlank { ballsToOversLabel(current.balls) }
    val scoreText = "${current.teamCode} ${current.runs}/${current.wickets}"

    val eventType: BallEventType
    val lineText: String
    var moment: MatchMomentEvent? = null
    val eventId = "${current.matchId}_diff_${current.inningIndex}_${current.runs}_${current.wickets}_${current.balls}_$sequenceId"

    when {
        wicketsDelta >= 1 -> {
            eventType = BallEventType.WICKET
            val extraRunsNote = if (runsDelta > 0) " (+$runsDelta run${if (runsDelta == 1) "" else "s"})" else ""
            lineText = if (wicketsDelta == 1) {
                "$overLabel: WICKET! New batter incoming — $scoreText$extraRunsNote"
            } else {
                "$overLabel: $wicketsDelta WICKETS! Quick strikes — $scoreText$extraRunsNote"
            }
            moment = MatchMomentEvent(
                eventId = "${eventId}_wkt",
                kind = MatchMomentKind.WICKET_GENERIC,
                title = "OUT — Wicket!",
                subtitle = scoreText
            )
        }

        runsDelta == 6 -> {
            eventType = BallEventType.SIX
            lineText = "$overLabel: SIX! Maximum over the ropes, ${current.teamCode} move to ${current.runs}/${current.wickets}"
            moment = MatchMomentEvent(
                eventId = "${eventId}_6",
                kind = MatchMomentKind.BOUNDARY_SIX,
                title = "6! SIX!",
                subtitle = scoreText
            )
        }

        runsDelta == 4 -> {
            eventType = BallEventType.FOUR
            lineText = "$overLabel: FOUR! Boundary scored, ${current.teamCode} move to ${current.runs}/${current.wickets}"
            moment = MatchMomentEvent(
                eventId = "${eventId}_4",
                kind = MatchMomentKind.BOUNDARY_FOUR,
                title = "4! FOUR!",
                subtitle = scoreText
            )
        }

        runsDelta == 0 && ballsDelta >= 1 -> {
            eventType = BallEventType.DOT
            lineText = if (ballsDelta == 1) {
                "$overLabel: DOT ball. Tight line, ${current.teamCode} stay at ${current.runs}/${current.wickets}"
            } else {
                "$overLabel: $ballsDelta dot balls bowled, ${current.teamCode} at ${current.runs}/${current.wickets}"
            }
        }

        runsDelta == 1 -> {
            eventType = BallEventType.SINGLE
            lineText = "$overLabel: 1 run taken, ${current.teamCode} move to ${current.runs}/${current.wickets}"
        }

        runsDelta == 2 -> {
            eventType = BallEventType.DOUBLE
            lineText = "$overLabel: 2 runs! Good running, ${current.teamCode} move to ${current.runs}/${current.wickets}"
        }

        runsDelta == 3 -> {
            eventType = BallEventType.TRIPLE
            lineText = "$overLabel: 3 runs! Hard push through the gap, ${current.teamCode} move to ${current.runs}/${current.wickets}"
        }

        runsDelta > 6 -> {
            eventType = BallEventType.FOUR
            lineText = "$overLabel: +$runsDelta runs added! ${current.teamCode} surge to ${current.runs}/${current.wickets}"
            moment = MatchMomentEvent(
                eventId = "${eventId}_burst",
                kind = MatchMomentKind.BOUNDARY_FOUR,
                title = "+$runsDelta Runs!",
                subtitle = scoreText
            )
        }

        else -> {
            eventType = BallEventType.OTHER
            lineText = "$overLabel: +$runsDelta runs, ${current.teamCode} now ${current.runs}/${current.wickets}"
        }
    }

    val ball = CommentaryBall(
        id = eventId,
        overLabel = overLabel,
        inning = current.inningLabel,
        batsman = current.teamCode,
        bowler = "Live Score Delta",
        runs = runsDelta.coerceAtLeast(0),
        text = lineText,
        eventType = eventType
    )

    return ScoreDeltaEvent(
        eventId = eventId,
        matchId = current.matchId,
        eventType = eventType,
        runsDelta = runsDelta.coerceAtLeast(0),
        wicketsDelta = wicketsDelta.coerceAtLeast(0),
        ballsDelta = ballsDelta.coerceAtLeast(0),
        inningChanged = false,
        commentaryBall = ball,
        momentEvent = moment
    )
}
