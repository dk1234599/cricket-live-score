// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

enum class ActiveBatterRole {
    ON_STRIKE,
    NON_STRIKER
}

enum class BowlerSkill(val label: String) {
    SPINNER("Spinner"),
    PACER("Pacer"),
    ALL_ROUNDER("All-Rounder")
}

private val KNOWN_ALL_ROUNDERS = setOf(
    "hardik pandya", "ben stokes", "ravindra jadeja", "ravichandran ashwin", "axar patel",
    "washington sundar", "cameron green", "mitchell marsh", "glenn maxwell", "shakib al hasan",
    "sam curran", "chris woakes", "jason holder", "andre russell", "marcus stoinis",
    "liam livingstone", "mitchell santner", "wanindu hasaranga", "rachin ravindra",
    "shivam dube", "abhishek sharma", "nitish reddy", "shardul thakur", "moeen ali",
    "mehidy hasan", "marco jansen", "aiden markram", "darryl mitchell", "daryl mitchell",
    "sikandar raza", "azmatullah omarzai", "mohammad nabi", "glenn phillips", "jacob bethell",
    "beau webster", "aaron hardie", "matthew short", "jack edwards", "ashton agar"
)

private val KNOWN_SPINNERS = setOf(
    "kuldeep yadav", "nathan lyon", "adam zampa", "rashid khan", "keshav maharaj",
    "sunil narine", "yuzvendra chahal", "varun chakravarthy", "ravi bishnoi", "ish sodhi",
    "mujeeb ur rahman", "noor ahmad", "maheesh theekshana", "tabraiz shamsi", "adil rashid",
    "jack leach", "shoaib bashir", "todd murphy", "matthew kuhnemann", "abrar ahmed",
    "sajid khan", "noman ali", "taijul islam", "prabath jayasuriya", "gudakesh motie",
    "akeal hosein", "adam hose", "tanveer sangha", "shreyanka patil", "deepti sharma",
    "sophie ecclestone", "amelia kerr", "alana king", "ashleigh gardner", "radha yadav",
    "nonkululeko mlaba", "sadia iqbal", "nashra sandhu"
)

private val KNOWN_PACERS = setOf(
    "jasprit bumrah", "mitchell starc", "pat cummins", "josh hazlewood", "kagiso rabada",
    "trent boult", "shaheen afridi", "mohammed shami", "mohammed siraj", "jofra archer",
    "mark wood", "scott boland", "anrich nortje", "matt henry", "lockie ferguson",
    "haris rauf", "naseem shah", "arshdeep singh", "taskin ahmed", "mustafizur rahman",
    "alzarri joseph", "shamar joseph", "lungi ngidi", "gerald coetzee", "gus atkinson",
    "brydon carse", "oliver stone", "reece topley", "khaleel ahmed", "mukesh kumar",
    "prasidh krishna", "akash deep", "harshit rana", "jhye richardson", "nathan ellis",
    "spencer johnson", "xavier bartlett", "sean abbott", "kyle jamieson", "tim southee",
    "william o'rourke", "renuka singh", "megan schutt", "annabel sutherland", "lauren bell"
)

/**
 * Resolves a bowler's skill icon (`SPINNER`, `PACER`, `ALL_ROUNDER`) from API role/bowling style
 * when available, with smart batting-presence and known-player fallback matching.
 */
fun resolveBowlerSkill(
    bowlerName: String,
    battingRows: List<BattingRow> = emptyList(),
    apiRoleOrStyle: String? = null
): BowlerSkill {
    val styleLower = apiRoleOrStyle?.trim()?.lowercase(Locale.US).orEmpty()
    if (styleLower.isNotEmpty()) {
        if (styleLower.contains("allrounder") || styleLower.contains("all-rounder") || styleLower.contains("all rounder")) {
            return BowlerSkill.ALL_ROUNDER
        }
        val isSpinStyle = styleLower.contains("spin") || styleLower.contains("offbreak") ||
            styleLower.contains("legbreak") || styleLower.contains("orthodox") ||
            styleLower.contains("chinaman") || styleLower.contains("wrist") ||
            styleLower.contains("googly")
        val isPaceStyle = styleLower.contains("fast") || styleLower.contains("medium") ||
            styleLower.contains("pace") || styleLower.contains("seam")
        if (isSpinStyle) return BowlerSkill.SPINNER
        if (isPaceStyle) return BowlerSkill.PACER
    }

    val cleanName = bowlerName.trim().lowercase(Locale.US)
    if (KNOWN_ALL_ROUNDERS.any { namesLikelyMatch(cleanName, it) }) return BowlerSkill.ALL_ROUNDER
    if (KNOWN_SPINNERS.any { namesLikelyMatch(cleanName, it) }) return BowlerSkill.SPINNER
    if (KNOWN_PACERS.any { namesLikelyMatch(cleanName, it) }) return BowlerSkill.PACER

    // Infer all-rounder if this bowler batted in the top 7 or scored 20+ runs in the same inning
    val matchingBatIdx = battingRows.indexOfFirst { namesLikelyMatch(it.name, cleanName) }
    if (matchingBatIdx >= 0) {
        val row = battingRows[matchingBatIdx]
        if (matchingBatIdx <= 6 || row.runs >= 20) return BowlerSkill.ALL_ROUNDER
    }

    return BowlerSkill.PACER
}

/**
 * Assigns ON_STRIKE / NON_STRIKER roles to active (not-out) batters in a scorecard inning.
 * Uses the latest commentary batter name if available; otherwise defaults to the first active
 * batter as on-strike and the second as non-striker.
 */
fun resolveActiveBatterRoles(
    batting: List<BattingRow>,
    latestCommentaryBatsman: String? = null
): Map<Int, ActiveBatterRole> {
    val activeIndices = batting.mapIndexedNotNull { idx, row -> if (row.isNotOut) idx else null }
    if (activeIndices.isEmpty()) return emptyMap()

    val cleanStrikeName = latestCommentaryBatsman?.trim()?.lowercase(Locale.US).orEmpty()
    val matchedStrikeIdx = if (cleanStrikeName.isNotEmpty()) {
        activeIndices.firstOrNull { idx ->
            namesLikelyMatch(batting[idx].name, cleanStrikeName)
        }
    } else {
        null
    }

    val strikeIdx = matchedStrikeIdx ?: activeIndices.first()
    val result = LinkedHashMap<Int, ActiveBatterRole>()
    result[strikeIdx] = ActiveBatterRole.ON_STRIKE
    activeIndices.filter { it != strikeIdx }.take(1).forEach { nonStrikeIdx ->
        result[nonStrikeIdx] = ActiveBatterRole.NON_STRIKER
    }
    return result
}

/**
 * Identifies the currently bowling bowler row index for an active live inning.
 * Prefers the latest commentary bowler name; falls back to the last bowler with an incomplete
 * over, or the final bowler row if all completed whole overs.
 */
fun resolveCurrentBowlerIndex(
    bowling: List<BowlingRow>,
    latestCommentaryBowler: String? = null,
    isLiveInning: Boolean = true
): Int? {
    if (!isLiveInning || bowling.isEmpty()) return null

    val cleanBowlerName = latestCommentaryBowler?.trim()?.lowercase(Locale.US).orEmpty()
    if (cleanBowlerName.isNotEmpty()) {
        val matched = bowling.indexOfFirst { row -> namesLikelyMatch(row.name, cleanBowlerName) }
        if (matched >= 0) return matched
    }

    val partialIdx = bowling.indexOfLast { row ->
        row.overs > 0.0 && abs(row.overs - floor(row.overs)) > 0.01
    }
    return if (partialIdx >= 0) partialIdx else bowling.lastIndex
}

private fun namesLikelyMatch(candidate: String, targetLower: String): Boolean {
    val c = candidate.trim().lowercase(Locale.US)
    if (c.isEmpty() || targetLower.isEmpty()) return false
    if (c == targetLower || c.contains(targetLower) || targetLower.contains(c)) return true
    val cLast = c.substringAfterLast(" ")
    val tLast = targetLower.substringAfterLast(" ")
    return cLast.length >= 3 && cLast == tLast
}

/**
 * Simplified On-Strike Batter icon: small cricket bat + ball right next to the bat in vibrant Green.
 */
@Composable
fun OnStrikeBatterIcon(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
    tint: Color = Color(0xFF10B981)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Angled cricket bat (handle + blade)
        rotate(degrees = 26f, pivot = Offset(w * 0.40f, h * 0.56f)) {
            drawLine(
                color = tint,
                start = Offset(w * 0.40f, h * 0.10f),
                end = Offset(w * 0.40f, h * 0.36f),
                strokeWidth = (w * 0.11f).coerceAtLeast(1.4f),
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.28f, h * 0.34f),
                size = Size(w * 0.24f, h * 0.54f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )
        }
        // Vibrant green cricket ball right next to the bat
        val ballCenter = Offset(w * 0.75f, h * 0.68f)
        val ballRadius = w * 0.19f
        drawCircle(
            color = Color(0xFF22C55E),
            radius = ballRadius,
            center = ballCenter
        )
        drawLine(
            color = Color(0xFF052E16),
            start = Offset(ballCenter.x - ballRadius * 0.72f, ballCenter.y - ballRadius * 0.22f),
            end = Offset(ballCenter.x + ballRadius * 0.72f, ballCenter.y + ballRadius * 0.22f),
            strokeWidth = (w * 0.06f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Simplified Non-Striker Batter icon: small cricket bat ONLY (no ball) in dim Green (~48% alpha).
 */
@Composable
fun NonStrikerBatterIcon(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
    tint: Color = Color(0xFF10B981).copy(alpha = 0.48f)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        rotate(degrees = 26f, pivot = Offset(w * 0.50f, h * 0.56f)) {
            drawLine(
                color = tint,
                start = Offset(w * 0.50f, h * 0.10f),
                end = Offset(w * 0.50f, h * 0.36f),
                strokeWidth = (w * 0.11f).coerceAtLeast(1.4f),
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.38f, h * 0.34f),
                size = Size(w * 0.24f, h * 0.54f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )
        }
    }
}

/**
 * Renders the appropriate bowler skill icon (Spinner / Pacer / All-Rounder).
 */
@Composable
fun BowlerSkillIcon(
    skill: BowlerSkill,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp
) {
    when (skill) {
        BowlerSkill.SPINNER -> SpinnerSkillIcon(modifier = modifier, size = size)
        BowlerSkill.PACER -> PacerSkillIcon(modifier = modifier, size = size)
        BowlerSkill.ALL_ROUNDER -> AllRounderSkillIcon(modifier = modifier, size = size)
    }
}

/**
 * Spinner skill icon: cricket ball with a curved spin arrow wrapping around it.
 */
@Composable
private fun SpinnerSkillIcon(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.27f

        // Curved spin orbit arrow wrapping around the ball
        val arcColor = Color(0xFF38BDF8)
        drawArc(
            color = arcColor,
            startAngle = -145f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(w * 0.10f, h * 0.10f),
            size = Size(w * 0.80f, h * 0.80f),
            style = Stroke(width = (w * 0.095f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        )
        // Small arrowhead at end of arc (~105 deg)
        val endRad = (105.0 * PI / 180.0)
        val ax = cx + (cos(endRad) * w * 0.40f).toFloat()
        val ay = cy + (sin(endRad) * h * 0.40f).toFloat()
        val arrowHead = Path().apply {
            moveTo(ax, ay)
            lineTo(ax + w * 0.14f, ay - h * 0.14f)
            moveTo(ax, ay)
            lineTo(ax + w * 0.16f, ay + h * 0.08f)
        }
        drawPath(
            path = arrowHead,
            color = arcColor,
            style = Stroke(width = (w * 0.09f).coerceAtLeast(1.1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Small red cricket ball centered
        drawCircle(color = Color(0xFFEF4444), radius = r, center = Offset(cx, cy))
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(cx - r * 0.7f, cy - r * 0.35f),
            end = Offset(cx + r * 0.7f, cy + r * 0.35f),
            strokeWidth = (w * 0.055f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Pacer / fast bowler skill icon: cricket ball with straight thrust/speed lines behind it.
 */
@Composable
private fun PacerSkillIcon(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cy = h / 2f
        val r = minOf(w, h) * 0.28f
        val streakColor = Color(0xFFFBBF24)
        val sw = (w * 0.09f).coerceAtLeast(1.2f)

        // Straight speed thrust lines + mini arrowhead trailing behind
        drawLine(streakColor.copy(alpha = 0.75f), Offset(w * 0.10f, h * 0.28f), Offset(w * 0.44f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(streakColor, Offset(w * 0.04f, cy), Offset(w * 0.42f, cy), sw * 1.1f, StrokeCap.Round)
        drawLine(streakColor.copy(alpha = 0.75f), Offset(w * 0.14f, h * 0.72f), Offset(w * 0.44f, h * 0.72f), sw, StrokeCap.Round)

        // Fast red ball ahead
        val bx = w * 0.70f
        drawCircle(color = Color(0xFFEF4444), radius = r, center = Offset(bx, cy))
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(bx - r * 0.65f, cy - r * 0.45f),
            end = Offset(bx + r * 0.65f, cy + r * 0.45f),
            strokeWidth = (w * 0.055f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * All-Rounder skill icon: small cricket bat and ball together.
 */
@Composable
private fun AllRounderSkillIcon(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val batColor = Color(0xFFF59E0B)

        rotate(degrees = -28f, pivot = Offset(w * 0.44f, h * 0.54f)) {
            drawLine(
                color = batColor,
                start = Offset(w * 0.44f, h * 0.08f),
                end = Offset(w * 0.44f, h * 0.34f),
                strokeWidth = (w * 0.11f).coerceAtLeast(1.3f),
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = batColor,
                topLeft = Offset(w * 0.32f, h * 0.32f),
                size = Size(w * 0.24f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
        }
        val bx = w * 0.74f
        val by = h * 0.68f
        val r = minOf(w, h) * 0.21f
        drawCircle(color = Color(0xFFEF4444), radius = r, center = Offset(bx, by))
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(bx - r * 0.65f, by - r * 0.2f),
            end = Offset(bx + r * 0.65f, by + r * 0.2f),
            strokeWidth = (w * 0.055f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Crisp miniature red cricket ball icon with white seam stitching for the currently bowling bowler.
 */
@Composable
fun CurrentBowlerBallIcon(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = minOf(w, h) / 2f
        val cx = w / 2f
        val cy = h / 2f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFEF4444), Color(0xFFB91C1C), Color(0xFF7F1D1D)),
                center = Offset(cx - r * 0.30f, cy - r * 0.30f),
                radius = r * 1.4f
            ),
            radius = r,
            center = Offset(cx, cy)
        )
        rotate(degrees = -28f, pivot = Offset(cx, cy)) {
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = Offset(cx - r * 0.88f, cy),
                end = Offset(cx + r * 0.88f, cy),
                strokeWidth = (r * 0.22f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
            val dashStep = r * 0.38f
            var x = cx - r * 0.62f
            while (x <= cx + r * 0.62f) {
                drawLine(
                    color = Color(0xFFFCA5A5),
                    start = Offset(x, cy - r * 0.24f),
                    end = Offset(x, cy + r * 0.24f),
                    strokeWidth = (r * 0.11f).coerceAtLeast(0.8f),
                    cap = StrokeCap.Round
                )
                x += dashStep
            }
        }
    }
}

private val KNOWN_WICKETKEEPERS = setOf(
    "rishabh pant", "kl rahul", "sanju samson", "ishan kishan", "dhruv jurel",
    "ms dhoni", "dinesh karthik", "jos buttler", "jonny bairstow", "phil salt",
    "jamie smith", "alex carey", "josh inglis", "quinton de kock", "heinrich klaasen",
    "ryan rickelton", "mohammad rizwan", "sarfaraz ahmed", "kusal mendis", "liton das",
    "mushfiqur rahim", "nicholas pooran", "shai hope", "tom latham", "devon conway",
    "tom blundell", "glenn phillips", "rahmanullah gurbaz", "alyssa healy", "beth mooney",
    "richa ghosh", "yastika bhatia", "amy jones"
)

/**
 * Resolves a squad player's skill badge (`BATTER`, `BOWLER`, `ALL_ROUNDER`, `WICKETKEEPER`)
 * for the "Yet to Bat" scorecard section.
 */
fun resolveSquadPlayerSkill(
    playerName: String,
    apiRole: String? = null,
    didBowl: Boolean = false
): com.cricketlivescore.data.model.SquadPlayerSkill {
    val cleanRole = apiRole?.trim()?.lowercase(Locale.US).orEmpty()
    if (cleanRole.isNotEmpty()) {
        if (cleanRole.contains("wk") || cleanRole.contains("wicketkeeper") || cleanRole.contains("keeper")) {
            return com.cricketlivescore.data.model.SquadPlayerSkill.WICKETKEEPER
        }
        if (cleanRole.contains("allrounder") || cleanRole.contains("all-rounder") || cleanRole.contains("all rounder")) {
            return com.cricketlivescore.data.model.SquadPlayerSkill.ALL_ROUNDER
        }
        if (cleanRole.contains("bowler") || cleanRole.contains("fast") || cleanRole.contains("spin")) {
            return com.cricketlivescore.data.model.SquadPlayerSkill.BOWLER
        }
        if (cleanRole.contains("batter") || cleanRole.contains("batsman")) {
            return com.cricketlivescore.data.model.SquadPlayerSkill.BATTER
        }
    }

    val cleanName = playerName.trim().lowercase(Locale.US)
    if (KNOWN_WICKETKEEPERS.any { namesLikelyMatch(cleanName, it) }) {
        return com.cricketlivescore.data.model.SquadPlayerSkill.WICKETKEEPER
    }
    if (KNOWN_ALL_ROUNDERS.any { namesLikelyMatch(cleanName, it) }) {
        return com.cricketlivescore.data.model.SquadPlayerSkill.ALL_ROUNDER
    }
    if (KNOWN_SPINNERS.any { namesLikelyMatch(cleanName, it) } ||
        KNOWN_PACERS.any { namesLikelyMatch(cleanName, it) }
    ) {
        return com.cricketlivescore.data.model.SquadPlayerSkill.BOWLER
    }
    if (didBowl) return com.cricketlivescore.data.model.SquadPlayerSkill.BOWLER
    return com.cricketlivescore.data.model.SquadPlayerSkill.BATTER
}

/**
 * Builds the "Yet to Bat" list directly below Extras in a scorecard inning by combining:
 * 1. Explicit `didNotBat` / `yetToBat` rows returned by the API
 * 2. Players marked "did not bat" / "yet to bat" inside `inning.batting`
 * 3. Teammates inferred from bowling in the opposing inning (if the same team already bowled)
 * De-duplicates against players who already batted and enriches AVG/SR from cached profiles.
 */
fun computeYetToBatPlayers(
    inning: com.cricketlivescore.data.model.InningCard,
    allInnings: List<com.cricketlivescore.data.model.InningCard>,
    knownProfiles: Map<String, com.cricketlivescore.data.model.PlayerProfile> = emptyMap(),
    formatLabel: String = "",
    matchSquad: com.cricketlivescore.data.model.MatchSquad? = null
): List<com.cricketlivescore.data.model.YetToBatPlayer> {
    val alreadyBattedNames = inning.batting
        .filter { row ->
            val d = row.dismissalText.lowercase(Locale.US)
            !d.contains("did not bat") && !d.contains("yet to bat")
        }
        .map { parsePlayerNameMarkers(it.name).cleanName.lowercase(Locale.US) }
        .toSet()

    val maxRemaining = (11 - alreadyBattedNames.size).coerceAtLeast(0)
    if (maxRemaining == 0) return emptyList()

    val isBenchOrSub: (String, String) -> Boolean = { rawName, rawRole ->
        val txt = "$rawName $rawRole".lowercase(Locale.US)
        Regex("""\b(bench|sub|substitute|reserve|unused|concussion|injury cover|12th man)\b""").containsMatchIn(txt)
    }

    val candidates = LinkedHashMap<String, Triple<String, String, Boolean>>() // lowerName -> (id, displayName, didBowl)
    val squadRoles = mutableMapOf<String, String>()

    // 1. API yetToBat / didNotBat (confirmed Playing XI)
    inning.yetToBat.forEach { p ->
        val k = parsePlayerNameMarkers(p.name).cleanName.lowercase(Locale.US)
        if (k.isNotEmpty() && k !in alreadyBattedNames && !isBenchOrSub(p.name, "")) {
            candidates.putIfAbsent(k, Triple(p.playerId, p.name.trim(), false))
        }
    }

    // 2. Rows in batting table explicitly marked "did not bat" / "yet to bat"
    inning.batting.forEach { row ->
        val d = row.dismissalText.lowercase(Locale.US)
        if (d.contains("did not bat") || d.contains("yet to bat")) {
            val k = parsePlayerNameMarkers(row.name).cleanName.lowercase(Locale.US)
            if (k.isNotEmpty() && !isBenchOrSub(row.name, "")) {
                candidates.putIfAbsent(k, Triple(row.playerId, row.name.trim(), false))
            }
        }
    }

    // 3. Teammates who bowled in an opposing inning (100% confirmed in Playing XI!)
    val thisInningKey = inning.inning.trim().lowercase(Locale.US)
    allInnings.forEach { other ->
        if (other.inning.trim().lowercase(Locale.US) != thisInningKey && other.bowling.isNotEmpty()) {
            val otherBatNames = other.batting.map { parsePlayerNameMarkers(it.name).cleanName.lowercase(Locale.US) }.toSet()
            val overlapWithCurrentBat = alreadyBattedNames.count { it in otherBatNames }
            if (overlapWithCurrentBat <= 1) {
                other.bowling.forEach { bw ->
                    val k = parsePlayerNameMarkers(bw.name).cleanName.lowercase(Locale.US)
                    if (k.isNotEmpty() && k !in alreadyBattedNames) {
                        candidates[k] = Triple(bw.playerId, bw.name.trim(), true)
                    }
                }
            }
        }
    }

    // 4. Playing XI lookup from match_squad: record roles always, but ONLY add unconfirmed names
    // if the API returned an actual Playing XI (<= 11 non-bench players) so bench players NEVER leak in!
    if (matchSquad != null && matchSquad.teams.isNotEmpty()) {
        val inningLower = inning.inning.trim().lowercase(Locale.US)
        val matchedTeam = matchSquad.teams.firstOrNull { team ->
            val tn = team.teamName.trim().lowercase(Locale.US)
            val sn = team.shortName.trim().lowercase(Locale.US)
            (tn.isNotEmpty() && inningLower.contains(tn)) ||
                (sn.length >= 2 && Regex("""\b${Regex.escape(sn)}\b""").containsMatchIn(inningLower))
        } ?: matchSquad.teams.maxByOrNull { team ->
            team.players.count { p ->
                parsePlayerNameMarkers(p.name).cleanName.lowercase(Locale.US) in alreadyBattedNames
            }
        }
        val activeSquad = matchedTeam?.players.orEmpty().filterNot { isBenchOrSub(it.name, it.role) }
        activeSquad.forEach { sp ->
            val cleanLower = parsePlayerNameMarkers(sp.name).cleanName.lowercase(Locale.US)
            if (sp.role.isNotBlank()) squadRoles[cleanLower] = sp.role
        }
        if (activeSquad.size in 1..11) {
            activeSquad.forEach { sp ->
                val cleanLower = parsePlayerNameMarkers(sp.name).cleanName.lowercase(Locale.US)
                if (cleanLower.isNotEmpty() && cleanLower !in alreadyBattedNames) {
                    candidates.putIfAbsent(cleanLower, Triple(sp.id, sp.name.trim(), false))
                }
            }
        }
    }

    val fmtNorm = formatLabel.lowercase(Locale.US)
    return candidates.entries.take(maxRemaining).map { (cleanLower, triple) ->
        val (id, name, didBowl) = triple
        val profile = knownProfiles[id]
            ?: knownProfiles.values.firstOrNull { namesLikelyMatch(it.name, cleanLower) }
        val statRow = profile?.formatStats?.firstOrNull { fs ->
            val fl = fs.formatLabel.lowercase(Locale.US)
            fmtNorm.isNotEmpty() && (fmtNorm.contains(fl) || fl.contains(fmtNorm.replace("i", "")))
        } ?: profile?.formatStats?.firstOrNull()

        val apiSkill = inning.yetToBat.firstOrNull { it.name.equals(name, ignoreCase = true) }?.skill
        val resolvedSkill = if (apiSkill != null && apiSkill != com.cricketlivescore.data.model.SquadPlayerSkill.BATTER) {
            apiSkill
        } else {
            resolveSquadPlayerSkill(name, apiRole = profile?.role ?: squadRoles[cleanLower], didBowl = didBowl)
        }

        com.cricketlivescore.data.model.YetToBatPlayer(
            playerId = id,
            name = name,
            skill = resolvedSkill,
            average = statRow?.average?.takeIf { it.isNotBlank() && it != "-" } ?: "—",
            strikeRate = statRow?.strikeRate?.takeIf { it.isNotBlank() && it != "-" } ?: "—"
        )
    }
}

/**
 * Small crisp skill icon for the "Yet to Bat" scorecard section:
 * - Batter: Bat
 * - Bowler: Ball
 * - All-Rounder: Bat + Ball
 * - Wicketkeeper: Gloves
 */
@Composable
fun SquadSkillIcon(
    skill: com.cricketlivescore.data.model.SquadPlayerSkill,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp
) {
    when (skill) {
        com.cricketlivescore.data.model.SquadPlayerSkill.BATTER -> NonStrikerBatterIcon(
            modifier = modifier,
            size = size,
            tint = Color(0xFF38BDF8)
        )
        com.cricketlivescore.data.model.SquadPlayerSkill.BOWLER -> CurrentBowlerBallIcon(
            modifier = modifier,
            size = size
        )
        com.cricketlivescore.data.model.SquadPlayerSkill.ALL_ROUNDER -> AllRounderSkillIcon(
            modifier = modifier,
            size = size
        )
        com.cricketlivescore.data.model.SquadPlayerSkill.WICKETKEEPER -> KeeperGlovesSkillIcon(
            modifier = modifier,
            size = size
        )
    }
}

/**
 * Crisp wicketkeeper gloves icon for the "Yet to Bat" section.
 */
@Composable
private fun KeeperGlovesSkillIcon(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val gloveColor = Color(0xFF2EE59D)
        val cuffColor = Color(0xFF065F46)

        // Left keeper mitt
        drawRoundRect(
            color = gloveColor,
            topLeft = Offset(w * 0.08f, h * 0.16f),
            size = Size(w * 0.36f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
        )
        drawRoundRect(
            color = cuffColor,
            topLeft = Offset(w * 0.12f, h * 0.68f),
            size = Size(w * 0.28f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )

        // Right keeper mitt
        drawRoundRect(
            color = gloveColor,
            topLeft = Offset(w * 0.56f, h * 0.16f),
            size = Size(w * 0.36f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
        )
        drawRoundRect(
            color = cuffColor,
            topLeft = Offset(w * 0.60f, h * 0.68f),
            size = Size(w * 0.28f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )

        // Subtle webbing dots between palms
        drawLine(
            color = Color(0xFFECFEFF),
            start = Offset(w * 0.44f, h * 0.40f),
            end = Offset(w * 0.56f, h * 0.40f),
            strokeWidth = (w * 0.08f).coerceAtLeast(1.0f),
            cap = StrokeCap.Round
        )
    }
}

