// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.MatchMomentEvent
import com.cricketlivescore.data.model.MatchMomentKind
import kotlinx.coroutines.delay

/**
 * Smooth floating milestone/wicket pop-up banner that auto-dismisses after ~2.8 seconds.
 */
@Composable
fun MatchMomentPopup(
    event: MatchMomentEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMillis: Long = 2500L
) {
    var visible by remember(event?.eventId) { mutableStateOf(event != null) }

    LaunchedEffect(event?.eventId) {
        if (event != null) {
            visible = true
            delay(autoDismissMillis)
            visible = false
            delay(320L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible && event != null,
        enter = fadeIn(tween(220)) +
            scaleIn(initialScale = 0.72f, animationSpec = tween(260)) +
            slideInVertically(initialOffsetY = { -it / 2 }, animationSpec = tween(260)),
        exit = fadeOut(tween(220)) +
            scaleOut(targetScale = 0.90f, animationSpec = tween(200)) +
            slideOutVertically(targetOffsetY = { -it / 2 }, animationSpec = tween(200)),
        modifier = modifier
    ) {
        if (event != null) {
            val (accent, bgStart, bgEnd) = when (event.kind) {
                MatchMomentKind.HALF_CENTURY -> Triple(
                    Color(0xFFFBBF24),
                    Color(0xFF33260A),
                    Color(0xFF211A09)
                )
                MatchMomentKind.CENTURY -> Triple(
                    Color(0xFF2EE59D),
                    Color(0xFF0C3325),
                    Color(0xFF1A2A10)
                )
                MatchMomentKind.BOUNDARY_FOUR -> Triple(
                    Color(0xFF22D3EE),
                    Color(0xFF072B36),
                    Color(0xFF0A2E25)
                )
                MatchMomentKind.BOUNDARY_SIX -> Triple(
                    Color(0xFFFDE047),
                    Color(0xFF332607),
                    Color(0xFF0A3324)
                )
                MatchMomentKind.WICKET_CAUGHT -> Triple(
                    Color(0xFFFB7185),
                    Color(0xFF36121A),
                    Color(0xFF200D12)
                )
                MatchMomentKind.WICKET_BOWLED,
                MatchMomentKind.WICKET_LBW,
                MatchMomentKind.WICKET_RUN_OUT,
                MatchMomentKind.WICKET_STUMPED,
                MatchMomentKind.WICKET_GENERIC -> Triple(
                    Color(0xFFEF4444),
                    Color(0xFF3A1111),
                    Color(0xFF200B0B)
                )
            }

            Row(
                modifier = Modifier
                    .shadow(10.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(bgStart, bgEnd)))
                    .border(1.3.dp, accent.copy(alpha = 0.90f), RoundedCornerShape(999.dp))
                    .clickable {
                        visible = false
                        onDismiss()
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                MomentAnimatedIcon(kind = event.kind, accent = accent)
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (event.kind == MatchMomentKind.BOUNDARY_FOUR || event.kind == MatchMomentKind.BOUNDARY_SIX) 13.sp else 12.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = accent,
                        maxLines = 1
                    )
                    if (event.subtitle.isNotBlank()) {
                        Text(
                            text = event.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MomentAnimatedIcon(
    kind: MatchMomentKind,
    accent: Color
) {
    val transition = rememberInfiniteTransition(label = "moment_icon_${kind.name}")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(820, easing = LinearEasing), RepeatMode.Reverse),
        label = "moment_phase"
    )

    if (kind == MatchMomentKind.BOUNDARY_FOUR || kind == MatchMomentKind.BOUNDARY_SIX) {
        val label = if (kind == MatchMomentKind.BOUNDARY_FOUR) "4" else "6"
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.width / 2f
                if (kind == MatchMomentKind.BOUNDARY_FOUR) {
                    // Glowing emerald/cyan ripple burst behind "4"
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF10B981).copy(alpha = 0.65f), Color(0xFF22D3EE).copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = maxR * (0.80f + t * 0.25f)
                        ),
                        radius = maxR * (0.80f + t * 0.25f),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = accent.copy(alpha = (1f - t * 0.55f).coerceIn(0.25f, 1f)),
                        radius = maxR * (0.62f + t * 0.30f),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6f)
                    )
                } else {
                    // Celebratory radial flare & sparkle particles behind "6"
                    val sparkAngles = listOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f)
                    sparkAngles.forEachIndexed { idx, deg ->
                        val rad = deg * kotlin.math.PI / 180.0
                        val dist = maxR * (0.58f + t * 0.38f + if (idx % 2 == 0) 0.04f else -0.04f)
                        val px = cx + (kotlin.math.cos(rad) * dist).toFloat()
                        val py = cy + (kotlin.math.sin(rad) * dist).toFloat()
                        val col = when (idx % 3) {
                            0 -> Color(0xFFFDE047)
                            1 -> Color(0xFF2EE59D)
                            else -> Color(0xFFFF7E5F)
                        }
                        drawCircle(
                            color = col.copy(alpha = (1f - t * 0.35f).coerceIn(0.3f, 1f)),
                            radius = if (idx % 2 == 0) 2.4f else 1.8f,
                            center = Offset(px, py)
                        )
                    }
                    drawCircle(
                        color = Color(0xFF2EE59D).copy(alpha = 0.28f),
                        radius = maxR * 0.66f,
                        center = Offset(cx, cy)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                ),
                color = if (kind == MatchMomentKind.BOUNDARY_FOUR) Color(0xFFECFEFF) else Color(0xFFFEF9C3)
            )
        }
        return
    }

    Canvas(modifier = Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        when (kind) {
            MatchMomentKind.HALF_CENTURY -> {
                val angle = -24f + t * 22f
                rotate(degrees = angle, pivot = Offset(w * 0.5f, h * 0.88f)) {
                    drawRoundRect(
                        color = Color(0xFF1F2937),
                        topLeft = Offset(w * 0.45f, h * 0.08f),
                        size = Size(w * 0.10f, h * 0.28f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.34f, h * 0.34f),
                        size = Size(w * 0.32f, h * 0.54f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawLine(
                        color = Color(0xFFFFF7ED),
                        start = Offset(w * 0.50f, h * 0.38f),
                        end = Offset(w * 0.50f, h * 0.82f),
                        strokeWidth = 1.6f
                    )
                }
            }

            MatchMomentKind.CENTURY -> {
                val bounce = -t * h * 0.09f
                rotate(degrees = -16f + t * 14f, pivot = Offset(w * 0.78f, h * 0.86f)) {
                    drawRoundRect(
                        color = Color(0xFFFBBF24),
                        topLeft = Offset(w * 0.71f, h * 0.24f),
                        size = Size(w * 0.16f, h * 0.56f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                    drawLine(
                        color = Color(0xFF1E293B),
                        start = Offset(w * 0.79f, h * 0.08f),
                        end = Offset(w * 0.79f, h * 0.26f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = accent,
                    radius = w * 0.27f,
                    center = Offset(w * 0.36f, h * 0.52f + bounce)
                )
                drawArc(
                    color = Color(0xFF0F172A),
                    startAngle = -15f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(w * 0.24f, h * 0.42f + bounce),
                    size = Size(w * 0.36f, h * 0.30f),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                )
                drawLine(
                    color = Color(0xFF0F172A),
                    start = Offset(w * 0.34f, h * 0.56f + bounce),
                    end = Offset(w * 0.60f, h * 0.56f + bounce),
                    strokeWidth = 2f
                )
            }

            MatchMomentKind.WICKET_CAUGHT -> {
                // Bare open cupped hands (palm + fingers) catching the cricket ball
                val skinTone = Color(0xFFFDBA74)
                val close = t * w * 0.05f
                val ballY = h * (0.28f + t * 0.14f)

                // Left cupped bare hand (palm + 3 curved fingers)
                val leftHand = Path().apply {
                    moveTo(w * 0.14f + close, h * 0.42f)
                    quadraticTo(w * 0.12f + close, h * 0.72f, w * 0.44f + close, h * 0.78f)
                    lineTo(w * 0.44f + close, h * 0.66f)
                    quadraticTo(w * 0.26f + close, h * 0.62f, w * 0.24f + close, h * 0.42f)
                    close()
                }
                drawPath(leftHand, color = skinTone)
                // Left fingers tips
                drawLine(skinTone, Offset(w * 0.15f + close, h * 0.42f), Offset(w * 0.11f + close, h * 0.28f), 2.2f, StrokeCap.Round)
                drawLine(skinTone, Offset(w * 0.22f + close, h * 0.42f), Offset(w * 0.20f + close, h * 0.26f), 2.2f, StrokeCap.Round)

                // Right cupped bare hand (palm + fingers mirrored)
                val rightHand = Path().apply {
                    moveTo(w * 0.86f - close, h * 0.42f)
                    quadraticTo(w * 0.88f - close, h * 0.72f, w * 0.56f - close, h * 0.78f)
                    lineTo(w * 0.56f - close, h * 0.66f)
                    quadraticTo(w * 0.74f - close, h * 0.62f, w * 0.76f - close, h * 0.42f)
                    close()
                }
                drawPath(rightHand, color = skinTone)
                drawLine(skinTone, Offset(w * 0.85f - close, h * 0.42f), Offset(w * 0.89f - close, h * 0.28f), 2.2f, StrokeCap.Round)
                drawLine(skinTone, Offset(w * 0.78f - close, h * 0.42f), Offset(w * 0.80f - close, h * 0.26f), 2.2f, StrokeCap.Round)

                // Cricket ball dropping cleanly into the open bare hands
                drawCircle(
                    color = accent,
                    radius = w * 0.17f,
                    center = Offset(w * 0.50f, ballY)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.37f, ballY),
                    end = Offset(w * 0.63f, ballY),
                    strokeWidth = 1.4f
                )
            }

            MatchMomentKind.BOUNDARY_FOUR,
            MatchMomentKind.BOUNDARY_SIX -> Unit

            MatchMomentKind.WICKET_BOWLED,
            MatchMomentKind.WICKET_RUN_OUT,
            MatchMomentKind.WICKET_STUMPED,
            MatchMomentKind.WICKET_GENERIC -> {
                // Shattering 3 stumps + flying bails
                val scatter = t * w * 0.16f
                // Left stump leaning left
                rotate(degrees = -14f * t, pivot = Offset(w * 0.28f, h * 0.90f)) {
                    drawLine(
                        color = Color(0xFFFDE68A),
                        start = Offset(w * 0.28f, h * 0.32f),
                        end = Offset(w * 0.28f, h * 0.90f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
                // Middle stump kicked back
                rotate(degrees = 10f * t, pivot = Offset(w * 0.50f, h * 0.90f)) {
                    drawLine(
                        color = Color(0xFFFDE68A),
                        start = Offset(w * 0.50f, h * 0.30f),
                        end = Offset(w * 0.50f, h * 0.90f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
                // Right stump leaning right
                rotate(degrees = 20f * t, pivot = Offset(w * 0.72f, h * 0.90f)) {
                    drawLine(
                        color = Color(0xFFFDE68A),
                        start = Offset(w * 0.72f, h * 0.32f),
                        end = Offset(w * 0.72f, h * 0.90f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
                // Flying bails
                drawLine(
                    color = accent,
                    start = Offset(w * 0.22f - scatter, h * 0.20f - scatter * 0.5f),
                    end = Offset(w * 0.44f - scatter * 0.5f, h * 0.14f - scatter * 0.7f),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accent,
                    start = Offset(w * 0.56f + scatter * 0.5f, h * 0.14f - scatter * 0.7f),
                    end = Offset(w * 0.78f + scatter, h * 0.22f - scatter * 0.4f),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round
                )
            }

            MatchMomentKind.WICKET_LBW -> {
                // Batting pad + cricket ball hitting pad
                drawRoundRect(
                    color = Color(0xFFF1F5F9),
                    topLeft = Offset(w * 0.38f, h * 0.14f),
                    size = Size(w * 0.34f, h * 0.76f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                // Knee roll straps
                drawLine(Color(0xFF94A3B8), Offset(w * 0.38f, h * 0.36f), Offset(w * 0.72f, h * 0.36f), 2f)
                drawLine(Color(0xFF94A3B8), Offset(w * 0.38f, h * 0.54f), Offset(w * 0.72f, h * 0.54f), 2f)
                // Red ball travelling left->right to strike pad
                val ballX = w * (0.14f + t * 0.28f)
                drawCircle(
                    color = accent,
                    radius = w * 0.16f,
                    center = Offset(ballX, h * 0.62f)
                )
                if (t > 0.75f) {
                    val impactPath = Path().apply {
                        moveTo(w * 0.44f, h * 0.44f)
                        lineTo(w * 0.30f, h * 0.36f)
                        moveTo(w * 0.44f, h * 0.80f)
                        lineTo(w * 0.30f, h * 0.88f)
                    }
                    drawPath(impactPath, color = Color(0xFFFBBF24), style = Stroke(width = 2f, cap = StrokeCap.Round))
                }
            }
        }
    }
}
