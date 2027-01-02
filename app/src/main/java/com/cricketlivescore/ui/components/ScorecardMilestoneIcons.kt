// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.BowlingRow
import java.util.Locale

enum class BattingMilestoneBadge(val label: String, val letters: String? = null) {
    CENTURY_1("100–199 Century", "C"),
    CENTURY_2("200–299 Double Century", "CC"),
    CENTURY_3("300–399 Triple Century", "CCC"),
    CENTURY_4("400+ Quadruple Century", "CCCC"),
    DUCK("Duck (0 runs)"),
    GOLDEN_DUCK("Golden Duck (0 off 1)")
}

enum class LeadershipRole(val badge: String) {
    CAPTAIN("c"),
    VICE_CAPTAIN("vc")
}

enum class BowlerPerformance {
    BEST,
    EXPENSIVE,
    NEUTRAL
}

data class ParsedPlayerLabel(
    val cleanName: String,
    val leadership: LeadershipRole? = null,
    val isWicketkeeper: Boolean = false
)

/**
 * Computes golden century letter badges (C / CC / CCC / CCCC) or animated Duck / Golden Duck icons.
 */
fun resolveBattingMilestone(
    runs: Int,
    balls: Int,
    isNotOut: Boolean,
    dismissalText: String
): BattingMilestoneBadge? {
    return when {
        runs >= 400 -> BattingMilestoneBadge.CENTURY_4
        runs >= 300 -> BattingMilestoneBadge.CENTURY_3
        runs >= 200 -> BattingMilestoneBadge.CENTURY_2
        runs >= 100 -> BattingMilestoneBadge.CENTURY_1
        runs == 0 && !isNotOut -> {
            val d = dismissalText.trim().lowercase(Locale.US)
            val nonOut = d.isEmpty() || d.contains("did not bat") || d.contains("yet to bat") ||
                d.contains("absent") || isRetiredHurt(dismissalText) || d.contains("retired not out")
            if (nonOut) null
            else if (balls == 1) BattingMilestoneBadge.GOLDEN_DUCK
            else BattingMilestoneBadge.DUCK
        }
        else -> null
    }
}

/**
 * Detects whether a batter's dismissal/status text indicates they are retired hurt.
 */
fun isRetiredHurt(dismissalText: String): Boolean {
    val d = dismissalText.trim().lowercase(Locale.US)
    if (d.isEmpty()) return false
    return d.contains("retired hurt") ||
        d.contains("ret hurt") ||
        d.contains("ret. hurt") ||
        d.contains("retired - hurt") ||
        d.contains("retired-hurt")
}

/**
 * Identifies the leading/most effective bowler index (highest wickets >= 1, tie-broken by lowest
 * economy, then fewest runs conceded).
 */
fun resolvePurpleCapBowlerIndex(bowling: List<BowlingRow>): Int? {
    val withWickets = bowling.mapIndexedNotNull { idx, row ->
        if (row.wickets > 0) idx to row else null
    }
    if (withWickets.isEmpty()) return null
    return withWickets.minWithOrNull(
        compareByDescending<Pair<Int, BowlingRow>> { it.second.wickets }
            .thenBy { it.second.economy }
            .thenBy { it.second.runs }
    )?.first
}

/**
 * Classifies each bowler in an inning as [BowlerPerformance.BEST] (crisp green),
 * [BowlerPerformance.EXPENSIVE] (darkish red for high economy & low/no wickets vs inning avg),
 * or [BowlerPerformance.NEUTRAL].
 */
fun classifyBowlerPerformance(bowling: List<BowlingRow>): Map<Int, BowlerPerformance> {
    if (bowling.isEmpty()) return emptyMap()
    val bestIdx = resolvePurpleCapBowlerIndex(bowling)
    val eligible = bowling.filter { it.overs >= 1.0 }
    val avgEcon = if (eligible.isNotEmpty()) eligible.map { it.economy }.average() else 0.0

    return bowling.indices.associateWith { idx ->
        val row = bowling[idx]
        when {
            idx == bestIdx -> BowlerPerformance.BEST
            row.overs >= 1.0 && (
                (row.economy >= avgEcon + 1.5 && row.wickets <= 1) ||
                    (row.economy >= avgEcon + 0.8 && row.wickets == 0 && avgEcon >= 4.0) ||
                    (row.economy >= 10.0 && row.wickets == 0)
                ) -> BowlerPerformance.EXPENSIVE
            else -> BowlerPerformance.NEUTRAL
        }
    }
}

/**
 * Detects Captain `(c)`, Vice-Captain `(vc)`, and Wicketkeeper `(wk)` / `†` markers from API player
 * names or squad role strings and returns a cleaned display name plus parsed badges.
 */
fun parsePlayerNameMarkers(
    rawName: String,
    apiRole: String? = null
): ParsedPlayerLabel {
    var name = rawName.trim()
    val combinedLower = "$name ${apiRole.orEmpty()}".lowercase(Locale.US)

    val isViceCaptain = Regex("""\(\s*vc\s*\)|\bvice[- ]?captain\b""").containsMatchIn(combinedLower)
    val isCaptain = !isViceCaptain && (
        Regex("""\(\s*c\s*(?:&|/|and)?\s*(?:wk)?\s*\)|\bcaptain\b""").containsMatchIn(combinedLower)
    )
    val isWk = Regex("""\(\s*(?:c\s*(?:&|/|and)?\s*)?wk\s*\)|\bwicket[- ]?keeper\b|†""").containsMatchIn(combinedLower)

    val leadership = when {
        isCaptain -> LeadershipRole.CAPTAIN
        isViceCaptain -> LeadershipRole.VICE_CAPTAIN
        else -> null
    }

    name = name
        .replace(Regex("""\(\s*(?:vc|c|wk|c\s*(?:&|/|and)\s*wk|wk\s*(?:&|/|and)\s*c)\s*\)""", RegexOption.IGNORE_CASE), "")
        .replace("†", "")
        .replace(Regex("""\s+"""), " ")
        .trim()

    return ParsedPlayerLabel(
        cleanName = name.ifBlank { rawName.trim() },
        leadership = leadership,
        isWicketkeeper = isWk
    )
}

/**
 * Compact superscript/hanging lowercase `c` (Captain) or `vc` (Vice-Captain) badge aligned cleanly
 * near the top-right edge of a player's name.
 */
@Composable
fun LeadershipBadge(
    role: LeadershipRole,
    modifier: Modifier = Modifier
) {
    val (fg, bg, border) = when (role) {
        LeadershipRole.CAPTAIN -> Triple(
            Color(0xFFFDE047),
            Color(0xFF332508),
            Color(0xFFD97706)
        )
        LeadershipRole.VICE_CAPTAIN -> Triple(
            Color(0xFF38BDF8),
            Color(0xFF0C2A42),
            Color(0xFF0284C7)
        )
    }
    Box(
        modifier = modifier
            .offset(y = (-4).dp)
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(3.dp))
            .padding(horizontal = 3.dp, vertical = 0.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = role.badge,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            lineHeight = 9.sp
        )
    }
}

/**
 * Crisp medical kit / red-and-white plus (`+`) icon for retired hurt batters.
 */
@Composable
fun RetiredHurtIcon(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Rounded red medical kit tile
        drawRoundRect(
            color = Color(0xFFDC2626),
            topLeft = Offset(w * 0.06f, h * 0.14f),
            size = Size(w * 0.88f, h * 0.78f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
        )
        // Small handle arch on top
        drawRoundRect(
            color = Color(0xFF991B1B),
            topLeft = Offset(w * 0.32f, h * 0.04f),
            size = Size(w * 0.36f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Crisp white medical plus (+) cross
        val barThickness = (w * 0.18f).coerceAtLeast(1.8f)
        drawLine(
            color = Color.White,
            start = Offset(w * 0.50f, h * 0.30f),
            end = Offset(w * 0.50f, h * 0.76f),
            strokeWidth = barThickness,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(w * 0.27f, h * 0.53f),
            end = Offset(w * 0.73f, h * 0.53f),
            strokeWidth = barThickness,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Renders bold Golden century letter badges (`C`, `CC`, `CCC`, `CCCC`) or animated waddling
 * Duck / shimmering Golden Duck icons next to batters' names.
 */
@Composable
fun BattingMilestoneIcon(
    badge: BattingMilestoneBadge,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp
) {
    val letters = badge.letters
    if (letters != null) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF332605))
                .border(0.8.dp, Color(0xFFEAB308), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = letters,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFACC15),
                letterSpacing = 0.2.sp,
                lineHeight = 10.sp
            )
        }
        return
    }

    when (badge) {
        BattingMilestoneBadge.DUCK -> AnimatedDuckIcon(
            modifier = modifier,
            size = size,
            isGolden = false
        )
        BattingMilestoneBadge.GOLDEN_DUCK -> AnimatedDuckIcon(
            modifier = modifier,
            size = size,
            isGolden = true
        )
        else -> Unit
    }
}

/**
 * IPL-style Purple Cap icon (`#A855F7` / `#9333EA`) for the leading wicket-taker.
 */
@Composable
fun PurpleCapIcon(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val crown = Path().apply {
            moveTo(w * 0.14f, h * 0.66f)
            quadraticTo(w * 0.14f, h * 0.24f, w * 0.50f, h * 0.24f)
            quadraticTo(w * 0.80f, h * 0.24f, w * 0.82f, h * 0.66f)
            close()
        }
        drawPath(
            path = crown,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFD8B4FE), Color(0xFFA855F7), Color(0xFF7E22CE)),
                startY = h * 0.22f,
                endY = h * 0.70f
            )
        )
        drawRoundRect(
            color = Color(0xFF9333EA),
            topLeft = Offset(w * 0.12f, h * 0.62f),
            size = Size(w * 0.84f, h * 0.18f),
            cornerRadius = CornerRadius(h * 0.09f, h * 0.09f)
        )
        drawCircle(
            color = Color(0xFFFAF5FF),
            radius = w * 0.08f,
            center = Offset(w * 0.48f, h * 0.24f)
        )
    }
}

@Composable
private fun AnimatedDuckIcon(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    isGolden: Boolean
) {
    val transition = rememberInfiniteTransition(label = if (isGolden) "golden_duck" else "duck")
    val waddle by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isGolden) 540 else 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "duck_waddle"
    )
    val shimmer by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "duck_shimmer"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        if (isGolden) {
            drawCircle(
                color = Color(0xFFFDE047).copy(alpha = shimmer * 0.35f),
                radius = w * 0.52f,
                center = Offset(w * 0.5f, h * 0.5f)
            )
        }

        val bodyColor = if (isGolden) Color(0xFFFBBF24) else Color(0xFFE2E8F0)
        val wingColor = if (isGolden) Color(0xFFF59E0B) else Color(0xFF94A3B8)
        val beakColor = if (isGolden) Color(0xFFFB7185) else Color(0xFFF97316)

        rotate(degrees = waddle, pivot = Offset(w * 0.5f, h * 0.68f)) {
            drawOval(
                color = bodyColor,
                topLeft = Offset(w * 0.14f, h * 0.46f),
                size = Size(w * 0.64f, h * 0.38f)
            )
            val tail = Path().apply {
                moveTo(w * 0.18f, h * 0.58f)
                lineTo(w * 0.08f, h * 0.44f)
                lineTo(w * 0.26f, h * 0.52f)
                close()
            }
            drawPath(tail, color = bodyColor)
            drawOval(
                color = wingColor,
                topLeft = Offset(w * 0.28f, h * 0.56f),
                size = Size(w * 0.32f, h * 0.18f)
            )
            drawCircle(
                color = bodyColor,
                radius = w * 0.18f,
                center = Offset(w * 0.66f, h * 0.36f)
            )
            val beak = Path().apply {
                moveTo(w * 0.80f, h * 0.34f)
                lineTo(w * 0.96f, h * 0.38f)
                lineTo(w * 0.80f, h * 0.44f)
                close()
            }
            drawPath(beak, color = beakColor)
            drawCircle(
                color = Color(0xFF0F172A),
                radius = w * 0.038f,
                center = Offset(w * 0.70f, h * 0.33f)
            )
        }
        if (isGolden) {
            drawCircle(
                color = Color(0xFFFEF08A).copy(alpha = shimmer),
                radius = w * 0.07f,
                center = Offset(w * 0.22f, h * 0.22f)
            )
        }
    }
}
