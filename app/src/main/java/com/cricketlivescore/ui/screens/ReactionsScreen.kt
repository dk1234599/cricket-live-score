package com.cricketlivescore.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.model.ReactionItem
import com.cricketlivescore.data.model.ReactionPlatform
import com.cricketlivescore.ui.CricketUiState
import com.cricketlivescore.ui.components.EmptyStateView
import com.cricketlivescore.ui.components.ErrorStateView
import com.cricketlivescore.ui.components.LoadingSkeletonList
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldBorder
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.OledBackground
import com.cricketlivescore.ui.theme.QuotaAmber
import com.cricketlivescore.ui.theme.QuotaAmberBorder
import com.cricketlivescore.ui.theme.QuotaAmberContainer
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactionsScreen(
    uiState: CricketUiState,
    onRefreshReactions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pullState = rememberPullToRefreshState()
    var selectedPlatform by remember { mutableStateOf<ReactionPlatform?>(null) }

    val openExternal: (String) -> Unit = { url ->
        if (url.startsWith("https://") || url.startsWith("http://")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    val filteredItems = remember(uiState.reactionItems, selectedPlatform) {
        if (selectedPlatform == null) uiState.reactionItems
        else uiState.reactionItems.filter { it.platform == selectedPlatform }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBackground)
    ) {
        // Platform deep-link & filter strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformFilterChip(
                label = "All",
                selected = selectedPlatform == null,
                accentColor = LiveEmerald,
                onClick = { selectedPlatform = null }
            )
            ReactionPlatform.entries.forEach { platform ->
                val visual = platformVisual(platform)
                PlatformFilterChip(
                    label = platform.label,
                    selected = selectedPlatform == platform,
                    accentColor = visual.accent,
                    onClick = { selectedPlatform = if (selectedPlatform == platform) null else platform }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.isReactionsRefreshing,
            onRefresh = onRefreshReactions,
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = uiState.isReactionsRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = SurfaceElevated,
                    color = LiveEmerald
                )
            }
        ) {
            when {
                uiState.isReactionsLoading -> LoadingSkeletonList()

                uiState.reactionsError != null && !uiState.hasReactionsData -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PlatformShortcutsCard(onOpenUrl = openExternal)
                        ErrorStateView(
                            error = ApiError.NetworkError(uiState.reactionsError),
                            onRetry = onRefreshReactions
                        )
                    }
                }

                filteredItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PlatformShortcutsCard(onOpenUrl = openExternal)
                        EmptyStateView(
                            title = if (selectedPlatform != null) {
                                "No ${selectedPlatform!!.label} Buzz Right Now"
                            } else {
                                "No Viral Reactions Found"
                            },
                            subtitle = "Use the official platform shortcuts above or pull down to refresh.",
                            actionLabel = "Refresh",
                            onAction = onRefreshReactions,
                            showRefreshIcon = true
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "platform_shortcuts") {
                            PlatformShortcutsCard(onOpenUrl = openExternal)
                        }

                        if (uiState.reactionsFailedPlatforms.isNotEmpty()) {
                            item(key = "partial_reactions_warn") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(QuotaAmberContainer)
                                        .border(1.dp, QuotaAmberBorder, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = QuotaAmber, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Some feeds unavailable (${uiState.reactionsFailedPlatforms.joinToString { it.label }}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        items(items = filteredItems, key = { it.id }) { item ->
                            ReactionCard(
                                item = item,
                                nowMillis = uiState.referenceTimeMillis,
                                onClick = { openExternal(item.link) }
                            )
                        }

                        item(key = "reactions_footer") {
                            Text(
                                text = "Public RSS buzz • Direct links to official platforms • Ad-free",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformShortcutsCard(onOpenUrl: (String) -> Unit) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardTheme.background)
            .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "EXPLORE OFFICIAL CHANNELS",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.8.sp),
            color = TextMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReactionPlatform.entries.forEach { platform ->
                val visual = platformVisual(platform)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(visual.container)
                        .border(1.dp, visual.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { onOpenUrl(platform.deepLinkUrl) }
                        .padding(vertical = 9.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = platform.label,
                        tint = visual.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (platform == ReactionPlatform.HOTSTAR) "Hotstar" else platform.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactionCard(
    item: ReactionItem,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    val visual = platformVisual(item.platform)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardTheme.background)
            .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(visual.container)
                    .border(0.8.dp, visual.accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.accent,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = item.platform.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = visual.accent
                )
            }

            Text(
                text = item.relativeTimeLabel(nowMillis),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(visual.container)
                    .border(1.dp, visual.accent.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = item.publisherName,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Open on ${item.platform.label}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 0.2.sp),
                    color = visual.accent
                )
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = visual.accent, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun PlatformFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accentColor.copy(alpha = 0.16f) else SurfaceElevated)
            .border(
                width = 1.dp,
                color = if (selected) accentColor.copy(alpha = 0.65f) else BorderSubtle,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accentColor else TextSecondary,
            maxLines = 1
        )
    }
}

private data class PlatformVisual(
    val icon: ImageVector,
    val accent: Color,
    val container: Color
)

private fun platformVisual(platform: ReactionPlatform): PlatformVisual = when (platform) {
    ReactionPlatform.YOUTUBE -> PlatformVisual(
        icon = Icons.Rounded.PlayCircle,
        accent = Color(0xFFFF5A5F),
        container = Color(0xFF2E1416)
    )
    ReactionPlatform.INSTAGRAM -> PlatformVisual(
        icon = Icons.Rounded.PhotoCamera,
        accent = Color(0xFFF472B6),
        container = Color(0xFF2D1625)
    )
    ReactionPlatform.X -> PlatformVisual(
        icon = Icons.Rounded.AlternateEmail,
        accent = Color(0xFFE2E8F0),
        container = Color(0xFF1E242E)
    )
    ReactionPlatform.HOTSTAR -> PlatformVisual(
        icon = Icons.Rounded.LiveTv,
        accent = Color(0xFF38BDF8),
        container = Color(0xFF0E263B)
    )
}
