// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.AppAttribution
import com.cricketlivescore.BuildConfig
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.ui.CricketUiState
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldBorder
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.OledBackground
import com.cricketlivescore.ui.theme.QuotaAmber
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import com.cricketlivescore.utils.MatchShareFormatter

@Composable
fun MoreScreen(
    uiState: CricketUiState,
    onSelectServer: (DataSourceServer) -> Unit,
    onSelectCardTheme: (com.cricketlivescore.ui.theme.OledCardTheme) -> Unit = {},
    onSearchPlayers: (String) -> Unit,
    onPlayerClick: (playerId: String, playerName: String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cardTheme = uiState.selectedCardTheme
    var showLegendsSheet by remember { mutableStateOf(false) }
    val isBusy = uiState.isInitialLoading || uiState.isRefreshing
    val hasApiKey = BuildConfig.CRICKET_API_KEY.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // OLED Dark-Mode Card Theme Selector
        Text(
            text = "OLED CARD THEME",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardTheme.background)
                .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = cardTheme.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Active: ${cardTheme.label} (saved locally)",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = cardTheme.secondaryText
                )
            }

            // Live mini card preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardTheme.background)
                    .border(1.2.dp, cardTheme.accent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "IND vs AUS • LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = cardTheme.secondaryText
                    )
                    Text(
                        text = "IND 276-4 (45.2)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = cardTheme.primaryText
                    )
                }
                Text(
                    text = "SCORECARD",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = cardTheme.accent
                )
            }

            // Curated Presets
            Text(
                text = "PRESETS",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.7.sp),
                color = cardTheme.secondaryText,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            com.cricketlivescore.ui.theme.OledCardTheme.entries.forEach { palette ->
                val selected = palette.id == cardTheme.id
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(if (selected) palette.surfaceHigh else palette.background)
                        .border(
                            width = if (selected) 1.5.dp else 0.9.dp,
                            color = if (selected) palette.accent else palette.subtleBorder,
                            shape = shape
                        )
                        .clickable { onSelectCardTheme(palette) }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(palette.background)
                                .border(2.dp, palette.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryText)
                            )
                        }
                        Column {
                            Text(
                                text = palette.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                ),
                                color = palette.primaryText
                            )
                            Text(
                                text = palette.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = palette.secondaryText
                            )
                        }
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected theme",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Dual-Panel Independent Customizer
            val activeBg = com.cricketlivescore.ui.theme.CardBackgroundOption.fromId(cardTheme.bgOptionId)
            val activeFg = com.cricketlivescore.ui.theme.CardAccentTextOption.fromId(cardTheme.accentOptionId)

            HorizontalDivider(color = cardTheme.subtleBorder, thickness = 0.75.dp)

            Text(
                text = "PANEL 1 • BACKGROUND / CARD COLOR",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.7.sp),
                color = cardTheme.secondaryText,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.cricketlivescore.ui.theme.CardBackgroundOption.entries.forEach { bgOpt ->
                    val selected = bgOpt.id == cardTheme.bgOptionId
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgOpt.background)
                            .border(
                                width = if (selected) 1.8.dp else 1.dp,
                                color = if (selected) cardTheme.accent else bgOpt.subtleBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onSelectCardTheme(com.cricketlivescore.ui.theme.OledCardTheme.custom(bgOpt, activeFg))
                            }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(bgOpt.background)
                                .border(1.2.dp, if (selected) cardTheme.accent else bgOpt.subtleBorder, CircleShape)
                        )
                        Text(
                            text = bgOpt.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (selected) cardTheme.accent else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = "PANEL 2 • TEXT / ACCENT COLOR",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.7.sp),
                color = cardTheme.secondaryText,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.cricketlivescore.ui.theme.CardAccentTextOption.entries.forEach { fgOpt ->
                    val selected = fgOpt.id == cardTheme.accentOptionId
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardTheme.surfaceHigh)
                            .border(
                                width = if (selected) 1.8.dp else 1.dp,
                                color = if (selected) fgOpt.accent else cardTheme.subtleBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onSelectCardTheme(com.cricketlivescore.ui.theme.OledCardTheme.custom(activeBg, fgOpt))
                            }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(fgOpt.accent)
                        )
                        Text(
                            text = fgOpt.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (selected) fgOpt.accent else cardTheme.secondaryText,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Server / Source Selector
        Text(
            text = "DATA SOURCE SERVER",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceElevated)
                .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = LiveEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = uiState.activeSourceLabel?.let { active ->
                        if (uiState.dataFromCache) "Active: $active (cached)" else "Active: $active"
                    } ?: "Choose match endpoint",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = TextSecondary
                )
            }

            DataSourceServer.entries.forEach { server ->
                val selected = server == uiState.selectedServer
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(if (selected) LiveEmeraldContainer else SurfaceElevatedHigh.copy(alpha = 0.5f))
                        .border(
                            width = 1.dp,
                            color = if (selected) LiveEmeraldBorder else BorderSubtle,
                            shape = shape
                        )
                        .clickable { onSelectServer(server) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = server.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) LiveEmerald else TextPrimary
                        )
                        Text(
                            text = server.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected server",
                            tint = LiveEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, BorderSubtle, CircleShape)
                        )
                    }
                }
            }
        }

        // API Quota & Sync Status Card
        Text(
            text = "API & REFRESH",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceElevated)
                .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DataUsage,
                    contentDescription = null,
                    tint = LiveEmerald,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "CricketData.org Quota Status",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val quota = uiState.quota
            if (quota != null) {
                val barColor = if (quota.usageFraction >= 0.85f) QuotaAmber else LiveEmerald
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${quota.hitsToday} / ${quota.hitsLimit}",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = TextPrimary
                    )
                    Text(
                        text = "${quota.remaining} calls left today",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = barColor
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { quota.usageFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = barColor,
                    trackColor = SurfaceElevatedHigh,
                    strokeCap = StrokeCap.Round
                )
            } else {
                Text(
                    text = "Free tier: 100 hits/day. Refresh once to display live quota stats returned by CricAPI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = BorderSubtle, thickness = 0.75.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Last updated",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Text(
                    text = uiState.lastUpdatedLabel ?: "Not yet synced",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active key",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                val keySourceColor = when (uiState.activeKeySource) {
                    com.cricketlivescore.data.model.ActiveApiSource.RSS_FALLBACK -> QuotaAmber
                    else -> LiveEmerald
                }
                Text(
                    text = uiState.activeKeySource.label,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = keySourceColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Build API keys",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                val hasBackupKey = BuildConfig.CRICKET_API_KEY_BACKUP.isNotBlank()
                val keysLabel = when {
                    hasApiKey && hasBackupKey -> "Primary + Backup"
                    hasApiKey -> "Primary only"
                    hasBackupKey -> "Backup only"
                    else -> "Missing (RSS fallback)"
                }
                Text(
                    text = keysLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = if (hasApiKey || hasBackupKey) LiveEmerald else QuotaAmber
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Offline archive",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Text(
                    text = "${uiState.archivedMatchCount} matches • ${uiState.archivedScorecardCount} scorecards",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = cardTheme.accent
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onRefresh,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LiveEmerald,
                    contentColor = OledBackground,
                    disabledContainerColor = SurfaceElevatedHigh,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = LiveEmerald
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (isBusy) "Refreshing…" else "Manual Refresh Now",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Cached 3 min locally (0 hits on tab switches). Auto-switches Primary → Backup → ESPNcricinfo live RSS. Widget refresh uses free RSS.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Stats & Player Search Hub
        com.cricketlivescore.ui.components.StatsHubSection(
            searchResults = uiState.playerSearchResults,
            isSearching = uiState.isSearchingPlayers,
            searchError = uiState.playerSearchError,
            hasSearched = uiState.hasSearchedPlayers,
            onSearch = onSearchPlayers,
            onPlayerClick = onPlayerClick
        )

        // Home Screen Widget quick pin
        OutlinedButtonWithPin(
            onClick = {
                com.cricketlivescore.widget.CricketAppWidgetProvider.requestPinWidget(context)
            }
        )

        // Share App card button
        ShareAppCardButton(
            onClick = {
                MatchShareFormatter.shareText(
                    context = context,
                    text = MatchShareFormatter.formatAppShareText(),
                    chooserTitle = "Share Cricket Live"
                )
            }
        )

        // Theme & Privacy Info
        Text(
            text = "ABOUT",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
            color = TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardTheme.background)
                .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            MoreInfoRow(
                icon = Icons.Rounded.Info,
                title = "App",
                value = "Cricket Live (by ${AppAttribution.TAG})"
            )
            HorizontalDivider(color = cardTheme.subtleBorder, thickness = 0.75.dp)
            MoreInfoRow(
                icon = Icons.Rounded.DarkMode,
                title = "Theme",
                value = "OLED • ${cardTheme.label}"
            )
            HorizontalDivider(color = cardTheme.subtleBorder, thickness = 0.75.dp)
            MoreInfoRow(
                icon = Icons.Rounded.Shield,
                title = "Privacy",
                value = "Zero ads • Zero analytics • Optional Overlay for Pin"
            )
            HorizontalDivider(color = cardTheme.subtleBorder, thickness = 0.75.dp)
            MoreInfoRow(
                icon = Icons.Rounded.Key,
                title = "Data Sources",
                value = "CricAPI v1 • Open-Meteo Weather • Google News, ESPNcricinfo & BBC Sport RSS"
            )
            HorizontalDivider(color = cardTheme.subtleBorder, thickness = 0.75.dp)
            MoreInfoRow(
                icon = Icons.Rounded.Info,
                title = "Version",
                value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${AppAttribution.TAG}"
            )
        }

        // Legends / Icon Guide button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardTheme.background)
                .border(1.dp, cardTheme.accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .clickable { showLegendsSheet = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(cardTheme.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = cardTheme.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Legends / Icon Guide",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cardTheme.primaryText
                )
                Text(
                    text = "Caps, ducks, C/VC, skills, formats & match-break badges",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = cardTheme.secondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        val creditGradient = androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(
                androidx.compose.ui.graphics.Color(0xFFFF7E5F), // Saffron/Coral
                androidx.compose.ui.graphics.Color(0xFF2EE59D), // Emerald
                androidx.compose.ui.graphics.Color(0xFF38BDF8), // Cyan
                androidx.compose.ui.graphics.Color(0xFFA78BFA)  // Violet
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = AppAttribution.CREDIT_LINE,
                style = androidx.compose.ui.text.TextStyle(
                    brush = creditGradient,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    letterSpacing = 0.3.sp
                ),
                textAlign = TextAlign.Center
            )
        }
    }

    if (showLegendsSheet) {
        com.cricketlivescore.ui.components.LegendsSheet(
            onDismiss = { showLegendsSheet = false }
        )
    }
}

@Composable
private fun ShareAppCardButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(21.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Share App",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = "Send Cricket Live to friends (${AppAttribution.HANDLE})",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun OutlinedButtonWithPin(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LiveEmeraldContainer)
            .border(1.dp, LiveEmeraldBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Rounded.Widgets,
            contentDescription = null,
            tint = LiveEmerald,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Pin to Home Screen",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = LiveEmerald
            )
            Text(
                text = "Add the dark OLED live score widget to your launcher",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun MoreInfoRow(
    icon: ImageVector,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
