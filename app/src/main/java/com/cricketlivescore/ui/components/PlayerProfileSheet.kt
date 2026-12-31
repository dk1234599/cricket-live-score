package com.cricketlivescore.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.PlayerProfile
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.FormatBlue
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.SurfaceSheet
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerProfileSheet(
    playerName: String,
    profile: PlayerProfile?,
    isLoading: Boolean,
    error: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val encodedName = remember(playerName) {
        runCatching { URLEncoder.encode("$playerName cricket stats", "UTF-8") }.getOrDefault(playerName)
    }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (profile?.country?.isNotBlank() == true) {
                    TeamFlagBadge(
                        teamName = profile.country,
                        teamCode = profile.country.take(3).uppercase(),
                        size = 40.dp
                    )
                }
                Column {
                    Text(
                        text = profile?.name ?: playerName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    val subtitle = listOfNotNull(
                        profile?.country?.takeIf { it.isNotBlank() },
                        profile?.role?.takeIf { it.isNotBlank() }
                    ).joinToString("  •  ")
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceElevated)
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = LiveEmerald
                        )
                    }
                }

                profile != null -> {
                    val bioRows = buildList {
                        if (profile.battingStyle.isNotBlank()) add("Batting" to profile.battingStyle)
                        if (profile.bowlingStyle.isNotBlank()) add("Bowling" to profile.bowlingStyle)
                        if (profile.dateOfBirth.isNotBlank()) add("Born" to profile.dateOfBirth)
                        if (profile.placeOfBirth.isNotBlank()) add("Birthplace" to profile.placeOfBirth)
                    }
                    if (bioRows.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            bioRows.forEachIndexed { idx, (label, value) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    Text(
                                        value,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = TextPrimary
                                    )
                                }
                                if (idx < bioRows.lastIndex) {
                                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), thickness = 0.6.dp)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    if (profile.formatStats.isNotEmpty()) {
                        Text(
                            text = "CAREER STATS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SurfaceElevatedHigh.copy(alpha = 0.7f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("FMT", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted, modifier = Modifier.weight(1f))
                                MiniStatCell("M", isHeader = true)
                                MiniStatCell("R", isHeader = true)
                                MiniStatCell("AVG", isHeader = true)
                                MiniStatCell("SR", isHeader = true)
                                MiniStatCell("W", isHeader = true)
                                MiniStatCell("ECO", isHeader = true)
                            }
                            profile.formatStats.forEachIndexed { idx, fs ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        fs.formatLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = LiveEmerald,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiniStatCell(fs.matches)
                                    MiniStatCell(fs.runs)
                                    MiniStatCell(fs.average)
                                    MiniStatCell(fs.strikeRate)
                                    MiniStatCell(fs.wickets)
                                    MiniStatCell(fs.economy)
                                }
                                if (idx < profile.formatStats.lastIndex) {
                                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), thickness = 0.6.dp)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Career stat breakdown isn't available from CricAPI for this player. View full records below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                error != null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val url = "https://www.google.com/search?q=espncricinfo+$encodedName"
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    border = BorderStroke(1.dp, BorderStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("ESPNcricinfo", color = FormatBlue, style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.size(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = FormatBlue, modifier = Modifier.size(13.dp))
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val url = "https://www.google.com/search?q=$encodedName"
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    border = BorderStroke(1.dp, BorderStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Google Stats", color = LiveEmerald, style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.size(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
private fun MiniStatCell(value: String, isHeader: Boolean = false) {
    Text(
        text = value,
        style = if (isHeader) {
            MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp)
        } else {
            MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum"
            )
        },
        color = if (isHeader) TextMuted else TextPrimary,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.size(width = 40.dp, height = 16.dp)
    )
}
