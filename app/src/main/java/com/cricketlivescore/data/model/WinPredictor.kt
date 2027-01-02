// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.model

import java.util.Locale
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

data class WinProbability(
    val team1Name: String,
    val team1Code: String,
    val team1Percent: Int,
    val team2Name: String,
    val team2Code: String,
    val team2Percent: Int,
    val note: String
)

/**
 * Computes a real-time win probability heuristic locally (0 API hits) for active matches:
 * - Innings 1: compares current run rate vs format par, wickets in hand (DLS-like resource curve),
 *   and overs remaining.
 * - Innings 2: compares required run rate vs current run rate, wickets in hand, target, and balls left.
 * - Test multi-innings: evaluates lead/trail relative to wickets remaining.
 * Result is smoothly clamped between 5% and 95% while the match is live.
 */
fun computeWinProbability(match: CricketMatch): WinProbability? {
    if (match.lifecycle != MatchLifecycle.LIVE) return null
    if (match.teams.size < 2 || match.innings.isEmpty()) return null

    val team1 = match.teams[0]
    val team2 = match.teams[1]
    val code1 = match.shortCodeForTeam(team1)
    val code2 = match.shortCodeForTeam(team2)

    val t1Innings = match.inningsForTeam(team1)
    val t2Innings = match.inningsForTeam(team2)

    val (rawT1Prob, note) = when (match.format) {
        MatchFormat.TEST -> computeTestProbability(match, team1, team2, t1Innings, t2Innings)
        MatchFormat.ODI -> computeLimitedOversProbability(match, maxOvers = 50.0, parScore = 270.0, team1, team2, t1Innings, t2Innings)
        MatchFormat.T20I, MatchFormat.OTHER -> computeLimitedOversProbability(match, maxOvers = 20.0, parScore = 166.0, team1, team2, t1Innings, t2Innings)
    }

    val p1 = rawT1Prob.roundToInt().coerceIn(5, 95)
    val p2 = 100 - p1
    return WinProbability(
        team1Name = team1,
        team1Code = code1,
        team1Percent = p1,
        team2Name = team2,
        team2Code = code2,
        team2Percent = p2,
        note = note
    )
}

private fun oversToBalls(overs: Double): Int {
    if (overs <= 0.0) return 0
    val whole = floor(overs).toInt()
    val frac = ((overs - whole) * 10.0).roundToInt()
    return if (frac in 0..5) whole * 6 + frac else (overs * 6.0).roundToInt()
}

/**
 * Simple Duckworth-Lewis-inspired resource factor (0.05..1.0) combining balls left & wickets in hand.
 */
private fun dlsResourceRemaining(ballsRemaining: Int, maxBalls: Int, wicketsInHand: Int): Double {
    val oversFraction = (ballsRemaining.toDouble() / maxBalls.coerceAtLeast(1)).coerceIn(0.0, 1.0)
    val wicketFraction = when (wicketsInHand.coerceIn(0, 10)) {
        10 -> 1.00
        9 -> 0.94
        8 -> 0.87
        7 -> 0.78
        6 -> 0.67
        5 -> 0.55
        4 -> 0.42
        3 -> 0.29
        2 -> 0.18
        1 -> 0.09
        else -> 0.0
    }
    return (oversFraction * 0.58 + wicketFraction * 0.42).coerceIn(0.02, 1.0)
}

private fun sigmoid(x: Double): Double = 1.0 / (1.0 + exp(-x))

private fun computeLimitedOversProbability(
    match: CricketMatch,
    maxOvers: Double,
    parScore: Double,
    team1: String,
    team2: String,
    t1Innings: List<InningScore>,
    t2Innings: List<InningScore>
): Pair<Double, String> {
    val maxBalls = (maxOvers * 6.0).roundToInt()
    val parRr = parScore / maxOvers

    val latestInning = match.innings.last()
    val battingIsTeam1 = latestInning.inning.trim().lowercase(Locale.US).startsWith(team1.trim().lowercase(Locale.US)) ||
        (t1Innings.isNotEmpty() && latestInning == t1Innings.last())
    val isSecondInnings = match.innings.size >= 2

    if (!isSecondInnings) {
        val runs = latestInning.runs
        val wickets = latestInning.wickets.coerceIn(0, 10)
        val ballsBowled = oversToBalls(latestInning.overs).coerceIn(0, maxBalls)
        val ballsRemaining = (maxBalls - ballsBowled).coerceAtLeast(0)
        val wicketsInHand = 10 - wickets
        val crr = if (ballsBowled > 0) runs * 6.0 / ballsBowled else parRr
        val expectedRemaining = parScore * dlsResourceRemaining(ballsRemaining, maxBalls, wicketsInHand) * 0.82
        val projected = runs + expectedRemaining
        // Blend run-rate momentum slightly
        val blendedProjected = projected * 0.72 + (crr * maxOvers) * 0.28
        val edge = (blendedProjected - parScore) / (parScore * 0.22)
        val battingWinProb = (sigmoid(edge) * 100.0).coerceIn(5.0, 95.0)
        val projLabel = "Proj ${projected.roundToInt()}"
        return (if (battingIsTeam1) battingWinProb else 100.0 - battingWinProb) to projLabel
    } else {
        val firstInn = match.innings.first()
        val chaseInn = match.innings.last()
        val target = firstInn.runs + 1
        val runsNeeded = (target - chaseInn.runs).coerceAtLeast(0)
        val ballsBowled = oversToBalls(chaseInn.overs).coerceIn(0, maxBalls)
        val ballsRemaining = (maxBalls - ballsBowled).coerceAtLeast(1)
        val wicketsInHand = (10 - chaseInn.wickets).coerceIn(0, 10)

        if (runsNeeded == 0) {
            val chasingProb = 95.0
            return (if (battingIsTeam1) chasingProb else 100.0 - chasingProb) to "Scores level+"
        }
        if (wicketsInHand == 0 || (ballsBowled >= maxBalls && runsNeeded > 0)) {
            val chasingProb = 5.0
            return (if (battingIsTeam1) chasingProb else 100.0 - chasingProb) to "Need $runsNeeded"
        }

        val crr = if (ballsBowled > 0) chaseInn.runs * 6.0 / ballsBowled else parRr
        val rrr = runsNeeded * 6.0 / ballsRemaining
        // Logistic model balancing RRR pressure vs CRR momentum and wickets in hand
        val rrPressure = (crr - rrr) / (parRr * 0.42)
        val wicketBonus = (wicketsInHand - 5) * 0.28
        val difficultyPenalty = ((rrr - parRr) / parRr) * 1.15
        val chaseLogit = rrPressure * 0.75 + wicketBonus - difficultyPenalty
        val chasingProb = (sigmoid(chaseLogit) * 100.0).coerceIn(5.0, 95.0)
        val note = "Need $runsNeeded off $ballsRemaining"
        return (if (battingIsTeam1) chasingProb else 100.0 - chasingProb) to note
    }
}

private fun computeTestProbability(
    match: CricketMatch,
    team1: String,
    team2: String,
    t1Innings: List<InningScore>,
    t2Innings: List<InningScore>
): Pair<Double, String> {
    val t1Total = t1Innings.sumOf { it.runs }
    val t2Total = t2Innings.sumOf { it.runs }
    val runDiff = (t1Total - t2Total).toDouble()
    val latest = match.innings.last()
    val battingIsTeam1 = t1Innings.isNotEmpty() && latest == t1Innings.last()
    val wicketsInHand = (10 - latest.wickets).coerceIn(0, 10)
    val wicketFactor = if (battingIsTeam1) (wicketsInHand - 5) * 14.0 else -(wicketsInHand - 5) * 14.0

    val adjustedEdge = (runDiff + wicketFactor) / 165.0
    val p1 = (sigmoid(adjustedEdge) * 100.0).coerceIn(5.0, 95.0)
    val note = when {
        runDiff > 0 -> "${match.shortCodeForTeam(team1)} +${runDiff.roundToInt()}"
        runDiff < 0 -> "${match.shortCodeForTeam(team2)} +${(-runDiff).roundToInt()}"
        else -> "Level"
    }
    return p1 to note
}
