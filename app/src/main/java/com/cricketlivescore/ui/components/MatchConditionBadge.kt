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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.MatchCondition

@Composable
fun MatchConditionBadge(
    condition: MatchCondition,
    modifier: Modifier = Modifier
) {
    when (condition) {
        MatchCondition.FOLLOW_ON -> FollowOnBadge(modifier = modifier)
        MatchCondition.TEA -> AnimatedTeaBadge(modifier = modifier)
        MatchCondition.RAIN -> AnimatedRainBadge(modifier = modifier)
        MatchCondition.DRINKS -> DrinksBadge(modifier = modifier)
        MatchCondition.MEAL -> MealBadge(modifier = modifier)
        MatchCondition.CLOUDY -> CloudyBadge(modifier = modifier)
        MatchCondition.STUMPS -> StumpsBadge(modifier = modifier)
        MatchCondition.BAD_LIGHT -> BadLightBadge(modifier = modifier)
    }
}

@Composable
private fun FollowOnBadge(modifier: Modifier = Modifier) {
    val amber = Color(0xFFF59E0B)
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xFF332308))
            .border(1.dp, amber.copy(alpha = 0.8f), CircleShape)
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "↻ F/O",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.1.sp
            ),
            color = amber,
            maxLines = 1
        )
    }
}

@Composable
private fun AnimatedTeaBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "tea_steam")
    val steamPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "steam_phase"
    )
    val accent = Color(0xFFFBBF24)
    ConditionPill(color = accent, bg = Color(0xFF2D220E), label = "TEA", modifier = modifier) {
        Canvas(modifier = Modifier.size(13.dp)) {
            val w = size.width
            val h = size.height
            // Cup body
            drawRoundRect(
                color = accent,
                topLeft = Offset(w * 0.16f, h * 0.44f),
                size = Size(w * 0.56f, h * 0.42f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
            )
            // Handle
            drawArc(
                color = accent,
                startAngle = -80f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(w * 0.62f, h * 0.50f),
                size = Size(w * 0.24f, h * 0.26f),
                style = Stroke(width = 1.4f)
            )
            // Rising steam waves
            val lift = steamPhase * h * 0.22f
            val alpha = (1f - steamPhase).coerceIn(0.15f, 1f)
            listOf(0.32f, 0.52f).forEach { xr ->
                val p = Path().apply {
                    moveTo(w * xr, h * 0.36f - lift)
                    quadraticTo(w * (xr - 0.08f), h * 0.22f - lift, w * xr, h * 0.10f - lift)
                }
                drawPath(p, color = accent.copy(alpha = alpha), style = Stroke(width = 1.2f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun AnimatedRainBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "rain_drop")
    val dropPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart),
        label = "drop_phase"
    )
    val accent = Color(0xFF60A5FA)
    ConditionPill(color = accent, bg = Color(0xFF10243C), label = "RAIN", modifier = modifier) {
        Box(modifier = Modifier.size(13.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(13.dp)) {
                val w = size.width
                val h = size.height
                // Minimal cloud
                drawCircle(color = accent, radius = w * 0.22f, center = Offset(w * 0.34f, h * 0.36f))
                drawCircle(color = accent, radius = w * 0.26f, center = Offset(w * 0.55f, h * 0.30f))
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.16f, h * 0.36f),
                    size = Size(w * 0.68f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                // Animated falling drops
                val alpha = (1f - dropPhase * 0.85f).coerceIn(0.15f, 1f)
                listOf(0.28f, 0.52f, 0.74f).forEachIndexed { idx, xr ->
                    val offsetY = ((dropPhase + idx * 0.33f) % 1f) * h * 0.30f
                    drawLine(
                        color = Color(0xFF93C5FD).copy(alpha = alpha),
                        start = Offset(w * xr, h * 0.64f + offsetY),
                        end = Offset(w * (xr - 0.06f), h * 0.78f + offsetY),
                        strokeWidth = 1.3f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun DrinksBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "drinks_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "drinks_alpha"
    )
    val accent = Color(0xFF38BDF8)
    ConditionPill(color = accent, bg = Color(0xFF0C2A40), label = "DRINKS", modifier = modifier) {
        Icon(
            imageVector = Icons.Rounded.LocalBar,
            contentDescription = "Drinks break",
            tint = accent.copy(alpha = pulse),
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun MealBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "meal_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "meal_alpha"
    )
    val accent = Color(0xFFFB923C)
    ConditionPill(color = accent, bg = Color(0xFF2F1D10), label = "BREAK", modifier = modifier) {
        Icon(
            imageVector = Icons.Rounded.Restaurant,
            contentDescription = "Lunch or dinner break",
            tint = accent.copy(alpha = pulse),
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun CloudyBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "cloud_drift")
    val dx by transition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "cloud_dx"
    )
    val accent = Color(0xFFCBD5E1)
    ConditionPill(color = accent, bg = Color(0xFF262D38), label = "CLOUDY", modifier = modifier) {
        Icon(
            imageVector = Icons.Rounded.Cloud,
            contentDescription = "Cloudy or overcast",
            tint = accent,
            modifier = Modifier
                .size(12.dp)
                .graphicsLayer { translationX = dx }
        )
    }
}

@Composable
private fun StumpsBadge(modifier: Modifier = Modifier) {
    val accent = Color(0xFFE2E8F0)
    ConditionPill(color = accent, bg = Color(0xFF252B36), label = "STUMPS", modifier = modifier) {
        Canvas(modifier = Modifier.size(12.dp)) {
            val w = size.width
            val h = size.height
            listOf(0.24f, 0.50f, 0.76f).forEach { xr ->
                drawLine(
                    color = accent,
                    start = Offset(w * xr, h * 0.22f),
                    end = Offset(w * xr, h * 0.88f),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }
            drawLine(
                color = Color(0xFF2EE59D),
                start = Offset(w * 0.18f, h * 0.16f),
                end = Offset(w * 0.82f, h * 0.16f),
                strokeWidth = 1.5f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun BadLightBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bad_light_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "bad_light_alpha"
    )
    val accent = Color(0xFFFCD34D)
    ConditionPill(color = accent, bg = Color(0xFF2A2411), label = "LIGHT", modifier = modifier) {
        Icon(
            imageVector = Icons.Rounded.WbTwilight,
            contentDescription = "Bad light",
            tint = accent,
            modifier = Modifier.size(12.dp).alpha(alpha)
        )
    }
}

@Composable
private fun ConditionPill(
    color: Color,
    bg: Color,
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(0.8.dp, color.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp
            ),
            color = color,
            maxLines = 1
        )
    }
}
