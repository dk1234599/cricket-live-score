package com.cricketlivescore.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.FormatBlue
import com.cricketlivescore.ui.theme.FormatBlueContainer
import com.cricketlivescore.ui.theme.FormatOdiContainer
import com.cricketlivescore.ui.theme.FormatOdiViolet
import com.cricketlivescore.ui.theme.FormatTestAmber
import com.cricketlivescore.ui.theme.FormatTestContainer
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.MenBlue
import com.cricketlivescore.ui.theme.MenBlueBorder
import com.cricketlivescore.ui.theme.MenBlueContainer
import com.cricketlivescore.ui.theme.ResultTeal
import com.cricketlivescore.ui.theme.ScoreCardOversStyle
import com.cricketlivescore.ui.theme.ScoreHeroStyle
import com.cricketlivescore.ui.theme.ScoreMetaStyle
import com.cricketlivescore.ui.theme.StatusUpcomingContainer
import com.cricketlivescore.ui.theme.StatusUpcomingText
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import com.cricketlivescore.ui.theme.TextWicketMuted
import com.cricketlivescore.ui.theme.WomenPink
import com.cricketlivescore.ui.theme.WomenPinkBorder
import com.cricketlivescore.ui.theme.WomenPinkContainer

/**
 * Cricbuzz-inspired OLED dark preview card featuring:
 * - High-contrast Gender Badge ("W" pink / "M" sky blue)
 * - Continuously alternating animated category/format icon (Globe/Home/Trophy ↔ cricket ball/bat)
 * - Crisp circular Country Flags for international teams (monogram fallback for leagues/domestic)
 * - Optional Pin Live Score overlay button on LIVE matches
 */
@Composable
fun MatchCard(
    match: CricketMatch,
    onOpenDetail: (DetailTab) -> Unit,
    modifier: Modifier = Modifier,
    isCarousel: Boolean = false,
    onPinLiveScore: ((CricketMatch) -> Unit)? = null
) {
    val shape = RoundedCornerShape(18.dp)
    val isLive = match.lifecycle == MatchLifecycle.LIVE
    val isInternational = match.category == MatchCategory.INTERNATIONAL
    val isLeague = match.category == MatchCategory.LEAGUE

    val cardBackgroundBrush = when {
        isCarousel -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = if (isInternational) {
                listOf(Color(0xFF0E262E), Color(0xFF121D28), Color(0xFF171A24))
            } else {
                listOf(Color(0xFF102422), Color(0xFF131D24), Color(0xFF161A22))
            }
        )
        isInternational -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(Color(0xFF131E29), SurfaceElevated, SurfaceElevated)
        )
        else -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(SurfaceElevated, SurfaceElevated)
        )
    }

    val cardBorderBrush = when {
        isCarousel -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = if (isInternational) {
                listOf(Color(0xFF38BDF8).copy(alpha = 0.65f), Color(0xFF2EE59D).copy(alpha = 0.50f), Color(0xFFF2BE6B).copy(alpha = 0.45f))
            } else {
                listOf(Color(0xFF2EE59D).copy(alpha = 0.65f), Color(0xFF38BDF8).copy(alpha = 0.45f))
            }
        )
        isInternational -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.48f), Color(0xFFF2BE6B).copy(alpha = 0.34f), BorderSubtle)
        )
        isLeague -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(FormatTestAmber.copy(alpha = 0.28f), BorderSubtle)
        )
        else -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(BorderSubtle, BorderSubtle)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBackgroundBrush)
            .border(width = if (isCarousel) 1.3.dp else 1.dp, brush = cardBorderBrush, shape = shape)
            .clickable { onOpenDetail(DetailTab.SCORECARD) }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle radial glow behind top header for Featured or International matches
            if (isCarousel || isInternational) {
                val glowTint = if (isInternational) Color(0xFF38BDF8).copy(alpha = 0.14f) else LiveEmerald.copy(alpha = 0.12f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                colors = listOf(glowTint, Color.Transparent),
                                center = androidx.compose.ui.geometry.Offset(120f, 0f),
                                radius = 420f
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
            // Top header: Match number/name • Series + W/M badge + alternating icon + LIVE/format pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = match.cardHeaderLine,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GenderBadge(isWomen = match.isWomen)
                    FormatBallIcon(
                        iconType = match.formatIconType,
                        category = match.category,
                        isLive = isLive,
                        size = 24.dp,
                        staggerKey = match.id
                    )
                    if (isLive) {
                        LifecycleBadge(lifecycle = match.lifecycle)
                    } else {
                        FormatBadge(format = match.format, label = match.displayFormatLabel)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Two clean tabular team rows with crisp circular Country Flags
            val teams = match.teams
            if (teams.isNotEmpty()) {
                teams.take(2).forEachIndexed { index, teamName ->
                    TeamTabularRow(
                        teamName = teamName,
                        teamCode = match.shortCodeForTeam(teamName),
                        innings = match.inningsForTeam(teamName),
                        isLive = isLive
                    )
                    if (index == 0 && teams.size >= 2) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                if (teams.all { match.inningsForTeam(it).isEmpty() } && match.innings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    match.innings.take(2).forEachIndexed { index, inning ->
                        FallbackInningRow(inning = inning)
                        if (index == 0 && match.innings.size >= 2) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            } else if (match.innings.isNotEmpty()) {
                match.innings.take(2).forEachIndexed { index, inning ->
                    FallbackInningRow(inning = inning)
                    if (index == 0 && match.innings.size >= 2) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            } else {
                Text(
                    text = match.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val statusColor = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmerald
                MatchLifecycle.RESULT -> ResultTeal
                MatchLifecycle.UPCOMING -> TextSecondary
            }

            Text(
                text = match.status,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                ),
                color = statusColor,
                maxLines = if (isCarousel) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            }
        }

        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.75f), thickness = 0.75.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceElevatedHigh.copy(alpha = 0.35f))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val leftMeta = when {
                    isLive -> match.displayFormatLabel
                    match.date.isNotBlank() -> match.displayDate
                    else -> match.displayFormatLabel
                }
                Text(
                    text = leftMeta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = TextMuted,
                    maxLines = 1
                )

                if (isLive && onPinLiveScore != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(LiveEmeraldContainer)
                            .clickable { onPinLiveScore(match) }
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pin live score",
                            tint = LiveEmerald,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "PIN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LiveEmerald
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CardActionLink(
                    label = "SCORECARD",
                    onClick = { onOpenDetail(DetailTab.SCORECARD) }
                )
                CardActionLink(
                    label = "INFO",
                    onClick = { onOpenDetail(DetailTab.INFO) }
                )
            }
        }
    }
}

/**
 * High-contrast gender badge:
 * - Women ("W"): vibrant Pink (#FF79B0 on #3A1024 with #E91E63 border)
 * - Men ("M"): clean Sky/Electric Blue (#38BDF8 on #0C2D48 with #1D5A8A border)
 */
@Composable
fun GenderBadge(
    isWomen: Boolean,
    modifier: Modifier = Modifier,
    fullLabel: Boolean = false
) {
    val bg = if (isWomen) WomenPinkContainer else MenBlueContainer
    val border = if (isWomen) WomenPinkBorder.copy(alpha = 0.7f) else MenBlueBorder
    val fg = if (isWomen) WomenPink else MenBlue
    val label = if (fullLabel) {
        if (isWomen) "WOMEN" else "MEN"
    } else {
        if (isWomen) "W" else "M"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(width = 0.8.dp, color = border, shape = RoundedCornerShape(5.dp))
            .padding(horizontal = if (fullLabel) 7.dp else 6.dp, vertical = 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.3.sp
            ),
            color = fg
        )
    }
}

@Composable
private fun CardActionLink(
    label: String,
    onClick: () -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        ),
        color = TextSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun TeamTabularRow(
    teamName: String,
    teamCode: String,
    innings: List<InningScore>,
    isLive: Boolean
) {
    val latestInning = innings.lastOrNull()
    val previousInning = if (innings.size > 1) innings[innings.lastIndex - 1] else null

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TeamFlagBadge(
            teamName = teamName,
            teamCode = teamCode,
            size = 30.dp
        )

        Text(
            text = teamCode,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (latestInning != null) FontWeight.Bold else FontWeight.SemiBold,
                letterSpacing = 0.3.sp
            ),
            color = if (latestInning != null) TextPrimary else TextSecondary,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )

        if (latestInning != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (previousInning != null) {
                    Text(
                        text = "${previousInning.runs} &",
                        style = ScoreCardOversStyle.copy(fontSize = 14.sp),
                        color = TextWicketMuted,
                        maxLines = 1
                    )
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = ScoreHeroStyle.fontSize,
                                letterSpacing = ScoreHeroStyle.letterSpacing
                            )
                        ) {
                            append(latestInning.runs.toString())
                        }
                        withStyle(
                            SpanStyle(
                                color = TextWicketMuted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp
                            )
                        ) {
                            append("-${latestInning.wickets}")
                        }
                    },
                    style = ScoreHeroStyle,
                    maxLines = 1
                )
                if (latestInning.overs > 0.0) {
                    Text(
                        text = "(${latestInning.formattedOvers})",
                        style = ScoreCardOversStyle,
                        color = if (isLive) TextSecondary else TextMuted,
                        maxLines = 1
                    )
                }
            }
        } else {
            Text(
                text = "Yet to bat",
                style = ScoreMetaStyle,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun FallbackInningRow(inning: InningScore) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = inning.cleanInningTitle,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = inning.formattedHyphenScore,
                style = ScoreHeroStyle,
                color = TextPrimary,
                maxLines = 1
            )
            if (inning.overs > 0.0) {
                Text(
                    text = "(${inning.formattedOvers})",
                    style = ScoreCardOversStyle,
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CategoryIconBadge(
    category: MatchCategory,
    modifier: Modifier = Modifier
) {
    val (icon, contentDesc, tint) = when (category) {
        MatchCategory.INTERNATIONAL -> Triple(Icons.Rounded.Public, "International", FormatBlue)
        MatchCategory.DOMESTIC -> Triple(Icons.Rounded.Home, "Domestic", TextSecondary)
        MatchCategory.LEAGUE -> Triple(Icons.Rounded.EmojiEvents, "League", FormatTestAmber)
    }

    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(SurfaceElevatedHigh)
            .border(1.dp, BorderSubtle, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
    }
}

fun buildInningMeta(inning: InningScore): String {
    val oversText = "${inning.formattedOvers} ov"
    val rr = inning.formattedRunRate
    return if (rr != null) "$oversText  •  RR $rr" else oversText
}

@Composable
fun FormatBadge(
    format: MatchFormat,
    label: String,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (format) {
        MatchFormat.TEST -> FormatTestContainer to FormatTestAmber
        MatchFormat.ODI -> FormatOdiContainer to FormatOdiViolet
        MatchFormat.T20I -> FormatBlueContainer to FormatBlue
        MatchFormat.OTHER -> SurfaceElevatedHigh to TextSecondary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = fg
        )
    }
}

@Composable
fun LifecycleBadge(
    lifecycle: MatchLifecycle,
    modifier: Modifier = Modifier
) {
    val bg: Color
    val fg: Color
    when (lifecycle) {
        MatchLifecycle.LIVE -> {
            bg = LiveEmeraldContainer
            fg = LiveEmerald
        }
        MatchLifecycle.UPCOMING -> {
            bg = StatusUpcomingContainer
            fg = StatusUpcomingText
        }
        MatchLifecycle.RESULT -> {
            bg = SurfaceElevatedHigh
            fg = TextSecondary
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (lifecycle == MatchLifecycle.LIVE) {
            val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0.25f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "live_dot_alpha"
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(LiveEmerald)
            )
        }
        Text(
            text = lifecycle.badgeLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = fg
        )
    }
}
