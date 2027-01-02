package com.cricketlivescore.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.model.NewsArticle
import com.cricketlivescore.ui.CricketUiState
import com.cricketlivescore.ui.components.EmptyStateView
import com.cricketlivescore.ui.components.ErrorStateView
import com.cricketlivescore.ui.components.LoadingSkeletonList
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.FormatBlue
import com.cricketlivescore.ui.theme.FormatBlueContainer
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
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
fun NewsScreen(
    uiState: CricketUiState,
    onRefreshNews: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pullState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = uiState.isNewsRefreshing,
        onRefresh = onRefreshNews,
        state = pullState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = uiState.isNewsRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = SurfaceElevated,
                color = LiveEmerald
            )
        }
    ) {
        when {
            uiState.isNewsLoading -> LoadingSkeletonList()

            uiState.newsError != null && !uiState.hasNewsData -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorStateView(
                        error = ApiError.NetworkError(uiState.newsError),
                        onRetry = onRefreshNews
                    )
                }
            }

            !uiState.hasNewsData -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        title = "No News Stories Found",
                        subtitle = "Pull down or tap refresh to fetch the latest cricket headlines from Google News, ESPNcricinfo, and BBC Sport.",
                        actionLabel = "Refresh News",
                        onAction = onRefreshNews,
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
                        top = 8.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.newsFailedSources.isNotEmpty()) {
                        item(key = "partial_news_warning") {
                            PartialFeedWarningBanner(
                                failedSources = uiState.newsFailedSources,
                                loadedSources = uiState.newsLoadedSources,
                                onRetry = onRefreshNews
                            )
                        }
                    }

                    items(
                        items = uiState.newsArticles,
                        key = { it.id }
                    ) { article ->
                        NewsArticleCard(
                            article = article,
                            nowMillis = uiState.referenceTimeMillis,
                            onClick = {
                                if (article.link.startsWith("https://") || article.link.startsWith("http://")) {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.link))
                                        context.startActivity(intent)
                                    }
                                }
                            }
                        )
                    }

                    item(key = "news_footer") {
                        Text(
                            text = "Sources: Google News & ESPNcricinfo RSS • Ad-free",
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
private fun NewsArticleCard(
    article: NewsArticle,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    val isEspn = article.feedLabel.contains("ESPN", ignoreCase = true)
    val isBbc = article.feedLabel.contains("BBC", ignoreCase = true)
    val badgeBg = when {
        isBbc -> QuotaAmberContainer
        isEspn -> FormatBlueContainer
        else -> LiveEmeraldContainer
    }
    val badgeFg = when {
        isBbc -> QuotaAmber
        isEspn -> FormatBlue
        else -> LiveEmerald
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardTheme.background)
            .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = article.sourceName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = badgeFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = article.relativeTimeLabel(nowMillis),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = cardTheme.secondaryText,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = article.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = cardTheme.primaryText,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = "Read story",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.3.sp
                ),
                color = TextSecondary
            )
            Spacer(modifier = Modifier.size(5.dp))
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Open article in browser",
                tint = TextSecondary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun PartialFeedWarningBanner(
    failedSources: List<String>,
    loadedSources: List<String>,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(QuotaAmberContainer)
            .border(1.dp, QuotaAmberBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = QuotaAmber,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "${failedSources.joinToString(", ")} unavailable. Showing ${loadedSources.joinToString(", ")}.",
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "RETRY",
            style = MaterialTheme.typography.labelSmall,
            color = QuotaAmber,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(SurfaceElevatedHigh.copy(alpha = 0.6f))
                .clickable(onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
