package com.cricketlivescore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.MatchFilter
import com.cricketlivescore.ui.components.EmptyStateView
import com.cricketlivescore.ui.components.ErrorBanner
import com.cricketlivescore.ui.components.ErrorStateView
import com.cricketlivescore.ui.components.FormatFilterRow
import com.cricketlivescore.ui.components.LoadingSkeletonList
import com.cricketlivescore.ui.components.MatchCard
import com.cricketlivescore.ui.components.MatchDetailSheet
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
    onSelectFilter: (MatchFilter) -> Unit,
    onRefresh: () -> Unit,
    onMatchClick: (CricketMatch) -> Unit,
    onDismissSheet: () -> Unit,
    onDismissErrorBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pullState = rememberPullToRefreshState()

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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Cricket Live",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = buildSubtitle(uiState),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    val isBusy = uiState.isInitialLoading || uiState.isRefreshing
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isBusy,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(42.dp)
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
                                contentDescription = "Refresh scores",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OledBackground)
        ) {
            FormatFilterRow(
                selectedFilter = uiState.selectedFilter,
                counts = uiState.countsByFilter,
                showCounts = uiState.hasData,
                onSelectFilter = onSelectFilter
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
                when {
                    uiState.isInitialLoading -> {
                        LoadingSkeletonList()
                    }

                    uiState.error != null && !uiState.hasData -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            ErrorStateView(
                                error = uiState.error,
                                onRetry = onRefresh
                            )
                        }
                    }

                    uiState.filteredMatches.isEmpty() -> {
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
                            EmptyStateView(
                                selectedFilter = uiState.selectedFilter,
                                hasAnyMatches = uiState.hasData,
                                onShowAll = { onSelectFilter(MatchFilter.ALL) },
                                onRefresh = onRefresh
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (uiState.error != null) {
                                item(key = "error_banner") {
                                    ErrorBanner(
                                        error = uiState.error,
                                        onDismiss = onDismissErrorBanner
                                    )
                                }
                            }

                            items(
                                items = uiState.filteredMatches,
                                key = { it.id }
                            ) { match ->
                                MatchCard(
                                    match = match,
                                    onClick = { onMatchClick(match) }
                                )
                            }

                            item(key = "quota_footer") {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Manual refresh only • No ads or tracking",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.selectedMatch != null) {
        MatchDetailSheet(
            match = uiState.selectedMatch,
            onDismiss = onDismissSheet
        )
    }
}

private fun buildSubtitle(uiState: CricketUiState): String {
    val parts = buildList {
        if (uiState.lastUpdatedLabel != null) {
            add("Updated ${uiState.lastUpdatedLabel}")
        } else if (uiState.isInitialLoading) {
            add("Fetching international scores…")
        } else {
            add("Manual refresh")
        }
        uiState.quota?.let { add(it.displayText) }
    }
    return parts.joinToString("  •  ")
}
