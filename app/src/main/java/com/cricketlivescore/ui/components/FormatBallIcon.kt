package com.cricketlivescore.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cricketlivescore.data.model.FormatIconType
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh

/**
 * Circular animated cricket format icon rendered via Compose Canvas:
 * - Red leather ball with white seam for Day Test matches
 * - Pink ball with dark seam for Day-Night / Pink-ball Test matches
 * - Crisp white ball with subtle dark seam for ODI matches
 * - Miniature cricket bat + white ball together for T20 / T20I / Leagues
 */
@Composable
fun FormatBallIcon(
    iconType: FormatIconType,
    isLive: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val glowColor = when (iconType) {
        FormatIconType.TEST_DAY -> Color(0xFFE03E4E)
        FormatIconType.TEST_DAY_NIGHT -> Color(0xFFFF6B9E)
        FormatIconType.ODI -> LiveEmerald
        FormatIconType.T20_BAT_BALL -> LiveEmerald
    }

    val glowAlpha: Float
    val spinAngle: Float
    if (isLive) {
        val infiniteTransition = rememberInfiniteTransition(label = "format_icon_live")
        val animatedGlow by infiniteTransition.animateFloat(
            initialValue = 0.22f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "format_glow_alpha"
        )
        glowAlpha = animatedGlow
        spinAngle = if (iconType != FormatIconType.T20_BAT_BALL) {
            val animatedSpin by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 9000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ball_spin"
            )
            animatedSpin
        } else {
            val animatedTilt by infiniteTransition.animateFloat(
                initialValue = -5f,
                targetValue = 5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1800),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bat_tilt"
            )
            animatedTilt
        }
    } else {
        glowAlpha = 0f
        spinAngle = 0f
    }

    val borderColor = if (isLive) glowColor.copy(alpha = glowAlpha) else BorderSubtle
    val desc = when (iconType) {
        FormatIconType.TEST_DAY -> "Test match (red ball)"
        FormatIconType.TEST_DAY_NIGHT -> "Day-Night Test match (pink ball)"
        FormatIconType.ODI -> "ODI match (white ball)"
        FormatIconType.T20_BAT_BALL -> "T20 match (bat and ball)"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SurfaceElevatedHigh)
            .border(width = if (isLive) 1.25.dp else 1.dp, color = borderColor, shape = CircleShape)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = iconType,
            transitionSpec = {
                (fadeIn(animationSpec = tween(260)) +
                    scaleIn(initialScale = 0.7f, animationSpec = tween(260))) togetherWith
                    (fadeOut(animationSpec = tween(200)) +
                        scaleOut(targetScale = 0.7f, animationSpec = tween(200)))
            },
            label = "format_icon_transition"
        ) { currentType ->
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (currentType == FormatIconType.T20_BAT_BALL) 3.dp else 4.dp)
                    .graphicsLayer {
                        rotationZ = spinAngle
                    }
            ) {
                when (currentType) {
                    FormatIconType.TEST_DAY -> drawCricketBall(
                        lightColor = Color(0xFFE03445),
                        baseColor = Color(0xFFB31929),
                        darkColor = Color(0xFF6B0B16),
                        seamColor = Color(0xFFF6F7FB)
                    )

                    FormatIconType.TEST_DAY_NIGHT -> drawCricketBall(
                        lightColor = Color(0xFFFF90B7),
                        baseColor = Color(0xFFE84F86),
                        darkColor = Color(0xFF9E1F4F),
                        seamColor = Color(0xFF230E18)
                    )

                    FormatIconType.ODI -> drawCricketBall(
                        lightColor = Color(0xFFFFFFFF),
                        baseColor = Color(0xFFE4E9F2),
                        darkColor = Color(0xFFAAB4C4),
                        seamColor = Color(0xFF2D3645)
                    )

                    FormatIconType.T20_BAT_BALL -> drawBatAndBall()
                }
            }
        }
    }
}

private fun DrawScope.drawCricketBall(
    lightColor: Color,
    baseColor: Color,
    darkColor: Color,
    seamColor: Color
) {
    val radius = this.size.minDimension / 2f
    val center = Offset(this.size.width / 2f, this.size.height / 2f)

    // 3D-style spherical radial gradient
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lightColor, baseColor, darkColor),
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f),
            radius = radius * 1.45f
        ),
        radius = radius,
        center = center
    )

    // Diagonal seam line + subtle stitched double curve
    rotate(degrees = -34f, pivot = center) {
        val seamOffset = radius * 0.16f
        val strokeWidth = (radius * 0.17f).coerceAtLeast(1.1f)

        val upperSeam = Path().apply {
            moveTo(center.x - radius * 0.92f, center.y - seamOffset)
            quadraticTo(center.x, center.y - seamOffset * 2.2f, center.x + radius * 0.92f, center.y - seamOffset)
        }
        val lowerSeam = Path().apply {
            moveTo(center.x - radius * 0.92f, center.y + seamOffset)
            quadraticTo(center.x, center.y + seamOffset * 0.0f, center.x + radius * 0.92f, center.y + seamOffset)
        }
        drawPath(
            path = upperSeam,
            color = seamColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        drawPath(
            path = lowerSeam,
            color = seamColor.copy(alpha = 0.85f),
            style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round)
        )
    }

    // Specular highlight dot
    drawCircle(
        color = Color.White.copy(alpha = 0.28f),
        radius = radius * 0.2f,
        center = Offset(center.x - radius * 0.36f, center.y - radius * 0.38f)
    )
}

private fun DrawScope.drawBatAndBall() {
    val w = this.size.width
    val h = this.size.height

    // Angled wooden cricket bat
    rotate(degrees = 38f, pivot = Offset(w * 0.44f, h * 0.50f)) {
        val handleWidth = w * 0.14f
        val handleHeight = h * 0.30f
        val handleX = w * 0.37f
        val handleY = h * 0.08f

        // Dark rubber grip handle
        drawRoundRect(
            color = Color(0xFF434E61),
            topLeft = Offset(handleX, handleY),
            size = Size(handleWidth, handleHeight),
            cornerRadius = CornerRadius(handleWidth / 2f, handleWidth / 2f)
        )

        // Willow blade
        val bladeWidth = w * 0.30f
        val bladeHeight = h * 0.54f
        val bladeX = w * 0.29f
        val bladeY = handleY + handleHeight - h * 0.03f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF3D4A3), Color(0xFFD9AE73)),
                start = Offset(bladeX, bladeY),
                end = Offset(bladeX + bladeWidth, bladeY + bladeHeight)
            ),
            topLeft = Offset(bladeX, bladeY),
            size = Size(bladeWidth, bladeHeight),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Subtle spine ridge
        drawLine(
            color = Color(0xFFAA7C44).copy(alpha = 0.65f),
            start = Offset(bladeX + bladeWidth / 2f, bladeY + h * 0.05f),
            end = Offset(bladeX + bladeWidth / 2f, bladeY + bladeHeight - h * 0.08f),
            strokeWidth = (w * 0.045f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }

    // Small crisp white cricket ball positioned near the lower right
    val ballRadius = w * 0.23f
    val ballCenter = Offset(w * 0.72f, h * 0.70f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFE3E8F2), Color(0xFF9EA9BC)),
            center = Offset(ballCenter.x - ballRadius * 0.3f, ballCenter.y - ballRadius * 0.3f),
            radius = ballRadius * 1.4f
        ),
        radius = ballRadius,
        center = ballCenter
    )
    // Subtle dark seam across the tiny white ball
    drawLine(
        color = Color(0xFF2D3645).copy(alpha = 0.85f),
        start = Offset(ballCenter.x - ballRadius * 0.68f, ballCenter.y - ballRadius * 0.45f),
        end = Offset(ballCenter.x + ballRadius * 0.68f, ballCenter.y + ballRadius * 0.45f),
        strokeWidth = (ballRadius * 0.24f).coerceAtLeast(0.9f),
        cap = StrokeCap.Round
    )
}
