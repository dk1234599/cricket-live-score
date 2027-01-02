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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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

private val BALL_RED = Color(0xFFE03445)
private val BALL_WHITE = Color(0xFFF4F7FC)
private val BALL_PINK = Color(0xFFFF6B9E)

private val SEAM_WHITE = Color(0xFFF8FAFC)
private val SEAM_DARK = Color(0xFF2B3442)
private val SEAM_PINK_DARK = Color(0xFF230E18)

/**
 * Compact top-left "Cricket Live" launch intro animation.
 *
 * Plays EXACTLY ONCE per cold app launch / session (guarded by [hasPlayedIntro]),
 * then settles cleanly onto the crisp static "Cricket Live" title with no looping.
 */
@Composable
fun AnimatedCricketLogo(
    hasPlayedIntro: Boolean,
    onIntroComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hasPlayedIntro) {
        Box(
            modifier = modifier
                .height(36.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy((-3).dp)
            ) {
                Text(
                    text = "Cricket Live",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        lineHeight = 22.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = "by DK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        lineHeight = 10.sp
                    ),
                    color = LiveEmerald.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
        return
    }

    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3200, easing = LinearEasing)
        )
        onIntroComplete()
    }

    val p = progress.value

    // Smoothly transition Red (Test) -> White (ODI) -> Pink (D/N Test) during the single launch run
    val (ballColor, seamColor) = when {
        p < 0.33f -> {
            val t = (p / 0.33f).coerceIn(0f, 1f)
            lerp(BALL_RED, BALL_WHITE, t) to lerp(SEAM_WHITE, SEAM_DARK, t)
        }
        else -> {
            val t = ((p - 0.33f) / 0.33f).coerceIn(0f, 1f)
            lerp(BALL_WHITE, BALL_PINK, t) to lerp(SEAM_DARK, SEAM_PINK_DARK, t)
        }
    }

    // Title smoothly fades/slides into crisp full opacity after impact
    val titleAlpha = when {
        p < 0.12f -> 0.25f + (p / 0.12f) * 0.20f
        p < 0.56f -> 0.45f
        p < 0.80f -> 0.45f + ((p - 0.56f) / 0.24f) * 0.55f
        else -> 1f
    }
    val titleShiftX = when {
        p < 0.56f -> 0f
        p < 0.80f -> (1f - ((p - 0.56f) / 0.24f)) * (-10f)
        else -> 0f
    }

    Box(
        modifier = modifier
            .width(176.dp)
            .height(36.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy((-3).dp),
            modifier = Modifier.graphicsLayer {
                alpha = titleAlpha
                translationX = titleShiftX
            }
        ) {
            Text(
                text = "Cricket Live",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    lineHeight = 22.sp
                ),
                color = TextPrimary,
                maxLines = 1
            )
            Text(
                text = "by DK",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    lineHeight = 10.sp
                ),
                color = LiveEmerald.copy(alpha = 0.85f),
                maxLines = 1
            )
        }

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

            val hitT = if (p in 0.56f..0.90f) ((p - 0.56f) / 0.30f).coerceIn(0f, 1f) else 0f
            val stumpsAlpha = when {
                p < 0.56f -> 1f
                p < 0.90f -> (1f - ((p - 0.56f) / 0.34f)).coerceIn(0f, 1f)
                else -> 0f
            }

            // 3 minimalist stumps + 2 bails that scatter & fade after impact
            if (stumpsAlpha > 0.01f) {
                val stumpColor = TextPrimary.copy(alpha = stumpsAlpha * 0.92f)
                val bailColor = LiveEmerald.copy(alpha = stumpsAlpha)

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
                            cornerRadius = CornerRadius(stumpWidth / 2f)
                        )
                    }
                }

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
            if (p in 0.56f..0.72f) {
                val burstT = (p - 0.56f) / 0.16f
                drawCircle(
                    color = ballColor.copy(alpha = (1f - burstT) * 0.7f),
                    radius = ballRadius * (0.8f + burstT * 1.9f),
                    center = Offset(stumpsBaseX - stumpGap, groundY - stumpHeight * 0.45f),
                    style = Stroke(width = 1.6f)
                )
            }

            // Cricket ball trajectory: bounce in (0.00..0.38), roll rapidly into stumps (0.38..0.56), fade out (0.56..0.76)
            if (p <= 0.76f) {
                val ballAlpha = if (p < 0.56f) 1f else (1f - (p - 0.56f) / 0.20f).coerceIn(0f, 1f)
                val ballX: Float
                val ballY: Float
                val spinDeg: Float

                if (p < 0.38f) {
                    val bt = p / 0.38f
                    ballX = -ballRadius + bt * (w * 0.46f + ballRadius)
                    val bouncePhase = abs(sin(bt * Math.PI * 3.0)).toFloat()
                    val damping = (1f - bt * 0.72f).coerceAtLeast(0.18f)
                    ballY = groundY - ballRadius - bouncePhase * (h * 0.52f) * damping
                    spinDeg = bt * 520f
                } else {
                    val rt = ((p - 0.38f) / 0.18f).coerceIn(0f, 1.35f)
                    ballX = w * 0.46f + rt * (stumpsBaseX - w * 0.46f)
                    ballY = groundY - ballRadius
                    spinDeg = 520f + rt * 540f
                }

                val heightRatio = ((groundY - ballRadius - ballY) / (h * 0.5f)).coerceIn(0f, 1f)
                drawOval(
                    color = Color.Black.copy(alpha = (0.45f * (1f - heightRatio * 0.6f)) * ballAlpha),
                    topLeft = Offset(ballX - ballRadius * 0.9f, groundY - 2f),
                    size = Size(ballRadius * 1.8f, 3.5f)
                )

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
