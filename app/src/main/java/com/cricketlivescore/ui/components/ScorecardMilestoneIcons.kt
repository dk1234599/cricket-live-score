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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.BowlingRow
import java.util.Locale

enum class BattingMilestoneBadge(val label: String) {
    CAP_100("100+ Silver Cap"),
    CAP_200("200+ Gold Cap"),
    CAP_300("300+ Platinum Cap"),
    CAP_400("400+ Ruby Crown Cap"),
    DUCK("Duck (0 runs)"),
    GOLDEN_DUCK("Golden Duck (0 off 1)")
}

enum class LeadershipRole(val badge: String) {
    CAPTAIN("C"),
    VICE_CAPTAIN("VC")
}

data class ParsedPlayerLabel(
    val cleanName: String,
    val leadership: LeadershipRole? = null,
    val isWicketkeeper: Boolean = false
)

/**
 * Computes which milestone cap or duck icon to display next to a batter's name.
 */
fun resolveBattingMilestone(
    runs: Int,
    balls: Int,
    isNotOut: Boolean,
    dismissalText: String
): BattingMilestoneBadge? {
    return when {
        runs >= 400 -> BattingMilestoneBadge.CAP_400
        runs >= 300 -> BattingMilestoneBadge.CAP_300
        runs >= 200 -> BattingMilestoneBadge.CAP_200
        runs >= 100 -> BattingMilestoneBadge.CAP_100
        runs == 0 && !isNotOut -> {
            val d = dismissalText.trim().lowercase(Locale.US)
            val nonOut = d.isEmpty() || d.contains("did not bat") || d.contains("yet to bat") ||
                d.contains("absent") || d.contains("retired hurt") || d.contains("retired not out")
            if (nonOut) null
            else if (balls == 1) BattingMilestoneBadge.GOLDEN_DUCK
            else BattingMilestoneBadge.DUCK
        }
        else -> null
    }
}

/**
 * Identifies the IPL-style Purple Cap bowler (highest wickets >= 1, tie-broken by lowest economy,
 * then fewest runs conceded).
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
 * Compact crisp `C` (Captain) or `VC` (Vice-Captain) pill badge.
 */
@Composable
fun LeadershipBadge(
    role: LeadershipRole,
    modifier: Modifier = Modifier
) {
    val (fg, bg, border) = when (role) {
        LeadershipRole.CAPTAIN -> Triple(
            Color(0xFFFBBF24),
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
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.7.dp, border, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = role.badge,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            lineHeight = 10.sp
        )
    }
}

/**
 * Renders milestone caps (100 Silver, 200 Gold, 300 Platinum/Diamond, 400+ Ruby-Gold Crown)
 * or animated waddling Duck / shimmering Golden Duck icons next to batters' names.
 */
@Composable
fun BattingMilestoneIcon(
    badge: BattingMilestoneBadge,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp
) {
    when (badge) {
        BattingMilestoneBadge.CAP_100 -> CricketCapIcon(
            modifier = modifier,
            size = size,
            crownColors = listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF64748B)),
            brimColor = Color(0xFFCBD5E1),
            accentGem = null
        )
        BattingMilestoneBadge.CAP_200 -> CricketCapIcon(
            modifier = modifier,
            size = size,
            crownColors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309)),
            brimColor = Color(0xFFFBBF24),
            accentGem = Color(0xFFFFFFFF)
        )
        BattingMilestoneBadge.CAP_300 -> CricketCapIcon(
            modifier = modifier,
            size = size,
            crownColors = listOf(Color(0xFFECFEFF), Color(0xFF67E8F9), Color(0xFF0EA5E9)),
            brimColor = Color(0xFFE0F2FE),
            accentGem = Color(0xFFFFFFFF)
        )
        BattingMilestoneBadge.CAP_400 -> CricketCapIcon(
            modifier = modifier,
            size = size,
            crownColors = listOf(Color(0xFFFDA4AF), Color(0xFFE11D48), Color(0xFF9F1239)),
            brimColor = Color(0xFFFBBF24),
            accentGem = Color(0xFFFDE047),
            drawCrownPoints = true
        )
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
    CricketCapIcon(
        modifier = modifier,
        size = size,
        crownColors = listOf(Color(0xFFD8B4FE), Color(0xFFA855F7), Color(0xFF7E22CE)),
        brimColor = Color(0xFF9333EA),
        accentGem = Color(0xFFFAF5FF)
    )
}

@Composable
private fun CricketCapIcon(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    crownColors: List<Color>,
    brimColor: Color,
    accentGem: Color? = null,
    drawCrownPoints: Boolean = false
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Cap crown dome
        val crown = Path().apply {
            moveTo(w * 0.14f, h * 0.66f)
            quadraticTo(w * 0.14f, h * 0.24f, w * 0.50f, h * 0.24f)
            quadraticTo(w * 0.80f, h * 0.24f, w * 0.82f, h * 0.66f)
            close()
        }
        drawPath(
            path = crown,
            brush = Brush.verticalGradient(colors = crownColors, startY = h * 0.22f, endY = h * 0.70f)
        )

        // Visor / brim extending forward-right
        drawRoundRect(
            color = brimColor,
            topLeft = Offset(w * 0.12f, h * 0.62f),
            size = Size(w * 0.84f, h * 0.18f),
            cornerRadius = CornerRadius(h * 0.09f, h * 0.09f)
        )

        // Optional ruby/diamond sparkle button or 400+ gold crown peaks
        if (drawCrownPoints) {
            val crownPath = Path().apply {
                moveTo(w * 0.28f, h * 0.30f)
                lineTo(w * 0.34f, h * 0.12f)
                lineTo(w * 0.45f, h * 0.24f)
                lineTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.56f, h * 0.24f)
                lineTo(w * 0.66f, h * 0.12f)
                lineTo(w * 0.70f, h * 0.30f)
                close()
            }
            drawPath(crownPath, color = Color(0xFFFDE047))
        } else {
            drawCircle(
                color = accentGem ?: crownColors.first(),
                radius = w * 0.08f,
                center = Offset(w * 0.48f, h * 0.24f)
            )
        }

        // Subtle stitched seam ridge on crown
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(w * 0.48f, h * 0.28f),
            end = Offset(w * 0.58f, h * 0.60f),
            strokeWidth = (w * 0.05f).coerceAtLeast(0.7f),
            cap = StrokeCap.Round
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
            // Duck body
            drawOval(
                color = bodyColor,
                topLeft = Offset(w * 0.14f, h * 0.46f),
                size = Size(w * 0.64f, h * 0.38f)
            )
            // Tail tip
            val tail = Path().apply {
                moveTo(w * 0.18f, h * 0.58f)
                lineTo(w * 0.08f, h * 0.44f)
                lineTo(w * 0.26f, h * 0.52f)
                close()
            }
            drawPath(tail, color = bodyColor)
            // Wing
            drawOval(
                color = wingColor,
                topLeft = Offset(w * 0.28f, h * 0.56f),
                size = Size(w * 0.32f, h * 0.18f)
            )
            // Head
            drawCircle(
                color = bodyColor,
                radius = w * 0.18f,
                center = Offset(w * 0.66f, h * 0.36f)
            )
            // Beak
            val beak = Path().apply {
                moveTo(w * 0.80f, h * 0.34f)
                lineTo(w * 0.96f, h * 0.38f)
                lineTo(w * 0.80f, h * 0.44f)
                close()
            }
            drawPath(beak, color = beakColor)
            // Eye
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
