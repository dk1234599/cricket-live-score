package com.cricketlivescore.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.MatchFilter
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldBorder
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextSecondary

@Composable
fun FormatFilterRow(
    selectedFilter: MatchFilter,
    counts: Map<MatchFilter, Int>,
    showCounts: Boolean,
    onSelectFilter: (MatchFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MatchFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val count = counts[filter] ?: 0
            val shape = RoundedCornerShape(999.dp)

            val backgroundColor = if (selected) LiveEmeraldContainer else SurfaceElevated
            val borderColor = if (selected) LiveEmeraldBorder else BorderSubtle
            val labelColor = if (selected) LiveEmerald else TextSecondary

            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(backgroundColor)
                    .border(width = 1.dp, color = borderColor, shape = shape)
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    ),
                    color = labelColor
                )
                if (showCounts && count > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) LiveEmerald.copy(alpha = 0.16f)
                                else BorderSubtle.copy(alpha = 0.8f)
                            )
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (selected) LiveEmerald else TextMuted
                        )
                    }
                }
            }
        }
    }
}
