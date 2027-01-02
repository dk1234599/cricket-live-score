// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.ui.CricketUiState
import com.cricketlivescore.ui.components.EmptyStateView
import com.cricketlivescore.ui.components.ErrorBanner
import com.cricketlivescore.ui.components.ErrorStateView
import com.cricketlivescore.ui.components.LoadingSkeletonList
import com.cricketlivescore.ui.components.MatchCard
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: CricketUiState,
    onRefresh: () -> Unit,
    onOpenMatch: (CricketMatch, DetailTab) -> Unit,
    onPinLiveScore: (CricketMatch) -> Unit,
    onLoadMoreMatches: () -> Unit = {},
    onDismissFallbackNotice: () -> Unit = {},
    onDismissMatchMoment: (String) -> Unit = {},
    onViewAllMatches: () -> Unit,
    onDismissErrorBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pullState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier.fillMaxSize(),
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

            !uiState.hasData -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        title = "No Live Matches Right Now",
                        subtitle = "Pull down or tap refresh later when cricket fixtures are underway.",
                        actionLabel = "Refresh",
                        onAction = onRefresh,
                        showRefreshIcon = true
                    )
                }
            }

            else -> {
                val featured = uiState.featuredCarouselMatches
                val allSorted = uiState.smartSortedMatches
                val featuredLiveCount = allSorted.count { it.isActivelyLive(uiState.referenceTimeMillis) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.fallbackNotice != null) {
                        item(key = "home_fallback_notice") {
                            com.cricketlivescore.ui.components.FallbackNoticeBanner(
                                message = uiState.fallbackNotice,
                                onDismiss = onDismissFallbackNotice
                            )
                        }
                    }

                    if (uiState.error != null) {
                        item(key = "home_error_banner") {
                            ErrorBanner(
                                error = uiState.error,
                                onDismiss = onDismissErrorBanner
                            )
                        }
                    }

                    // Featured horizontal swipeable carousel with dot indicators
                    if (featured.isNotEmpty()) {
                        item(key = "featured_carousel") {
                            val sectionLabel = if (featuredLiveCount > 0) "FEATURED LIVE" else "FEATURED MATCHES"
                            SectionHeader(
                                title = sectionLabel,
                                actionLabel = "See all",
                                onAction = onViewAllMatches
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            val pagerState = rememberPagerState(pageCount = { featured.size })

                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                pageSpacing = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) { page ->
                                val m = featured[page]
                                MatchCard(
                                    match = m,
                                    isCarousel = true,
                                    onOpenDetail = { tab -> onOpenMatch(m, tab) },
                                    onPinLiveScore = onPinLiveScore,
                                    activeMoment = uiState.activeMatchMoments[m.id],
                                    onDismissMoment = { onDismissMatchMoment(m.id) },
                                    staticInfo = uiState.staticInfoByMatchId[m.id],
                                    marqueeResetToken = uiState.marqueeResetToken
                                )
                            }

                            if (featured.size > 1) {
                                Spacer(modifier = Modifier.height(12.dp))
                                CarouselDotIndicators(
                                    count = featured.size,
                                    currentIndex = pagerState.currentPage,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Clean vertical list of matches
                    item(key = "all_matches_header") {
                        Spacer(modifier = Modifier.height(4.dp))
                        SectionHeader(
                            title = if (featuredLiveCount > 0) "ALL MATCHES" else "RECENT & UPCOMING",
                            actionLabel = "Filter",
                            onAction = onViewAllMatches
                        )
                    }

                    items(
                        items = allSorted,
                        key = { "home_${it.id}" }
                    ) { match ->
                        MatchCard(
                            match = match,
                            onOpenDetail = { tab -> onOpenMatch(match, tab) },
                            onPinLiveScore = onPinLiveScore,
                            activeMoment = uiState.activeMatchMoments[match.id],
                            onDismissMoment = { onDismissMatchMoment(match.id) },
                            staticInfo = uiState.staticInfoByMatchId[match.id],
                            marqueeResetToken = uiState.marqueeResetToken,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    if (uiState.hasMoreMatches) {
                        item(key = "home_load_more") {
                            androidx.compose.material3.OutlinedButton(
                                onClick = onLoadMoreMatches,
                                enabled = !uiState.isLoadingMore,
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                if (uiState.isLoadingMore) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = LiveEmerald
                                    )
                                } else {
                                    Text(
                                        text = "Load more matches",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LiveEmerald
                                    )
                                }
                            }
                        }
                    }

                    item(key = "home_footer") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ad-free • Manual refresh • 3m local cache + RSS fallback",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.9.sp,
                fontWeight = FontWeight.Bold
            ),
            color = TextMuted
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                ),
                color = LiveEmerald,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun CarouselDotIndicators(
    count: Int,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val selected = index == currentIndex
            val width by animateDpAsState(
                targetValue = if (selected) 20.dp else 6.dp,
                label = "dot_width"
            )
            val color by animateColorAsState(
                targetValue = if (selected) LiveEmerald else BorderStrong,
                label = "dot_color"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
