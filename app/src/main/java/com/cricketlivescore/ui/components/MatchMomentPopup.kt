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
    autoDismissMillis: Long = 2800L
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
        enter = fadeIn(tween(240)) +
            scaleIn(initialScale = 0.85f, animationSpec = tween(260)) +
            slideInVertically(initialOffsetY = { -it / 2 }, animationSpec = tween(260)),
        exit = fadeOut(tween(240)) +
            scaleOut(targetScale = 0.92f, animationSpec = tween(220)) +
            slideOutVertically(targetOffsetY = { -it / 2 }, animationSpec = tween(220)),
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
                    .shadow(8.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(bgStart, bgEnd)))
                    .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                    .clickable {
                        visible = false
                        onDismiss()
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MomentAnimatedIcon(kind = event.kind, accent = accent)
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            letterSpacing = 0.2.sp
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
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "moment_phase"
    )

    Canvas(modifier = Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        when (kind) {
            MatchMomentKind.HALF_CENTURY -> {
                // Raised cricket bat gently waving
                val angle = -24f + t * 22f
                rotate(degrees = angle, pivot = Offset(w * 0.5f, h * 0.88f)) {
                    // Handle
                    drawRoundRect(
                        color = Color(0xFF1F2937),
                        topLeft = Offset(w * 0.45f, h * 0.08f),
                        size = Size(w * 0.10f, h * 0.28f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    // Blade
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
                // Helmet + raised bat celebration bounce
                val bounce = -t * h * 0.09f
                // Raised bat on right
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
                // Helmet on left
                drawCircle(
                    color = accent,
                    radius = w * 0.27f,
                    center = Offset(w * 0.36f, h * 0.52f + bounce)
                )
                // Visor grille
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
                // Keeping gloves closing around a cricket ball
                val spread = (1f - t) * w * 0.11f
                drawRoundRect(
                    color = Color(0xFFF1F5F9),
                    topLeft = Offset(w * 0.08f + spread * 0.4f, h * 0.30f),
                    size = Size(w * 0.30f, h * 0.52f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRoundRect(
                    color = Color(0xFFF1F5F9),
                    topLeft = Offset(w * 0.62f - spread * 0.4f, h * 0.30f),
                    size = Size(w * 0.30f, h * 0.52f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawCircle(
                    color = accent,
                    radius = w * 0.18f,
                    center = Offset(w * 0.50f, h * 0.40f + t * h * 0.08f)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.38f, h * 0.40f + t * h * 0.08f),
                    end = Offset(w * 0.62f, h * 0.40f + t * h * 0.08f),
                    strokeWidth = 1.4f
                )
            }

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
