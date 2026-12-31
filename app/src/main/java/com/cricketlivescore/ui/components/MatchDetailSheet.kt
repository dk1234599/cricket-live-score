package com.cricketlivescore.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldBorder
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.ResultTeal
import com.cricketlivescore.ui.theme.ResultTealContainer
import com.cricketlivescore.ui.theme.ScoreDetailHeroStyle
import com.cricketlivescore.ui.theme.ScoreMetaStyle
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.SurfaceSheet
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import com.cricketlivescore.ui.theme.TextWicketMuted
import com.cricketlivescore.ui.theme.WomenPink
import com.cricketlivescore.ui.theme.WomenPinkContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailSheet(
    match: CricketMatch,
    selectedTab: DetailTab,
    onSelectTab: (DetailTab) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceSheet,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BorderSubtle)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 32.dp)
        ) {
            // Badges
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryIconBadge(category = match.category)
                FormatBadge(format = match.format, label = match.displayFormatLabel)
                LifecycleBadge(lifecycle = match.lifecycle)
                if (match.isWomen) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(WomenPinkContainer)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "WOMEN",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = WomenPink
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = match.displayTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Scorecard | Info segmented tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DetailTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) SurfaceElevatedHigh else SurfaceElevated)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.7.sp
                            ),
                            color = if (selected) LiveEmerald else TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Full status banner
            val statusBg = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmeraldContainer
                MatchLifecycle.RESULT -> ResultTealContainer
                MatchLifecycle.UPCOMING -> SurfaceElevated
            }
            val statusBorder = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmeraldBorder
                MatchLifecycle.RESULT -> ResultTeal.copy(alpha = 0.35f)
                MatchLifecycle.UPCOMING -> BorderSubtle
            }
            val statusColor = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmerald
                MatchLifecycle.RESULT -> ResultTeal
                MatchLifecycle.UPCOMING -> TextPrimary
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusBg)
                    .border(1.dp, statusBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Text(
                    text = match.status,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = statusColor
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (selectedTab) {
                DetailTab.SCORECARD -> {
                    Text(
                        text = "INNINGS SCORES",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (match.innings.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No innings scores recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            match.innings.forEach { inning ->
                                DetailInningCard(inning = inning)
                            }
                        }
                    }
                }

                DetailTab.INFO -> {
                    Text(
                        text = "MATCH INFO",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        DetailInfoRow(
                            icon = Icons.Rounded.SportsCricket,
                            label = "Format",
                            value = buildString {
                                append(match.displayFormatLabel)
                                if (match.isWomen) append(" • Women")
                            }
                        )
                        DetailInfoDivider()
                        DetailInfoRow(
                            icon = Icons.Rounded.Category,
                            label = "Category",
                            value = match.category.label
                        )
                        DetailInfoDivider()
                        DetailInfoRow(
                            icon = Icons.Rounded.LocationOn,
                            label = "Venue",
                            value = match.venue
                        )
                        DetailInfoDivider()
                        DetailInfoRow(
                            icon = Icons.Rounded.CalendarToday,
                            label = "Date",
                            value = if (match.date.isNotBlank() && match.displayDate != match.date) {
                                "${match.displayDate} (${match.date})"
                            } else {
                                match.displayDate
                            }
                        )
                        if (!match.seriesName.isNullOrBlank()) {
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.Info,
                                label = "Series",
                                value = match.seriesName
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Manual refresh only • Conserves free 100 calls/day quota.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun DetailInfoDivider() {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun DetailInningCard(inning: InningScore) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = inning.cleanInningTitle,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildInningMeta(inning),
                style = ScoreMetaStyle,
                color = TextSecondary
            )
        }

        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = ScoreDetailHeroStyle.fontSize,
                        letterSpacing = ScoreDetailHeroStyle.letterSpacing
                    )
                ) {
                    append(inning.runs.toString())
                }
                withStyle(
                    SpanStyle(
                        color = TextWicketMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.4).sp
                    )
                ) {
                    append("-${inning.wickets}")
                }
            },
            style = ScoreDetailHeroStyle,
            maxLines = 1
        )
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = TextPrimary
            )
        }
    }
}
