// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.cricketlivescore.data.model.BallEventType
import com.cricketlivescore.data.model.CommentaryBall
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.MatchSquad
import com.cricketlivescore.data.model.VenueWeather
import kotlin.math.roundToInt
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldBorder
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Angles on the top-down ground where 0° = right (3 o'clock / point), 90° = down (6 o'clock / straight past bowler),
 * -90° = up (12 o'clock / behind wicketkeeper), and 180° = left (9 o'clock / square leg)
 * assuming a right-handed batter facing downward toward the bowler.
 */
enum class ShotDirection(val angleDeg: Float, val label: String) {
    STRAIGHT(82f, "Straight"),
    LONG_OFF(56f, "Long-off"),
    MID_OFF(62f, "Mid-off"),
    EXTRA_COVER(28f, "Extra Cover"),
    COVER(8f, "Cover"),
    POINT(-16f, "Point"),
    GULLY(-44f, "Gully"),
    THIRD_MAN(-66f, "Third Man"),
    FINE_LEG(-118f, "Fine Leg"),
    SQUARE_LEG(-166f, "Square Leg"),
    MIDWICKET(148f, "Midwicket"),
    DEEP_MIDWICKET(138f, "Deep Midwicket"),
    MID_ON(116f, "Mid-on"),
    LONG_ON(112f, "Long-on")
}

enum class GroundBallOutcome(val chipLabel: String, val runsCount: Int, val accentHex: Long) {
    DOT("0", 0, 0xFF94A3B8),
    SINGLE("1", 1, 0xFF38BDF8),
    DOUBLE("2", 2, 0xFF22D3EE),
    TRIPLE("3", 3, 0xFF2DD4BF),
    FOUR("4", 4, 0xFF10B981),
    SIX("6", 6, 0xFFFDE047),
    WICKET("W", 0, 0xFFEF4444)
}

/**
 * Parses shot/fielding direction from ball-by-ball commentary text.
 */
fun parseShotDirection(text: String): ShotDirection {
    val l = text.trim().lowercase(Locale.US)
    return when {
        l.contains("extra cover") -> ShotDirection.EXTRA_COVER
        l.contains("deep midwicket") || l.contains("cow corner") || l.contains("deep mid-wicket") -> ShotDirection.DEEP_MIDWICKET
        l.contains("midwicket") || l.contains("mid-wicket") -> ShotDirection.MIDWICKET
        l.contains("long-off") || l.contains("long off") -> ShotDirection.LONG_OFF
        l.contains("long-on") || l.contains("long on") -> ShotDirection.LONG_ON
        l.contains("mid-off") || l.contains("mid off") -> ShotDirection.MID_OFF
        l.contains("mid-on") || l.contains("mid on") -> ShotDirection.MID_ON
        l.contains("third man") || l.contains("slip") -> ShotDirection.THIRD_MAN
        l.contains("fine leg") -> ShotDirection.FINE_LEG
        l.contains("square leg") || l.contains("backward square") -> ShotDirection.SQUARE_LEG
        l.contains("gully") || l.contains("backward point") -> ShotDirection.GULLY
        l.contains("point") -> ShotDirection.POINT
        l.contains("cover") -> ShotDirection.COVER
        l.contains("straight") || l.contains("down the ground") || l.contains("bowler") -> ShotDirection.STRAIGHT
        else -> ShotDirection.EXTRA_COVER
    }
}

/**
 * Maps a [CommentaryBall] to a [GroundBallOutcome] for the interactive ground canvas.
 */
fun outcomeFromBall(ball: CommentaryBall?): GroundBallOutcome {
    if (ball == null) return GroundBallOutcome.SINGLE
    return when (ball.eventType) {
        BallEventType.WICKET -> GroundBallOutcome.WICKET
        BallEventType.SIX -> GroundBallOutcome.SIX
        BallEventType.FOUR -> GroundBallOutcome.FOUR
        BallEventType.DOT -> GroundBallOutcome.DOT
        BallEventType.SINGLE -> GroundBallOutcome.SINGLE
        BallEventType.DOUBLE -> GroundBallOutcome.DOUBLE
        BallEventType.TRIPLE -> GroundBallOutcome.TRIPLE
        BallEventType.WIDE, BallEventType.NO_BALL -> GroundBallOutcome.SINGLE
        BallEventType.BYE, BallEventType.OTHER -> when (ball.runs) {
            0 -> GroundBallOutcome.DOT
            1 -> GroundBallOutcome.SINGLE
            2 -> GroundBallOutcome.DOUBLE
            3 -> GroundBallOutcome.TRIPLE
            4 -> GroundBallOutcome.FOUR
            6 -> GroundBallOutcome.SIX
            else -> if (ball.runs >= 4) GroundBallOutcome.FOUR else GroundBallOutcome.SINGLE
        }
    }
}

private fun shortPlayerName(raw: String, fallback: String): String {
    val clean = raw.trim().replace("*", "")
    if (clean.isEmpty()) return fallback
    val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    val last = parts.lastOrNull() ?: clean
    return if (last.length <= 9) last else last.take(8) + "."
}

private fun playerInitials(raw: String, fallback: String): String {
    val clean = raw.trim().replace("*", "")
    if (clean.isEmpty()) return fallback
    val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
        clean.length >= 2 -> clean.take(2).uppercase(Locale.US)
        else -> clean.uppercase(Locale.US)
    }
}

private data class FielderSpot(
    val normAngleDeg: Float,
    val radiusFraction: Float,
    val positionLabel: String
)

private data class GroundPlayerMarker(
    val shortName: String,
    val initials: String,
    val imgUrl: String?
)

private val BASE_FIELD_POSITIONS = listOf(
    FielderSpot(-90f, 0.24f, "WK"),         // Wicketkeeper
    FielderSpot(-52f, 0.30f, "Slip"),       // Slip
    FielderSpot(-12f, 0.44f, "Point"),      // Point
    FielderSpot(18f, 0.45f, "Cover"),       // Cover
    FielderSpot(54f, 0.46f, "Mid-off"),     // Mid-off
    FielderSpot(122f, 0.46f, "Mid-on"),     // Mid-on
    FielderSpot(156f, 0.45f, "Midwkt"),     // Midwicket
    FielderSpot(-164f, 0.44f, "Sq Leg"),    // Square leg
    FielderSpot(-124f, 0.78f, "Fine Leg"),  // Deep fine leg
    FielderSpot(38f, 0.84f, "Deep Cov"),    // Deep extra cover
    FielderSpot(138f, 0.85f, "Long-on")     // Deep midwicket
)

private fun lookupPlayerPhoto(name: String, matchSquad: MatchSquad?): String? {
    if (matchSquad == null || name.isBlank()) return null
    val norm = name.trim().lowercase(Locale.US).replace("*", "")
    val last = norm.split(Regex("\\s+")).lastOrNull().orEmpty()
    val allPlayers = matchSquad.teams.flatMap { it.players }
    val match = allPlayers.firstOrNull { p ->
        val pn = p.name.trim().lowercase(Locale.US)
        pn == norm || pn.contains(norm) || norm.contains(pn) || (last.length >= 4 && pn.endsWith(last))
    }
    return match?.imgUrl?.takeIf { it.startsWith("https://") }
}

private fun resolveFielderMarkers(
    match: CricketMatch,
    inning: InningCard?,
    bowlerName: String,
    matchSquad: MatchSquad?
): List<GroundPlayerMarker> {
    val battingTeamName = inning?.inning?.substringBefore(" Inning", missingDelimiterValue = "")
        ?.trim()?.lowercase(Locale.US).orEmpty()
    val bowlingSquad = matchSquad?.teams?.firstOrNull { t ->
        battingTeamName.isEmpty() || !t.teamName.lowercase(Locale.US).contains(battingTeamName)
    }
    val bowlerNorm = bowlerName.trim().lowercase(Locale.US)
    val candidates = buildList {
        bowlingSquad?.players?.forEach { p ->
            if (!p.name.trim().lowercase(Locale.US).contains(bowlerNorm) || bowlerNorm.isEmpty()) {
                add(
                    GroundPlayerMarker(
                        shortName = shortPlayerName(p.name, "FLDR"),
                        initials = playerInitials(p.name, "F"),
                        imgUrl = p.imgUrl
                    )
                )
            }
        }
        inning?.bowling?.forEach { bw ->
            val bwNorm = bw.name.trim().lowercase(Locale.US)
            if (bwNorm != bowlerNorm && none { it.shortName.equals(shortPlayerName(bw.name, ""), ignoreCase = true) }) {
                add(
                    GroundPlayerMarker(
                        shortName = shortPlayerName(bw.name, "FLDR"),
                        initials = playerInitials(bw.name, "F"),
                        imgUrl = lookupPlayerPhoto(bw.name, matchSquad)
                    )
                )
            }
        }
    }
    return BASE_FIELD_POSITIONS.mapIndexed { idx, spot ->
        candidates.getOrNull(idx) ?: GroundPlayerMarker(
            shortName = spot.positionLabel,
            initials = spot.positionLabel.take(2).uppercase(Locale.US),
            imgUrl = null
        )
    }
}

/**
 * Interactive top-down Cricket Ground visualization rendered with Jetpack Compose [Canvas]
 * plus circular player face/initial avatar markers with short last names underneath.
 */
@Composable
fun LiveGroundAnimationSection(
    match: CricketMatch,
    inning: InningCard?,
    latestBall: CommentaryBall?,
    isCommentaryLoading: Boolean,
    onRefreshCommentary: () -> Unit,
    modifier: Modifier = Modifier,
    scoreDelta: com.cricketlivescore.data.model.ScoreDeltaEvent? = null,
    matchSquad: MatchSquad? = null,
    venueWeather: VenueWeather? = null,
    isWeatherLoading: Boolean = false,
    weatherError: String? = null
) {
    val effectiveBall = remember(scoreDelta?.eventId, latestBall?.id) {
        scoreDelta?.commentaryBall ?: latestBall
    }
    val liveOutcome = remember(effectiveBall?.id, effectiveBall?.runs, effectiveBall?.eventType) {
        if (effectiveBall != null) outcomeFromBall(effectiveBall) else null
    }
    var overrideOutcome by remember(match.id) { mutableStateOf<GroundBallOutcome?>(null) }
    var replayTrigger by remember(match.id) { mutableIntStateOf(0) }

    // Automatically snap back to live score-synced animation whenever a fresh score delta arrives
    LaunchedEffect(scoreDelta?.eventId) {
        if (scoreDelta != null) {
            overrideOutcome = null
        }
    }

    val activeOutcome = overrideOutcome ?: liveOutcome ?: GroundBallOutcome.FOUR
    val shotDirection = remember(effectiveBall?.text, activeOutcome, replayTrigger) {
        if (effectiveBall != null && overrideOutcome == null && effectiveBall.text.isNotBlank()) {
            parseShotDirection(effectiveBall.text)
        } else {
            when (activeOutcome) {
                GroundBallOutcome.DOT -> ShotDirection.MID_OFF
                GroundBallOutcome.SINGLE -> ShotDirection.COVER
                GroundBallOutcome.DOUBLE -> ShotDirection.MIDWICKET
                GroundBallOutcome.TRIPLE -> ShotDirection.EXTRA_COVER
                GroundBallOutcome.FOUR -> ShotDirection.POINT
                GroundBallOutcome.SIX -> ShotDirection.LONG_ON
                GroundBallOutcome.WICKET -> ShotDirection.STRAIGHT
            }
        }
    }

    val activeBatterRoles = remember(inning?.batting, effectiveBall?.batsman) {
        if (inning != null) resolveActiveBatterRoles(inning.batting, effectiveBall?.batsman) else emptyMap()
    }
    val strikerRaw = remember(inning?.batting, activeBatterRoles, effectiveBall?.batsman) {
        val fromCard = activeBatterRoles.entries.firstOrNull { it.value == ActiveBatterRole.ON_STRIKE }
            ?.let { inning?.batting?.getOrNull(it.key)?.name }
        fromCard ?: effectiveBall?.batsman?.takeIf { it.isNotBlank() } ?: match.shortCodeForTeam(match.teams.firstOrNull().orEmpty()).ifBlank { "STR" }
    }
    val nonStrikerRaw = remember(inning?.batting, activeBatterRoles) {
        activeBatterRoles.entries.firstOrNull { it.value == ActiveBatterRole.NON_STRIKER }
            ?.let { inning?.batting?.getOrNull(it.key)?.name }
            ?: "NON-STR"
    }
    val bowlerRaw = remember(inning?.bowling, effectiveBall?.bowler) {
        val fromBall = effectiveBall?.bowler?.takeIf { it.isNotBlank() && it != "Live Score Delta" }
        val fromCard = inning?.let {
            resolveCurrentBowlerIndex(it.bowling, fromBall, true)?.let { idx -> it.bowling.getOrNull(idx)?.name }
        }
        fromBall ?: fromCard ?: "BOWLER"
    }

    val strikerLabel = remember(strikerRaw) { shortPlayerName(strikerRaw, "Striker") }
    val nonStrikerLabel = remember(nonStrikerRaw) { shortPlayerName(nonStrikerRaw, "Non-Str") }
    val bowlerLabel = remember(bowlerRaw) { shortPlayerName(bowlerRaw, "Bowler") }

    val progress = remember { Animatable(0f) }
    LaunchedEffect(scoreDelta?.eventId, latestBall?.id, activeOutcome, replayTrigger) {
        progress.snapTo(0f)
        val duration = when (activeOutcome) {
            GroundBallOutcome.TRIPLE -> 3400
            GroundBallOutcome.DOUBLE -> 3100
            GroundBallOutcome.SINGLE -> 2750
            GroundBallOutcome.SIX -> 2900
            GroundBallOutcome.FOUR -> 2750
            GroundBallOutcome.WICKET -> 2400
            GroundBallOutcome.DOT -> 2100
        }
        progress.animateTo(1f, animationSpec = tween(durationMillis = duration, easing = LinearEasing))
    }

    val accentColor = Color(activeOutcome.accentHex)
    val p = progress.value

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceElevated)
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.20f))
                        .border(1.dp, accentColor.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeOutcome.chipLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accentColor
                    )
                }
                Column {
                    Text(
                        text = if (overrideOutcome == null && effectiveBall != null) {
                            val tag = if (scoreDelta != null && effectiveBall.id == scoreDelta.eventId) "Score-synced" else shotDirection.label
                            "${effectiveBall.overLabel.ifBlank { "Last ball" }} • $tag"
                        } else {
                            "Ground View • ${shotDirection.label}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (overrideOutcome == null && effectiveBall != null) {
                            effectiveBall.text.ifBlank { "$bowlerLabel to $strikerLabel" }
                        } else if (effectiveBall == null) {
                            "Preview mode (tap any ball chip below)"
                        } else {
                            "Simulated ${activeOutcome.chipLabel} animation"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { replayTrigger++ },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Replay animation",
                        tint = LiveEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        overrideOutcome = null
                        onRefreshCommentary()
                    },
                    enabled = !isCommentaryLoading,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh live ball",
                        tint = TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        val fielderMarkers = remember(match.id, inning, bowlerRaw, matchSquad) {
            resolveFielderMarkers(match, inning, bowlerRaw, matchSquad)
        }
        val strikerMarker = remember(strikerRaw, matchSquad) {
            GroundPlayerMarker(strikerLabel, playerInitials(strikerRaw, "S"), lookupPlayerPhoto(strikerRaw, matchSquad))
        }
        val nonStrikerMarker = remember(nonStrikerRaw, matchSquad) {
            GroundPlayerMarker(nonStrikerLabel, playerInitials(nonStrikerRaw, "NS"), lookupPlayerPhoto(nonStrikerRaw, matchSquad))
        }
        val bowlerMarker = remember(bowlerRaw, matchSquad) {
            GroundPlayerMarker(bowlerLabel, playerInitials(bowlerRaw, "B"), lookupPlayerPhoto(bowlerRaw, matchSquad))
        }
        val bowlingJerseyColor = remember(match.teams, inning?.inning) {
            val batTeam = inning?.inning?.substringBefore(" Inning", "")?.trim()?.lowercase(Locale.US).orEmpty()
            val bowlTeam = match.teams.firstOrNull { batTeam.isEmpty() || !it.lowercase(Locale.US).contains(batTeam) }
            if (bowlTeam != null) teamPrimaryColor(bowlTeam) else Color(0xFF38BDF8)
        }

        // Top-down interactive cricket ground canvas with circular avatar overlays
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0A1410))
                .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                .clickable { replayTrigger++ }
                .padding(8.dp)
        ) {
            val density = LocalDensity.current
            val boxWidthPx = with(density) { maxWidth.toPx() }
            val boxHeightPx = with(density) { maxHeight.toPx() }
            val cxPx = boxWidthPx / 2f
            val cyPx = boxHeightPx / 2f
            val boundaryRPx = minOf(boxWidthPx, boxHeightPx) * 0.455f
            val pitchWPx = boundaryRPx * 0.14f
            val pitchHPx = boundaryRPx * 0.40f
            val pitchTopPx = cyPx - pitchHPx / 2f
            val strikerCreaseYPx = pitchTopPx + pitchHPx * 0.16f
            val bowlerCreaseYPx = pitchTopPx + pitchHPx * 0.84f

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val boundaryR = minOf(w, h) * 0.455f
                val innerR = boundaryR * 0.49f

                // Outer turf mowed radial grass
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1A4D2E),
                            Color(0xFF143C24),
                            Color(0xFF0E2C1B),
                            Color(0xFF0A1F14)
                        ),
                        center = Offset(cx, cy),
                        radius = boundaryR * 1.12f
                    ),
                    radius = boundaryR * 1.07f,
                    center = Offset(cx, cy)
                )

                // Subtle alternating mowed grass rings
                for (ring in listOf(0.84f, 0.64f, 0.44f)) {
                    drawCircle(
                        color = Color(0xFF22C55E).copy(alpha = 0.045f),
                        radius = boundaryR * ring,
                        center = Offset(cx, cy)
                    )
                }

                // Boundary rope
                val boundaryHighlight = if (activeOutcome == GroundBallOutcome.FOUR && p > 0.48f) {
                    Color(0xFF22D3EE)
                } else if (activeOutcome == GroundBallOutcome.SIX && p > 0.48f) {
                    Color(0xFFFDE047)
                } else {
                    Color(0xFFE2E8F0).copy(alpha = 0.85f)
                }
                drawCircle(
                    color = boundaryHighlight,
                    radius = boundaryR,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (activeOutcome == GroundBallOutcome.FOUR || activeOutcome == GroundBallOutcome.SIX) 3.4f else 2.6f)
                )

                // 30-yard inner circle (dashed)
                drawCircle(
                    color = Color.White.copy(alpha = 0.42f),
                    radius = innerR,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 1.6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )

                // Central pitch rectangle
                val pitchW = boundaryR * 0.14f
                val pitchH = boundaryR * 0.40f
                val pitchLeft = cx - pitchW / 2f
                val pitchTop = cy - pitchH / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFD6B98C), Color(0xFFC4A16D), Color(0xFFD6B98C)),
                        startY = pitchTop,
                        endY = pitchTop + pitchH
                    ),
                    topLeft = Offset(pitchLeft, pitchTop),
                    size = Size(pitchW, pitchH),
                    cornerRadius = CornerRadius(4f, 4f)
                )

                // Popping creases at both ends
                val strikerCreaseY = pitchTop + pitchH * 0.16f
                val bowlerCreaseY = pitchTop + pitchH * 0.84f
                drawLine(
                    color = Color.White.copy(alpha = 0.9f),
                    start = Offset(pitchLeft - pitchW * 0.42f, strikerCreaseY),
                    end = Offset(pitchLeft + pitchW * 1.42f, strikerCreaseY),
                    strokeWidth = 1.6f
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.9f),
                    start = Offset(pitchLeft - pitchW * 0.42f, bowlerCreaseY),
                    end = Offset(pitchLeft + pitchW * 1.42f, bowlerCreaseY),
                    strokeWidth = 1.6f
                )

                // Stumps at both ends (top = striker end, bottom = bowler end)
                val wicketHitT = if (activeOutcome == GroundBallOutcome.WICKET && p > 0.30f) {
                    ((p - 0.30f) / 0.35f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val topWicketY = pitchTop + pitchH * 0.08f
                val bottomWicketY = pitchTop + pitchH * 0.92f
                for (slot in listOf(-1, 0, 1)) {
                    val sx = cx + slot * (pitchW * 0.24f)
                    val topShift = if (wicketHitT > 0f) slot * wicketHitT * 10f else 0f
                    val topLift = if (wicketHitT > 0f) -sin(wicketHitT * PI).toFloat() * 12f else 0f
                    drawCircle(
                        color = if (wicketHitT > 0f) Color(0xFFEF4444) else Color(0xFFFDE68A),
                        radius = 2.6f,
                        center = Offset(sx + topShift, topWicketY + topLift)
                    )
                    drawCircle(
                        color = Color(0xFFFDE68A),
                        radius = 2.4f,
                        center = Offset(sx, bottomWicketY)
                    )
                }

                // Target outfield direction coordinates
                val dirRad = shotDirection.angleDeg * PI / 180.0
                val targetDist = when (activeOutcome) {
                    GroundBallOutcome.SIX -> boundaryR * 1.09f
                    GroundBallOutcome.FOUR -> boundaryR * 0.99f
                    GroundBallOutcome.TRIPLE -> boundaryR * 0.86f
                    GroundBallOutcome.DOUBLE -> boundaryR * 0.72f
                    GroundBallOutcome.SINGLE -> boundaryR * 0.56f
                    GroundBallOutcome.DOT -> boundaryR * 0.30f
                    GroundBallOutcome.WICKET -> 0f
                }
                val targetPoint = if (activeOutcome == GroundBallOutcome.WICKET) {
                    Offset(cx, topWicketY)
                } else {
                    Offset(
                        cx + (cos(dirRad) * targetDist).toFloat(),
                        cy + (sin(dirRad) * targetDist).toFloat()
                    )
                }

                // Subtle dashed trajectory guide for shot
                if (activeOutcome != GroundBallOutcome.WICKET && activeOutcome != GroundBallOutcome.DOT && p > 0.28f) {
                    val lineAlpha = ((p - 0.28f) / 0.14f).coerceIn(0f, 1f) * 0.55f
                    drawLine(
                        color = accentColor.copy(alpha = lineAlpha),
                        start = Offset(cx, strikerCreaseY),
                        end = targetPoint,
                        strokeWidth = if (activeOutcome == GroundBallOutcome.FOUR || activeOutcome == GroundBallOutcome.SIX) 2.5f else 1.8f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                }

                // Highlight chaser zone and run count badge on the pitch
                val chaseT = if (p > 0.32f) ((p - 0.32f) / 0.34f).coerceIn(0f, 1f) else 0f
                val closestIdx = if (activeOutcome in listOf(GroundBallOutcome.SINGLE, GroundBallOutcome.DOUBLE, GroundBallOutcome.TRIPLE, GroundBallOutcome.FOUR)) {
                    BASE_FIELD_POSITIONS.indices.minByOrNull { idx ->
                        if (idx == 0) 999f else {
                            val diff = abs(BASE_FIELD_POSITIONS[idx].normAngleDeg - shotDirection.angleDeg)
                            minOf(diff, 360f - diff)
                        }
                    } ?: -1
                } else {
                    -1
                }
                if (closestIdx >= 0 && chaseT > 0f) {
                    val spot = BASE_FIELD_POSITIONS[closestIdx]
                    val rad = spot.normAngleDeg * PI / 180.0
                    val basePos = Offset(
                        cx + (cos(rad) * boundaryR * spot.radiusFraction).toFloat(),
                        cy + (sin(rad) * boundaryR * spot.radiusFraction).toFloat()
                    )
                    val chaserPos = Offset(
                        basePos.x + (targetPoint.x - basePos.x) * (chaseT * 0.72f),
                        basePos.y + (targetPoint.y - basePos.y) * (chaseT * 0.72f)
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.28f),
                        radius = 18f,
                        center = chaserPos
                    )
                }

                // Highlight exact run count badge cleanly on the pitch during 1/2/3 runs
                val runCrossCount = when (activeOutcome) {
                    GroundBallOutcome.SINGLE -> 1
                    GroundBallOutcome.DOUBLE -> 2
                    GroundBallOutcome.TRIPLE -> 3
                    else -> 0
                }
                if (runCrossCount > 0 && p > 0.44f) {
                    val badgeR = 19f
                    drawCircle(color = Color(0xFF0B0D10).copy(alpha = 0.88f), radius = badgeR, center = Offset(cx, cy))
                    drawCircle(color = accentColor, radius = badgeR, center = Offset(cx, cy), style = Stroke(width = 2.4f))
                    val textPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 26f
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = true
                        isAntiAlias = true
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        "${runCrossCount}",
                        cx,
                        cy + 9f,
                        textPaint
                    )
                }

                val bowlerReleaseY = bowlerCreaseY

                // Ball flight animation: delivery (0.20..0.34), shot/travel (0.34..0.62)
                if (p >= 0.20f) {
                    val ballCenter: Offset
                    var ballScale = 1f
                    var ballShadowOffset = 0f

                    if (p < 0.34f) {
                        val dt = ((p - 0.20f) / 0.14f).coerceIn(0f, 1f)
                        val start = Offset(cx + pitchW * 0.22f, bowlerReleaseY)
                        val end = Offset(cx, if (activeOutcome == GroundBallOutcome.WICKET) topWicketY else strikerCreaseY)
                        ballCenter = Offset(
                            start.x + (end.x - start.x) * dt,
                            start.y + (end.y - start.y) * dt
                        )
                    } else if (activeOutcome == GroundBallOutcome.WICKET) {
                        ballCenter = Offset(cx, topWicketY - 2f)
                    } else if (activeOutcome == GroundBallOutcome.DOT) {
                        val st = ((p - 0.34f) / 0.24f).coerceIn(0f, 1f)
                        ballCenter = Offset(
                            cx + (targetPoint.x - cx) * st * 0.6f,
                            strikerCreaseY + (targetPoint.y - strikerCreaseY) * st * 0.6f
                        )
                    } else {
                        val st = ((p - 0.34f) / 0.30f).coerceIn(0f, 1f)
                        ballCenter = Offset(
                            cx + (targetPoint.x - cx) * st,
                            strikerCreaseY + (targetPoint.y - strikerCreaseY) * st
                        )
                        if (activeOutcome == GroundBallOutcome.SIX) {
                            val heightArc = sin(st * PI).toFloat()
                            ballScale = 1f + heightArc * 1.45f
                            ballShadowOffset = heightArc * 18f
                        } else if (activeOutcome == GroundBallOutcome.FOUR) {
                            val bounce = abs(sin(st * PI * 3.0)).toFloat() * (1f - st * 0.7f)
                            ballScale = 1f + bounce * 0.35f
                            ballShadowOffset = bounce * 5f
                        }
                    }

                    // Soft ground shadow underneath ball for height cues on SIX / FOUR
                    if (ballShadowOffset > 0.5f) {
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.38f),
                            radius = 5.5f * (0.9f + ballScale * 0.1f),
                            center = Offset(ballCenter.x + ballShadowOffset * 0.35f, ballCenter.y + ballShadowOffset)
                        )
                    }

                    // Boundary hit flares on FOUR / SIX at rope
                    if ((activeOutcome == GroundBallOutcome.FOUR || activeOutcome == GroundBallOutcome.SIX) && p > 0.62f) {
                        val flareT = ((p - 0.62f) / 0.32f).coerceIn(0f, 1f)
                        drawCircle(
                            color = accentColor.copy(alpha = (1f - flareT) * 0.75f),
                            radius = 10f + flareT * 34f,
                            center = targetPoint,
                            style = Stroke(width = 3.2f)
                        )
                        if (activeOutcome == GroundBallOutcome.SIX) {
                            val sparkAngles = listOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f)
                            sparkAngles.forEachIndexed { idx, deg ->
                                val r2 = deg * PI / 180.0
                                val dist = 12f + flareT * (30f + (idx % 2) * 10f)
                                drawCircle(
                                    color = (if (idx % 2 == 0) Color(0xFFFDE047) else Color(0xFF2EE59D))
                                        .copy(alpha = (1f - flareT).coerceIn(0f, 1f)),
                                    radius = 3.4f,
                                    center = Offset(
                                        targetPoint.x + (cos(r2) * dist).toFloat(),
                                        targetPoint.y + (sin(r2) * dist).toFloat()
                                    )
                                )
                            }
                        }
                    }

                    val ballR = 5.8f * ballScale
                    drawCircle(
                        color = Color.White,
                        radius = ballR,
                        center = ballCenter
                    )
                    rotate(degrees = p * 720f, pivot = ballCenter) {
                        drawLine(
                            color = Color(0xFFEF4444),
                            start = Offset(ballCenter.x - ballR * 0.7f, ballCenter.y),
                            end = Offset(ballCenter.x + ballR * 0.7f, ballCenter.y),
                            strokeWidth = (ballR * 0.28f).coerceAtLeast(1.4f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Overlay circular face/initial avatar markers with short last names underneath
            val chaseTOverlay = if (p > 0.32f) ((p - 0.32f) / 0.34f).coerceIn(0f, 1f) else 0f
            val dirRadOverlay = shotDirection.angleDeg * PI / 180.0
            val targetDistOverlay = when (activeOutcome) {
                GroundBallOutcome.SIX -> boundaryRPx * 1.09f
                GroundBallOutcome.FOUR -> boundaryRPx * 0.99f
                GroundBallOutcome.TRIPLE -> boundaryRPx * 0.86f
                GroundBallOutcome.DOUBLE -> boundaryRPx * 0.72f
                GroundBallOutcome.SINGLE -> boundaryRPx * 0.56f
                GroundBallOutcome.DOT -> boundaryRPx * 0.30f
                GroundBallOutcome.WICKET -> 0f
            }
            val targetPtOverlay = if (activeOutcome == GroundBallOutcome.WICKET) {
                Offset(cxPx, pitchTopPx + pitchHPx * 0.08f)
            } else {
                Offset(
                    cxPx + (cos(dirRadOverlay) * targetDistOverlay).toFloat(),
                    cyPx + (sin(dirRadOverlay) * targetDistOverlay).toFloat()
                )
            }
            val closestIdxOverlay = if (activeOutcome in listOf(GroundBallOutcome.SINGLE, GroundBallOutcome.DOUBLE, GroundBallOutcome.TRIPLE, GroundBallOutcome.FOUR)) {
                BASE_FIELD_POSITIONS.indices.minByOrNull { idx ->
                    if (idx == 0) 999f else {
                        val diff = abs(BASE_FIELD_POSITIONS[idx].normAngleDeg - shotDirection.angleDeg)
                        minOf(diff, 360f - diff)
                    }
                } ?: -1
            } else -1

            BASE_FIELD_POSITIONS.forEachIndexed { idx, spot ->
                val rad = spot.normAngleDeg * PI / 180.0
                val basePos = Offset(
                    cxPx + (cos(rad) * boundaryRPx * spot.radiusFraction).toFloat(),
                    cyPx + (sin(rad) * boundaryRPx * spot.radiusFraction).toFloat()
                )
                val isChaser = idx == closestIdxOverlay
                val pos = if (isChaser && chaseTOverlay > 0f) {
                    Offset(
                        basePos.x + (targetPtOverlay.x - basePos.x) * (chaseTOverlay * 0.72f),
                        basePos.y + (targetPtOverlay.y - basePos.y) * (chaseTOverlay * 0.72f)
                    )
                } else basePos
                val marker = fielderMarkers[idx]
                GroundAvatarMarker(
                    marker = marker,
                    borderColor = if (idx == 0) Color(0xFFF59E0B) else if (isChaser) accentColor else bowlingJerseyColor,
                    fillColor = if (idx == 0) Color(0xFF78350F) else bowlingJerseyColor.copy(alpha = 0.82f),
                    avatarSize = 21.dp,
                    centerX = pos.x,
                    centerY = pos.y
                )
            }

            // Bowler avatar marker
            val bowlerStartYPx = pitchTopPx + pitchHPx + boundaryRPx * 0.16f
            val bowlerRunTOverlay = (p / 0.26f).coerceIn(0f, 1f)
            val bowlerYPx = bowlerStartYPx + (bowlerCreaseYPx + 4f - bowlerStartYPx) * bowlerRunTOverlay
            GroundAvatarMarker(
                marker = bowlerMarker,
                borderColor = Color(0xFFEF4444),
                fillColor = Color(0xFF991B1B),
                avatarSize = 23.dp,
                centerX = cxPx + pitchWPx * 0.95f,
                centerY = bowlerYPx
            )

            // Striker & Non-Striker crossing the pitch
            val runCrossOverlay = when (activeOutcome) {
                GroundBallOutcome.SINGLE -> 1
                GroundBallOutcome.DOUBLE -> 2
                GroundBallOutcome.TRIPLE -> 3
                else -> 0
            }
            val crossFracOverlay = if (runCrossOverlay > 0 && p > 0.46f) {
                val runWindow = ((p - 0.46f) / 0.46f).coerceIn(0f, 1f)
                val totalPhase = runWindow * runCrossOverlay
                val legIndex = totalPhase.toInt().coerceAtMost(runCrossOverlay - 1)
                val legT = (totalPhase - legIndex).coerceIn(0f, 1f)
                if (legIndex % 2 == 0) legT else 1f - legT
            } else 0f

            val strikerYPx = strikerCreaseYPx + (bowlerCreaseYPx - strikerCreaseYPx) * crossFracOverlay
            val nonStrikerYPx = bowlerCreaseYPx - (bowlerCreaseYPx - strikerCreaseYPx) * crossFracOverlay
            GroundAvatarMarker(
                marker = strikerMarker,
                borderColor = Color(0xFF10B981),
                fillColor = Color(0xFF065F46),
                avatarSize = 24.dp,
                centerX = cxPx - pitchWPx * 0.65f,
                centerY = strikerYPx
            )
            GroundAvatarMarker(
                marker = nonStrikerMarker,
                borderColor = Color(0xFF34D399).copy(alpha = 0.85f),
                fillColor = Color(0xFF064E3B),
                avatarSize = 22.dp,
                centerX = cxPx + pitchWPx * 0.65f,
                centerY = nonStrikerYPx
            )

            // Corner legend overlay inside ground view
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF0B0D10).copy(alpha = 0.76f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegendDot(color = Color(0xFF10B981), label = "Batters")
                LegendDot(color = Color(0xFFEF4444), label = "Bowler")
                LegendDot(color = Color(0xFF38BDF8), label = "Fielders")
            }

            // Compact outcome overlay pill on top-right when shot completes
            if (p > 0.56f && (activeOutcome == GroundBallOutcome.FOUR || activeOutcome == GroundBallOutcome.SIX || activeOutcome == GroundBallOutcome.WICKET)) {
                val badgeText = when (activeOutcome) {
                    GroundBallOutcome.FOUR -> "FOUR!"
                    GroundBallOutcome.SIX -> "SIX!"
                    GroundBallOutcome.WICKET -> "WICKET!"
                    else -> ""
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.2.dp, accentColor, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp
                        ),
                        color = accentColor
                    )
                }
            }
        }

        // Quick event chips so users can trigger/preview every animation on demand
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ANIM:",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextMuted
            )
            GroundBallOutcome.entries.forEach { outcome ->
                val selected = activeOutcome == outcome
                val chipColor = Color(outcome.accentHex)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) chipColor.copy(alpha = 0.20f) else SurfaceElevated)
                        .border(
                            1.dp,
                            if (selected) chipColor else BorderSubtle,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable {
                            overrideOutcome = outcome
                            replayTrigger++
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = outcome.chipLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (selected) chipColor else TextSecondary
                    )
                }
            }
        }

        if (venueWeather != null || isWeatherLoading || weatherError != null) {
            VenueWeatherCard(
                weather = venueWeather,
                isLoading = isWeatherLoading,
                error = weatherError
            )
        }
    }
}

@Composable
private fun GroundAvatarMarker(
    marker: GroundPlayerMarker,
    borderColor: Color,
    fillColor: Color,
    avatarSize: Dp,
    centerX: Float,
    centerY: Float
) {
    val density = LocalDensity.current
    val markerWidth = 52.dp
    val halfWidthPx = with(density) { (markerWidth / 2f).toPx() }
    val halfAvatarPx = with(density) { (avatarSize / 2f).toPx() }

    Column(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (centerX - halfWidthPx).roundToInt(),
                    y = (centerY - halfAvatarPx).roundToInt()
                )
            }
            .width(markerWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(fillColor)
                .border(1.4.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!marker.imgUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = marker.imgUrl,
                    contentDescription = marker.shortName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Text(
                            text = marker.initials,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    },
                    error = {
                        Text(
                            text = marker.initials,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                )
            } else {
                Text(
                    text = marker.initials,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0B0D10).copy(alpha = 0.80f))
                .padding(horizontal = 3.dp, vertical = 0.5.dp)
        ) {
            Text(
                text = marker.shortName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 6.8.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 8.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.1.sp),
            color = TextSecondary
        )
    }
}
