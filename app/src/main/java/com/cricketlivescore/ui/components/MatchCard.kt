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
import com.cricketlivescore.ui.theme.WomenPinkContainer
import com.cricketlivescore.ui.theme.teamBadgeAccent

/**
 * Cricbuzz-inspired OLED dark preview card used in both the Home carousel and vertical match lists.
 */
@Composable
fun MatchCard(
    match: CricketMatch,
    onOpenDetail: (DetailTab) -> Unit,
    modifier: Modifier = Modifier,
    isCarousel: Boolean = false
) {
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SurfaceElevated)
            .border(width = 1.dp, color = BorderSubtle, shape = shape)
            .clickable { onOpenDetail(DetailTab.SCORECARD) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top header: Match number/name • Series + category icon badge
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
                    if (match.isWomen) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(WomenPinkContainer)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "W",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = WomenPink
                            )
                        }
                    }
                    FormatBallIcon(
                        iconType = match.formatIconType,
                        isLive = match.lifecycle == MatchLifecycle.LIVE,
                        size = 24.dp
                    )
                    if (match.lifecycle == MatchLifecycle.LIVE) {
                        LifecycleBadge(lifecycle = match.lifecycle)
                    } else {
                        FormatBadge(format = match.format, label = match.displayFormatLabel)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Two clean tabular team rows
            val teams = match.teams
            if (teams.isNotEmpty()) {
                teams.take(2).forEachIndexed { index, teamName ->
                    TeamTabularRow(
                        teamCode = match.shortCodeForTeam(teamName),
                        innings = match.inningsForTeam(teamName),
                        isLive = match.lifecycle == MatchLifecycle.LIVE
                    )
                    if (index == 0 && teams.size >= 2) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                // Fallback only if API returned unmatched innings labels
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

            // Highlighted status / result text
            val statusColor = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmerald
                MatchLifecycle.RESULT -> ResultTeal
                MatchLifecycle.UPCOMING -> TextSecondary
            }

            Text(
                text = match.status,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (match.lifecycle == MatchLifecycle.LIVE) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Medium
                    },
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                ),
                color = statusColor,
                maxLines = if (isCarousel) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Subtle footer divider + right-aligned action links (SCORECARD / INFO)
        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.75f), thickness = 0.75.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceElevatedHigh.copy(alpha = 0.35f))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val leftMeta = when {
                match.lifecycle == MatchLifecycle.LIVE -> match.displayFormatLabel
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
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
    teamCode: String,
    innings: List<InningScore>,
    isLive: Boolean
) {
    val latestInning = innings.lastOrNull()
    val previousInning = if (innings.size > 1) innings[innings.lastIndex - 1] else null
    val accent = teamBadgeAccent(teamCode)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Crisp circular team badge
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = teamCode.take(4),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (teamCode.length >= 4) 7.5.sp else 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.2).sp
                ),
                color = accent.copy(alpha = 0.95f),
                maxLines = 1
            )
        }

        // Short team code (IND, AUS, ADS, MLS...)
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

        // Big bold tabular score + overs right-aligned (e.g., 167-5 (20))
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
