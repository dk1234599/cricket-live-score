package com.cricketlivescore.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.overlay.FloatingScoreService
import com.cricketlivescore.ui.components.AnimatedCricketLogo
import com.cricketlivescore.ui.components.CricketBottomNavBar
import com.cricketlivescore.ui.components.MatchDetailSheet
import com.cricketlivescore.ui.components.PlayerProfileSheet
import com.cricketlivescore.ui.screens.HomeScreen
import com.cricketlivescore.ui.screens.MatchesScreen
import com.cricketlivescore.ui.screens.MoreScreen
import com.cricketlivescore.ui.screens.NewsScreen
import com.cricketlivescore.ui.screens.ReactionsScreen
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
    onIntroComplete: () -> Unit,
    onSelectCardTheme: (com.cricketlivescore.ui.theme.OledCardTheme) -> Unit = {},
    onSelectMainTab: (MainTab) -> Unit,
    onSelectMatchesTab: (MatchesTab) -> Unit,
    onSelectCategoryFilter: (MatchCategoryFilter) -> Unit,
    onSelectServer: (DataSourceServer) -> Unit,
    onSearchPlayers: (String) -> Unit,
    onPlayerClick: (playerId: String, playerName: String) -> Unit,
    onDismissPlayerSheet: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreMatches: () -> Unit = {},
    onDismissFallbackNotice: () -> Unit = {},
    onRefreshReactions: () -> Unit,
    onRefreshNews: () -> Unit,
    onRefreshScorecard: () -> Unit,
    onRefreshCommentary: () -> Unit = {},
    onDismissMatchMoment: (String) -> Unit = {},
    onOpenMatch: (CricketMatch, DetailTab) -> Unit,
    onSelectDetailTab: (DetailTab) -> Unit,
    onDismissSheet: () -> Unit,
    onDismissErrorBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val liveCount = uiState.countsByMatchesTab[MatchesTab.LIVE] ?: 0
    val isScoresBusy = uiState.isInitialLoading || uiState.isRefreshing
    val isReactionsBusy = uiState.isReactionsLoading || uiState.isReactionsRefreshing
    val isNewsBusy = uiState.isNewsLoading || uiState.isNewsRefreshing
    val isBusy = when (uiState.activeMainTab) {
        MainTab.NEWS -> isNewsBusy
        MainTab.REACTIONS -> isReactionsBusy
        else -> isScoresBusy
    }
    val showRefreshButton = uiState.activeMainTab != MainTab.MORE

    val handlePinLiveScore: (CricketMatch) -> Unit = { match ->
        if (Settings.canDrawOverlays(context)) {
            FloatingScoreService.startForMatch(context, match)
            Toast.makeText(context, "Live score pinned! Drag pill anywhere.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                context,
                "Allow 'Display over other apps' then tap Pin again.",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
            }
        }
    }

    var showThemeMenu by remember { mutableStateOf(false) }

    CompositionLocalProvider(
        com.cricketlivescore.ui.theme.LocalCardTheme provides uiState.selectedCardTheme
    ) {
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
                        if (uiState.activeMainTab == MainTab.HOME) {
                            AnimatedCricketLogo(
                                hasPlayedIntro = uiState.hasPlayedIntro,
                                onIntroComplete = onIntroComplete
                            )
                        } else {
                            Text(
                                text = when (uiState.activeMainTab) {
                                    MainTab.HOME -> "Crickey Live"
                                    MainTab.MATCHES -> "Matches"
                                    MainTab.REACTIONS -> "Reactions"
                                    MainTab.NEWS -> "News"
                                    MainTab.MORE -> "More"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                        }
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
                    if (uiState.activeMainTab == MainTab.HOME) {
                        Box(modifier = Modifier.padding(end = 6.dp)) {
                            IconButton(
                                onClick = { showThemeMenu = true },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(uiState.selectedCardTheme.background)
                                    .border(1.2.dp, uiState.selectedCardTheme.accent, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Switch card theme",
                                    tint = uiState.selectedCardTheme.accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showThemeMenu,
                                onDismissRequest = { showThemeMenu = false },
                                modifier = Modifier.background(SurfaceElevated)
                            ) {
                                com.cricketlivescore.ui.theme.OledCardTheme.entries.forEach { palette ->
                                    val isSelected = palette == uiState.selectedCardTheme
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.background)
                                                        .border(2.dp, palette.accent, CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = palette.label,
                                                    color = if (isSelected) palette.accent else TextPrimary
                                                )
                                            }
                                        },
                                        trailingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            showThemeMenu = false
                                            onSelectCardTheme(palette)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (showRefreshButton) {
                        val onRefreshClick = when (uiState.activeMainTab) {
                            MainTab.NEWS -> onRefreshNews
                            MainTab.REACTIONS -> onRefreshReactions
                            else -> onRefresh
                        }
                        IconButton(
                            onClick = onRefreshClick,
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
                                    contentDescription = when (uiState.activeMainTab) {
                                        MainTab.NEWS -> "Refresh news"
                                        MainTab.REACTIONS -> "Refresh reactions"
                                        else -> "Refresh scores"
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
                        onLoadMoreMatches = onLoadMoreMatches,
                        onDismissFallbackNotice = onDismissFallbackNotice,
                        onOpenMatch = onOpenMatch,
                        onPinLiveScore = handlePinLiveScore,
                        onDismissMatchMoment = onDismissMatchMoment,
                        onViewAllMatches = { onSelectMainTab(MainTab.MATCHES) },
                        onDismissErrorBanner = onDismissErrorBanner
                    )

                    MainTab.MATCHES -> MatchesScreen(
                        uiState = uiState,
                        onSelectTab = onSelectMatchesTab,
                        onSelectCategoryFilter = onSelectCategoryFilter,
                        onRefresh = onRefresh,
                        onLoadMoreMatches = onLoadMoreMatches,
                        onDismissFallbackNotice = onDismissFallbackNotice,
                        onOpenMatch = onOpenMatch,
                        onPinLiveScore = handlePinLiveScore,
                        onDismissMatchMoment = onDismissMatchMoment,
                        onDismissErrorBanner = onDismissErrorBanner
                    )

                    MainTab.REACTIONS -> ReactionsScreen(
                        uiState = uiState,
                        onRefreshReactions = onRefreshReactions
                    )

                    MainTab.NEWS -> NewsScreen(
                        uiState = uiState,
                        onRefreshNews = onRefreshNews
                    )

                    MainTab.MORE -> MoreScreen(
                        uiState = uiState,
                        onSelectServer = onSelectServer,
                        onSelectCardTheme = onSelectCardTheme,
                        onSearchPlayers = onSearchPlayers,
                        onPlayerClick = onPlayerClick,
                        onRefresh = onRefresh
                    )
                }
            }
        }
    }

    if (uiState.selectedMatch != null) {
        val m = uiState.selectedMatch
        MatchDetailSheet(
            match = m,
            selectedTab = uiState.selectedDetailTab,
            scorecard = uiState.selectedScorecard,
            isScorecardLoading = uiState.isScorecardLoading,
            scorecardError = uiState.scorecardError,
            commentary = uiState.selectedCommentary,
            isCommentaryLoading = uiState.isCommentaryLoading,
            commentaryError = uiState.commentaryError,
            localCommentaryBalls = uiState.localCommentaryByMatchId[m.id].orEmpty(),
            scoreDelta = uiState.latestScoreDeltas[m.id],
            knownPlayerProfiles = uiState.knownPlayerProfiles,
            activeMoment = uiState.activeMatchMoments[m.id],
            onDismissMoment = { onDismissMatchMoment(m.id) },
            onSelectTab = onSelectDetailTab,
            onRefreshScorecard = onRefreshScorecard,
            onRefreshCommentary = onRefreshCommentary,
            onPlayerClick = onPlayerClick,
            onPinLiveScore = handlePinLiveScore,
            onDismiss = onDismissSheet
        )
    }

    if (uiState.selectedPlayerName != null) {
        PlayerProfileSheet(
            playerName = uiState.selectedPlayerName,
            profile = uiState.selectedPlayerProfile,
            isLoading = uiState.isPlayerLoading,
            error = uiState.playerError,
            onDismiss = onDismissPlayerSheet
        )
    }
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
        MainTab.REACTIONS -> {
            if (uiState.reactionsLastUpdatedLabel != null) {
                "YouTube, Instagram, X & Hotstar  •  ${uiState.reactionsLastUpdatedLabel}"
            } else {
                "Viral cricket buzz & shorts"
            }
        }
        MainTab.NEWS -> {
            if (uiState.newsLastUpdatedLabel != null) {
                "Google News & ESPNcricinfo  •  ${uiState.newsLastUpdatedLabel}"
            } else {
                "Google News & ESPNcricinfo RSS"
            }
        }
        MainTab.MORE -> "Servers, stats, widget & about"
    }
}
