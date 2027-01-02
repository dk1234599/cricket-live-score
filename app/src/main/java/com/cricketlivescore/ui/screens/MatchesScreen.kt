// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.ui.CricketUiState
import com.cricketlivescore.ui.components.CategoryFilterRow
import com.cricketlivescore.ui.components.EmptyStateView
import com.cricketlivescore.ui.components.ErrorBanner
import com.cricketlivescore.ui.components.ErrorStateView
import com.cricketlivescore.ui.components.LoadingSkeletonList
import com.cricketlivescore.ui.components.MatchCard
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.OledBackground
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary

private val LiveTabActiveBg = Color(0xFF23272F)
private val LiveTabActiveBorder = Color(0xFF3A414E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(
    uiState: CricketUiState,
    onSelectTab: (MatchesTab) -> Unit,
    onSelectCategoryFilter: (MatchCategoryFilter) -> Unit,
    onRefresh: () -> Unit,
    onOpenMatch: (CricketMatch, DetailTab) -> Unit,
    onPinLiveScore: (CricketMatch) -> Unit,
    onLoadMoreMatches: () -> Unit = {},
    onDismissFallbackNotice: () -> Unit = {},
    onDismissMatchMoment: (String) -> Unit = {},
    onDismissErrorBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pullState = rememberPullToRefreshState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBackground)
    ) {
        // Top sub-tabs: Live | Recent | Scheduled
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MatchesTab.entries.forEach { tab ->
                val selected = tab == uiState.selectedMatchesTab
                val isLiveSelected = selected && tab == MatchesTab.LIVE
                val count = uiState.countsByMatchesTab[tab] ?: 0
                val tabShape = RoundedCornerShape(10.dp)
                val tabBg = when {
                    isLiveSelected -> LiveTabActiveBg
                    selected -> SurfaceElevated
                    else -> Color.Transparent
                }
                val tabBorderColor = when {
                    isLiveSelected -> LiveTabActiveBorder
                    selected -> BorderSubtle
                    else -> Color.Transparent
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(tabShape)
                        .background(tabBg)
                        .border(width = if (selected) 1.dp else 0.dp, color = tabBorderColor, shape = tabShape)
                        .clickable { onSelectTab(tab) }
                        .padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = when {
                                isLiveSelected -> Color.White
                                selected -> TextPrimary
                                else -> TextMuted
                            }
                        )
                        if (uiState.hasData && count > 0) {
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
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) LiveEmerald else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = BorderSubtle, thickness = 0.75.dp)

        // Category filter chips: All | International | Domestic | Leagues | Women
        CategoryFilterRow(
            selectedFilter = uiState.selectedCategoryFilter,
            counts = uiState.countsByCategoryFilter,
            showCounts = uiState.hasData,
            onSelectFilter = onSelectCategoryFilter
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = uiState.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = SurfaceElevated,
                    color = LiveEmerald
                )
            }
        ) {
            val items = uiState.matchesTabItems

            when {
                uiState.isInitialLoading -> LoadingSkeletonList()

                uiState.error != null && !uiState.hasData -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorStateView(error = uiState.error, onRetry = onRefresh)
                    }
                }

                items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (uiState.error != null) {
                            ErrorBanner(
                                error = uiState.error,
                                onDismiss = onDismissErrorBanner
                            )
                        }
                        val isFiltered = uiState.selectedCategoryFilter != MatchCategoryFilter.ALL
                        val emptyTitle = when {
                            isFiltered -> "No ${uiState.selectedCategoryFilter.label} ${uiState.selectedMatchesTab.label} Matches"
                            uiState.selectedMatchesTab == MatchesTab.LIVE -> "No Live Matches Right Now"
                            uiState.selectedMatchesTab == MatchesTab.RECENT -> "No Recent Results"
                            else -> "No Scheduled Matches"
                        }
                        val emptySubtitle = if (isFiltered) {
                            "Switch to All to see other ${uiState.selectedMatchesTab.label.lowercase()} fixtures in this feed."
                        } else {
                            "Pull down or tap refresh later to check for updated fixtures."
                        }
                        EmptyStateView(
                            title = emptyTitle,
                            subtitle = emptySubtitle,
                            actionLabel = if (isFiltered) "Show All" else "Refresh",
                            onAction = if (isFiltered) {
                                { onSelectCategoryFilter(MatchCategoryFilter.ALL) }
                            } else {
                                onRefresh
                            },
                            showRefreshIcon = !isFiltered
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
                        if (uiState.fallbackNotice != null) {
                            item(key = "matches_fallback_notice") {
                                com.cricketlivescore.ui.components.FallbackNoticeBanner(
                                    message = uiState.fallbackNotice,
                                    onDismiss = onDismissFallbackNotice
                                )
                            }
                        }

                        if (uiState.error != null) {
                            item(key = "matches_error_banner") {
                                ErrorBanner(
                                    error = uiState.error,
                                    onDismiss = onDismissErrorBanner
                                )
                            }
                        }

                        items(
                            items = items,
                            key = { "${uiState.selectedMatchesTab.name}_${it.id}" }
                        ) { match ->
                            MatchCard(
                                match = match,
                                onOpenDetail = { tab -> onOpenMatch(match, tab) },
                                onPinLiveScore = onPinLiveScore,
                                activeMoment = uiState.activeMatchMoments[match.id],
                                onDismissMoment = { onDismissMatchMoment(match.id) },
                                staticInfo = uiState.staticInfoByMatchId[match.id],
                                marqueeResetToken = uiState.marqueeResetToken
                            )
                        }

                        if (uiState.hasMoreMatches) {
                            item(key = "matches_load_more") {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = onLoadMoreMatches,
                                    enabled = !uiState.isLoadingMore,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (uiState.isLoadingMore) "Loading…" else "Load more matches",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LiveEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
