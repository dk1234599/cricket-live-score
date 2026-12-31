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
import androidx.compose.material.icons.rounded.ChevronRight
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
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.teamInitials
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.FormatBlue
import com.cricketlivescore.ui.theme.FormatBlueContainer
import com.cricketlivescore.ui.theme.FormatOdiContainer
import com.cricketlivescore.ui.theme.FormatOdiViolet
import com.cricketlivescore.ui.theme.FormatTestAmber
import com.cricketlivescore.ui.theme.FormatTestContainer
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.ScoreHeroStyle
import com.cricketlivescore.ui.theme.ScoreMetaStyle
import com.cricketlivescore.ui.theme.ScoreWicketStyle
import com.cricketlivescore.ui.theme.StatusUpcomingContainer
import com.cricketlivescore.ui.theme.StatusUpcomingText
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import com.cricketlivescore.ui.theme.TextWicketMuted

@Composable
fun MatchCard(
    match: CricketMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SurfaceElevated)
            .border(width = 1.dp, color = BorderSubtle, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        // Header row: Format pill, lifecycle badge, and date
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FormatBadge(format = match.format, label = match.displayFormatLabel)
                LifecycleBadge(lifecycle = match.lifecycle)
            }

            if (match.date.isNotBlank()) {
                Text(
                    text = match.displayDate,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Team-by-team bold tabular scores
        val teams = if (match.teams.isNotEmpty()) match.teams else emptyList()
        if (teams.isNotEmpty()) {
            teams.forEachIndexed { index, teamName ->
                TeamScoreRow(
                    teamName = teamName,
                    innings = match.inningsForTeam(teamName),
                    isLive = match.lifecycle == MatchLifecycle.LIVE
                )
                if (index < teams.lastIndex) {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            val extraInnings = match.unmatchedInnings()
            if (extraInnings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                extraInnings.forEachIndexed { index, inning ->
                    FallbackInningRow(inning = inning)
                    if (index < extraInnings.lastIndex) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        } else if (match.innings.isNotEmpty()) {
            match.innings.forEachIndexed { index, inning ->
                FallbackInningRow(inning = inning)
                if (index < match.innings.lastIndex) {
                    Spacer(modifier = Modifier.height(12.dp))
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
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Scorecard not started",
                style = ScoreMetaStyle,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
        Spacer(modifier = Modifier.height(12.dp))

        // Footer: status message + subtle venue/detail chevron
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = match.status,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (match.lifecycle == MatchLifecycle.LIVE) {
                            FontWeight.Medium
                        } else {
                            FontWeight.Normal
                        }
                    ),
                    color = when (match.lifecycle) {
                        MatchLifecycle.LIVE -> LiveEmerald
                        MatchLifecycle.RESULT -> TextPrimary
                        MatchLifecycle.UPCOMING -> TextSecondary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (match.venue.isNotBlank() && match.venue != "Venue TBD") {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = match.venue,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "View match details",
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TeamScoreRow(
    teamName: String,
    innings: List<InningScore>,
    isLive: Boolean
) {
    val latestInning = innings.lastOrNull()
    val previousInnings = if (innings.size > 1) innings.dropLast(1) else emptyList()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Team monogram badge (zero network calls)
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(SurfaceElevatedHigh)
                .border(1.dp, BorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = teamInitials(teamName),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                ),
                color = if (latestInning != null) TextPrimary else TextMuted,
                maxLines = 1
            )
        }

        // Team name (and previous innings for multi-innings Tests)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = teamName,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (latestInning != null) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (latestInning != null) TextPrimary else TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (previousInnings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                val prevSummary = previousInnings.joinToString("  •  ") { prev ->
                    "1st: ${prev.formattedScore} (${prev.formattedOvers} ov)"
                }
                Text(
                    text = prevSummary,
                    style = ScoreMetaStyle,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Big, clean, bold tabular score block
        if (latestInning != null) {
            Column(horizontalAlignment = Alignment.End) {
                ScoreHeroText(inning = latestInning, isHero = true)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildInningMeta(latestInning),
                    style = ScoreMetaStyle,
                    color = if (isLive) TextSecondary else TextMuted,
                    maxLines = 1
                )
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Column(horizontalAlignment = Alignment.End) {
            ScoreHeroText(inning = inning, isHero = true)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildInningMeta(inning),
                style = ScoreMetaStyle,
                color = TextMuted
            )
        }
    }
}

@Composable
fun ScoreHeroText(
    inning: InningScore,
    isHero: Boolean,
    modifier: Modifier = Modifier
) {
    val runsStyle = if (isHero) ScoreHeroStyle else ScoreWicketStyle
    val wicketStyle = if (isHero) ScoreWicketStyle else ScoreMetaStyle.copy(fontSize = 14.sp)

    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = runsStyle.fontSize,
                    letterSpacing = runsStyle.letterSpacing
                )
            ) {
                append(inning.runs.toString())
            }
            withStyle(
                SpanStyle(
                    color = TextWicketMuted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = wicketStyle.fontSize,
                    letterSpacing = wicketStyle.letterSpacing
                )
            ) {
                append("/${inning.wickets}")
            }
        },
        style = runsStyle,
        maxLines = 1,
        modifier = modifier
    )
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
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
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
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                    .size(6.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(LiveEmerald)
            )
        }
        Text(
            text = lifecycle.badgeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}
