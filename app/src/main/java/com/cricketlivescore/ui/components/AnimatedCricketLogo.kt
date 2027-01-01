package com.cricketlivescore.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.TextPrimary
import kotlin.math.abs
import kotlin.math.sin

private val BALL_CYCLE_COLORS = listOf(
    Color(0xFFE03445), // Red (Test)
    Color(0xFFF4F7FC), // White (ODI)
    Color(0xFFFF6B9E)  // Pink (Day-Night Test)
)

private val BALL_SEAM_COLORS = listOf(
    Color(0xFFF8FAFC),
    Color(0xFF2B3442),
    Color(0xFF230E18)
)

/**
 * Compact animated top-left "Cricket Live" logo:
 * - Cycles ball color across Red (Test), White (ODI), and Pink (D/N Test)
 * - Ball bounces in from the left, rolls rapidly toward "Live", and strikes 3 minimalist wickets
 * - Stumps/bails scatter with rotation and fade, then "Cricket Live" slides/fades back cleanly
 *   and rests before looping.
 */
@Composable
fun AnimatedCricketLogo(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    var cycleIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 6400, easing = LinearEasing)
            )
            cycleIndex = (cycleIndex + 1) % BALL_CYCLE_COLORS.size
        }
    }

    val p = progress.value
    val nextColorIndex = (cycleIndex + 1) % BALL_CYCLE_COLORS.size
    val colorBlend = ((p - 0.85f) / 0.15f).coerceIn(0f, 1f)
    val ballColor = lerp(BALL_CYCLE_COLORS[cycleIndex], BALL_CYCLE_COLORS[nextColorIndex], colorBlend)
    val seamColor = lerp(BALL_SEAM_COLORS[cycleIndex], BALL_SEAM_COLORS[nextColorIndex], colorBlend)

    // Title visibility: subtle dim/shift during ball rush, then crisp slide+fade back in
    val titleAlpha = when {
        p < 0.08f -> 0.25f + (p / 0.08f) * 0.2f
        p < 0.42f -> 0.45f
        p < 0.58f -> 0.45f + ((p - 0.42f) / 0.16f) * 0.55f
        else -> 1f
    }
    val titleShiftX = when {
        p < 0.42f -> 0f
        p < 0.58f -> (1f - ((p - 0.42f) / 0.16f)) * (-10f)
        else -> 0f
    }

    Box(
        modifier = modifier
            .width(176.dp)
            .height(28.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "Cricket Live",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            ),
            color = TextPrimary,
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                alpha = titleAlpha
                translationX = titleShiftX
            }
        )

        Canvas(
            modifier = Modifier
                .width(176.dp)
                .height(28.dp)
        ) {
            val w = size.width
            val h = size.height
            val groundY = h * 0.86f
            val ballRadius = h * 0.19f
            val stumpsBaseX = w * 0.78f
            val stumpWidth = (w * 0.015f).coerceAtLeast(1.8f)
            val stumpHeight = h * 0.62f
            val stumpGap = w * 0.032f

            // Impact progress: 0 before hit (0.42), 0..1 during scatter (0.42..0.64), reset cleanly in rest (0.76..1.0)
            val hitT = if (p in 0.42f..0.72f) ((p - 0.42f) / 0.22f).coerceIn(0f, 1f) else 0f
            val stumpsAlpha = when {
                p < 0.42f -> 1f
                p < 0.64f -> (1f - ((p - 0.42f) / 0.22f)).coerceIn(0f, 1f)
                p < 0.74f -> 0f
                p < 0.86f -> ((p - 0.74f) / 0.12f).coerceIn(0f, 1f)
                else -> 1f
            }

            // 3 minimalist stumps + 2 bails
            if (stumpsAlpha > 0.01f) {
                val stumpColor = TextPrimary.copy(alpha = stumpsAlpha * 0.92f)
                val bailColor = LiveEmerald.copy(alpha = stumpsAlpha)

                // Scatter offsets & rotations per stump
                val stumpSpecs = listOf(
                    Triple(-1, -18f * hitT, -4f * hitT),
                    Triple(0, 26f * hitT, 10f * hitT),
                    Triple(1, 52f * hitT, 18f * hitT)
                )
                stumpSpecs.forEach { (slot, rotDeg, shiftX) ->
                    val baseX = stumpsBaseX + slot * stumpGap + shiftX
                    val liftY = if (hitT > 0f) -sin(hitT * Math.PI).toFloat() * h * (0.14f + abs(slot) * 0.08f) else 0f
                    val topY = groundY - stumpHeight + liftY
                    rotate(
                        degrees = rotDeg,
                        pivot = Offset(baseX, groundY + liftY)
                    ) {
                        drawRoundRect(
                            color = stumpColor,
                            topLeft = Offset(baseX - stumpWidth / 2f, topY),
                            size = Size(stumpWidth, stumpHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(stumpWidth / 2f)
                        )
                    }
                }

                // Bails popping upward on impact
                val bailLift = if (hitT > 0f) -sin(hitT * Math.PI).toFloat() * h * 0.34f - hitT * h * 0.06f else 0f
                val bailY = groundY - stumpHeight - 2f + bailLift
                listOf(-0.5f to -34f, 0.5f to 42f).forEach { (slot, rotDeg) ->
                    val bx = stumpsBaseX + slot * stumpGap + slot * hitT * 18f
                    rotate(degrees = rotDeg * hitT, pivot = Offset(bx, bailY)) {
                        drawLine(
                            color = bailColor,
                            start = Offset(bx - stumpGap * 0.40f, bailY),
                            end = Offset(bx + stumpGap * 0.40f, bailY),
                            strokeWidth = (stumpWidth * 0.9f).coerceAtLeast(1.8f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Tiny impact burst ring
            if (p in 0.42f..0.52f) {
                val burstT = (p - 0.42f) / 0.10f
                drawCircle(
                    color = ballColor.copy(alpha = (1f - burstT) * 0.7f),
                    radius = ballRadius * (0.8f + burstT * 1.9f),
                    center = Offset(stumpsBaseX - stumpGap, groundY - stumpHeight * 0.45f),
                    style = Stroke(width = 1.6f)
                )
            }

            // Cricket ball trajectory: bounce in (0.00..0.28), roll into stumps (0.28..0.44), fade away (0.44..0.58)
            val ballVisible = p <= 0.58f
            if (ballVisible) {
                val ballAlpha = if (p < 0.44f) 1f else (1f - (p - 0.44f) / 0.14f).coerceIn(0f, 1f)
                val ballX: Float
                val ballY: Float
                val spinDeg: Float

                if (p < 0.28f) {
                    val bt = p / 0.28f
                    ballX = -ballRadius + bt * (w * 0.46f + ballRadius)
                    // 3 damped parabolic bounces
                    val bouncePhase = abs(sin(bt * Math.PI * 3.0)).toFloat()
                    val damping = (1f - bt * 0.72f).coerceAtLeast(0.18f)
                    ballY = groundY - ballRadius - bouncePhase * (h * 0.52f) * damping
                    spinDeg = bt * 520f
                } else {
                    val rt = ((p - 0.28f) / 0.16f).coerceIn(0f, 1.4f)
                    ballX = w * 0.46f + rt * (stumpsBaseX - w * 0.46f)
                    ballY = groundY - ballRadius
                    spinDeg = 520f + rt * 540f
                }

                // Subtle ground shadow
                val heightRatio = ((groundY - ballRadius - ballY) / (h * 0.5f)).coerceIn(0f, 1f)
                drawOval(
                    color = Color.Black.copy(alpha = (0.45f * (1f - heightRatio * 0.6f)) * ballAlpha),
                    topLeft = Offset(ballX - ballRadius * 0.9f, groundY - 2f),
                    size = Size(ballRadius * 1.8f, 3.5f)
                )

                // Ball body + rotating seam
                drawCircle(
                    color = ballColor.copy(alpha = ballAlpha),
                    radius = ballRadius,
                    center = Offset(ballX, ballY)
                )
                rotate(degrees = spinDeg, pivot = Offset(ballX, ballY)) {
                    drawLine(
                        color = seamColor.copy(alpha = ballAlpha * 0.92f),
                        start = Offset(ballX - ballRadius * 0.78f, ballY - ballRadius * 0.20f),
                        end = Offset(ballX + ballRadius * 0.78f, ballY + ballRadius * 0.20f),
                        strokeWidth = (ballRadius * 0.24f).coerceAtLeast(1.1f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
