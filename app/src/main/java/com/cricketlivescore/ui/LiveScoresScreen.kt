package com.cricketlivescore.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.ui.components.CricketBottomNavBar
import com.cricketlivescore.ui.components.MatchDetailSheet
import com.cricketlivescore.ui.screens.HomeScreen
import com.cricketlivescore.ui.screens.MatchesScreen
import com.cricketlivescore.ui.screens.MoreScreen
import com.cricketlivescore.ui.screens.NewsScreen
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.OledBackground
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScoresScreen(
    uiState: CricketUiState,
    onSelectMainTab: (MainTab) -> Unit,
    onSelectMatchesTab: (MatchesTab) -> Unit,
    onSelectCategoryFilter: (MatchCategoryFilter) -> Unit,
    onSelectServer: (DataSourceServer) -> Unit,
    onRefresh: () -> Unit,
    onRefreshNews: () -> Unit,
    onOpenMatch: (CricketMatch, DetailTab) -> Unit,
    onSelectDetailTab: (DetailTab) -> Unit,
    onDismissSheet: () -> Unit,
    onDismissErrorBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liveCount = uiState.countsByMatchesTab[MatchesTab.LIVE] ?: 0
    val isScoresBusy = uiState.isInitialLoading || uiState.isRefreshing
    val isNewsBusy = uiState.isNewsLoading || uiState.isNewsRefreshing
    val isBusy = if (uiState.activeMainTab == MainTab.NEWS) isNewsBusy else isScoresBusy
    val showRefreshButton = uiState.activeMainTab != MainTab.MORE

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = OledBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OledBackground,
                    scrolledContainerColor = OledBackground
                ),
                title = {
                    Column {
                        Text(
                            text = when (uiState.activeMainTab) {
                                MainTab.HOME -> "Cricket Live"
                                MainTab.MATCHES -> "Matches"
                                MainTab.NEWS -> "News"
                                MainTab.MORE -> "More"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = buildTopSubtitle(uiState),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    if (showRefreshButton) {
                        IconButton(
                            onClick = if (uiState.activeMainTab == MainTab.NEWS) onRefreshNews else onRefresh,
                            enabled = !isBusy,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SurfaceElevated)
                                .border(1.dp, BorderSubtle, CircleShape)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = LiveEmerald
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = if (uiState.activeMainTab == MainTab.NEWS) {
                                        "Refresh news"
                                    } else {
                                        "Refresh scores"
                                    },
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            CricketBottomNavBar(
                activeTab = uiState.activeMainTab,
                liveCount = liveCount,
                onSelectTab = onSelectMainTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OledBackground)
        ) {
            Crossfade(
                targetState = uiState.activeMainTab,
                label = "main_tab_crossfade"
            ) { tab ->
                when (tab) {
                    MainTab.HOME -> HomeScreen(
                        uiState = uiState,
                        onRefresh = onRefresh,
                        onOpenMatch = onOpenMatch,
                        onViewAllMatches = { onSelectMainTab(MainTab.MATCHES) },
                        onDismissErrorBanner = onDismissErrorBanner
                    )

                    MainTab.MATCHES -> MatchesScreen(
                        uiState = uiState,
                        onSelectTab = onSelectMatchesTab,
                        onSelectCategoryFilter = onSelectCategoryFilter,
                        onRefresh = onRefresh,
                        onOpenMatch = onOpenMatch,
                        onDismissErrorBanner = onDismissErrorBanner
                    )

                    MainTab.NEWS -> NewsScreen(
                        uiState = uiState,
                        onRefreshNews = onRefreshNews
                    )

                    MainTab.MORE -> MoreScreen(
                        uiState = uiState,
                        onSelectServer = onSelectServer,
                        onRefresh = onRefresh
                    )
                }
            }
        }
    }

    if (uiState.selectedMatch != null) {
        MatchDetailSheet(
            match = uiState.selectedMatch,
            selectedTab = uiState.selectedDetailTab,
            onSelectTab = onSelectDetailTab,
            onDismiss = onDismissSheet
        )
    }
}

private fun buildTopSubtitle(uiState: CricketUiState): String {
    return when (uiState.activeMainTab) {
        MainTab.HOME, MainTab.MATCHES -> {
            val parts = buildList {
                if (uiState.lastUpdatedLabel != null) {
                    add("Updated ${uiState.lastUpdatedLabel}")
                } else if (uiState.isInitialLoading) {
                    add("Fetching scores…")
                } else {
                    add("Manual refresh")
                }
                uiState.quota?.let { add(it.displayText) }
            }
            parts.joinToString("  •  ")
        }
        MainTab.NEWS -> {
            if (uiState.newsLastUpdatedLabel != null) {
                "Google News & ESPNcricinfo  •  ${uiState.newsLastUpdatedLabel}"
            } else {
                "Google News & ESPNcricinfo RSS"
            }
        }
        MainTab.MORE -> "Servers, quota & about"
    }
}
