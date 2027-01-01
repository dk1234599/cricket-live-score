// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.cricketlivescore.ui.theme.LiveEmerald
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

enum class ActiveBatterRole {
    ON_STRIKE,
    NON_STRIKER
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
 * Crisp silhouette icon of an on-strike batter crouched in batting stance holding the bat ready.
 */
@Composable
fun OnStrikeBatterIcon(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
    tint: Color = LiveEmerald
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (w * 0.105f).coerceAtLeast(1.6f)

        // Helmeted head leaning slightly forward
        drawCircle(
            color = tint,
            radius = w * 0.13f,
            center = Offset(w * 0.44f, h * 0.19f)
        )
        // Helmet visor peak
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.19f),
            end = Offset(w * 0.62f, h * 0.21f),
            strokeWidth = stroke * 0.8f,
            cap = StrokeCap.Round
        )
        // Angled torso in ready stance
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.32f),
            end = Offset(w * 0.36f, h * 0.60f),
            strokeWidth = stroke * 1.15f,
            cap = StrokeCap.Round
        )
        // Front & back legs planted at crease
        val legs = Path().apply {
            moveTo(w * 0.36f, h * 0.60f)
            lineTo(w * 0.24f, h * 0.89f)
            moveTo(w * 0.36f, h * 0.60f)
            lineTo(w * 0.52f, h * 0.89f)
        }
        drawPath(
            path = legs,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Arms gripping bat handle forward
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.38f),
            end = Offset(w * 0.62f, h * 0.50f),
            strokeWidth = stroke * 0.9f,
            cap = StrokeCap.Round
        )
        // Cricket bat held ready diagonally down toward crease
        rotate(degrees = 18f, pivot = Offset(w * 0.62f, h * 0.50f)) {
            drawLine(
                color = tint.copy(alpha = 0.95f),
                start = Offset(w * 0.62f, h * 0.42f),
                end = Offset(w * 0.62f, h * 0.54f),
                strokeWidth = stroke * 0.7f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.62f, h * 0.54f),
                end = Offset(w * 0.62f, h * 0.92f),
                strokeWidth = stroke * 1.75f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Crisp silhouette icon of a non-striker standing casually with the bat diagonally behind their
 * back and one hand resting on the waist.
 */
@Composable
fun NonStrikerBatterIcon(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
    tint: Color = Color(0xFF86EFAC)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (w * 0.10f).coerceAtLeast(1.5f)

        // Bat resting diagonally behind the batter's back
        drawLine(
            color = tint.copy(alpha = 0.85f),
            start = Offset(w * 0.22f, h * 0.16f),
            end = Offset(w * 0.78f, h * 0.88f),
            strokeWidth = stroke * 1.45f,
            cap = StrokeCap.Round
        )
        // Head upright
        drawCircle(
            color = tint,
            radius = w * 0.125f,
            center = Offset(w * 0.46f, h * 0.18f)
        )
        // Upright relaxed torso
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.31f),
            end = Offset(w * 0.46f, h * 0.59f),
            strokeWidth = stroke * 1.15f,
            cap = StrokeCap.Round
        )
        // Hand resting casually on waist (left arm akimbo)
        val waistArm = Path().apply {
            moveTo(w * 0.46f, h * 0.36f)
            lineTo(w * 0.25f, h * 0.48f)
            lineTo(w * 0.41f, h * 0.56f)
        }
        drawPath(
            path = waistArm,
            color = tint,
            style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Relaxed other arm angled behind holding the bat
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.36f),
            end = Offset(w * 0.62f, h * 0.49f),
            strokeWidth = stroke * 0.85f,
            cap = StrokeCap.Round
        )
        // Casual standing legs
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.59f),
            end = Offset(w * 0.36f, h * 0.90f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.59f),
            end = Offset(w * 0.56f, h * 0.90f),
            strokeWidth = stroke,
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
        // Diagonal white seam stitching
        rotate(degrees = -28f, pivot = Offset(cx, cy)) {
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = Offset(cx - r * 0.88f, cy),
                end = Offset(cx + r * 0.88f, cy),
                strokeWidth = (r * 0.22f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
            // Subtle seam stitch dashes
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
