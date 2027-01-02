// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.FormatBlue
import com.cricketlivescore.ui.theme.FormatBlueContainer
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.LiveEmeraldBorder
import com.cricketlivescore.ui.theme.LiveEmeraldContainer
import com.cricketlivescore.ui.theme.ResultTeal
import com.cricketlivescore.ui.theme.ResultTealContainer
import com.cricketlivescore.ui.theme.ScoreDetailHeroStyle
import com.cricketlivescore.ui.theme.ScoreMetaStyle
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.SurfaceSheet
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary
import com.cricketlivescore.utils.MatchShareFormatter
import java.net.URLEncoder
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MatchDetailSheet(
    match: CricketMatch,
    selectedTab: DetailTab,
    scorecard: MatchScorecard?,
    isScorecardLoading: Boolean,
    scorecardError: String?,
    onSelectTab: (DetailTab) -> Unit,
    onRefreshScorecard: () -> Unit,
    onPlayerClick: (playerId: String, playerName: String) -> Unit,
    commentary: com.cricketlivescore.data.model.MatchCommentary? = null,
    isCommentaryLoading: Boolean = false,
    commentaryError: String? = null,
    onRefreshCommentary: () -> Unit = {},
    localCommentaryBalls: List<com.cricketlivescore.data.model.CommentaryBall> = emptyList(),
    scoreDelta: com.cricketlivescore.data.model.ScoreDeltaEvent? = null,
    knownPlayerProfiles: Map<String, com.cricketlivescore.data.model.PlayerProfile> = emptyMap(),
    matchSquad: com.cricketlivescore.data.model.MatchSquad? = null,
    newsArticles: List<com.cricketlivescore.data.model.NewsArticle> = emptyList(),
    venueWeather: com.cricketlivescore.data.model.VenueWeather? = null,
    isWeatherLoading: Boolean = false,
    weatherError: String? = null,
    weatherAlert: com.cricketlivescore.data.model.WeatherRainAlert? = null,
    onDismissWeatherAlert: () -> Unit = {},
    activeMoment: com.cricketlivescore.data.model.MatchMomentEvent? = null,
    onDismissMoment: () -> Unit = {},
    onPinLiveScore: ((CricketMatch) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedInningIndex by remember(match.id) { mutableIntStateOf(0) }
    val isLive = match.lifecycle == MatchLifecycle.LIVE
    val visibleTabs = remember(isLive, selectedTab) {
        if (isLive || selectedTab == DetailTab.COMMENTARY || selectedTab == DetailTab.LIVE_ANIMATION) {
            listOf(DetailTab.SCORECARD, DetailTab.COMMENTARY, DetailTab.LIVE_ANIMATION, DetailTab.INFO)
        } else {
            listOf(DetailTab.SCORECARD, DetailTab.INFO)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceSheet,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BorderSubtle)
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 32.dp)
        ) {
            // Top badges + Pin / Share / Refresh controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GenderBadge(isWomen = match.isWomen, fullLabel = true)
                    FormatBallIcon(
                        iconType = match.formatIconType,
                        category = match.category,
                        isLive = isLive,
                        size = 24.dp,
                        staggerKey = "detail_${match.id}"
                    )
                    FormatBadge(format = match.format, label = match.displayFormatLabel)
                    match.testDay?.let { day ->
                        TestDayBadge(day = day)
                    }
                    LifecycleBadge(lifecycle = match.lifecycle)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLive && onPinLiveScore != null) {
                        IconButton(
                            onClick = { onPinLiveScore(match) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pin live score overlay",
                                tint = LiveEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            MatchShareFormatter.shareText(
                                context = context,
                                text = MatchShareFormatter.formatMatchShareText(match),
                                chooserTitle = "Share match score"
                            )
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share match",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (selectedTab == DetailTab.COMMENTARY || selectedTab == DetailTab.LIVE_ANIMATION) {
                                onRefreshCommentary()
                            } else {
                                onRefreshScorecard()
                            }
                        },
                        enabled = if (selectedTab == DetailTab.COMMENTARY || selectedTab == DetailTab.LIVE_ANIMATION) {
                            !isCommentaryLoading
                        } else {
                            !isScorecardLoading
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = if (selectedTab == DetailTab.COMMENTARY || selectedTab == DetailTab.LIVE_ANIMATION) {
                                "Refresh commentary"
                            } else {
                                "Refresh scorecard"
                            },
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Flagged team header
            if (match.teams.size >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TeamFlagBadge(
                        teamName = match.teams[0],
                        teamCode = match.shortCodeForTeam(match.teams[0]),
                        size = 26.dp,
                        logoUrl = match.logoUrlForTeam(match.teams[0])
                    )
                    Text(
                        text = "${match.shortCodeForTeam(match.teams[0])} vs ${match.shortCodeForTeam(match.teams[1])}",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    TeamFlagBadge(
                        teamName = match.teams[1],
                        teamCode = match.shortCodeForTeam(match.teams[1]),
                        size = 26.dp,
                        logoUrl = match.logoUrlForTeam(match.teams[1])
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = match.displayTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                Text(
                    text = match.displayTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scorecard | (Commentary) | Info segmented tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                visibleTabs.forEach { tab ->
                    val selected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) SurfaceElevatedHigh else SurfaceElevated)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val tabTitle = if (visibleTabs.size >= 4 && tab == DetailTab.COMMENTARY) {
                            "COMM"
                        } else {
                            tab.label.uppercase()
                        }
                        Text(
                            text = tabTitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = if (visibleTabs.size >= 4) 0.25.sp else 0.5.sp,
                                fontSize = if (visibleTabs.size >= 4) 9.5.sp else if (visibleTabs.size == 3) 10.5.sp else 11.sp
                            ),
                            color = if (selected) LiveEmerald else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Full status banner
            val statusBg = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmeraldContainer
                MatchLifecycle.RESULT -> ResultTealContainer
                MatchLifecycle.UPCOMING -> SurfaceElevated
            }
            val statusBorder = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmeraldBorder
                MatchLifecycle.RESULT -> ResultTeal.copy(alpha = 0.35f)
                MatchLifecycle.UPCOMING -> BorderSubtle
            }
            val statusColor = when (match.lifecycle) {
                MatchLifecycle.LIVE -> LiveEmerald
                MatchLifecycle.RESULT -> ResultTeal
                MatchLifecycle.UPCOMING -> TextPrimary
            }

            val resolvedStatus = scorecard?.status?.takeIf { it.isNotBlank() } ?: match.status
            val conditions = remember(resolvedStatus, match.format) {
                com.cricketlivescore.data.model.detectMatchConditions(resolvedStatus, match.format)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(statusBg)
                    .border(1.dp, statusBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.padding(top = 1.dp).size(16.dp)
                    )
                    Text(
                        text = resolvedStatus,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = statusColor
                    )
                }
                if (conditions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 24.dp)
                    ) {
                        conditions.forEach { condition ->
                            MatchConditionBadge(condition = condition)
                        }
                    }
                }
            }

            if (isLive) {
                val winProb = remember(match.id, match.innings, match.status) {
                    com.cricketlivescore.data.model.computeWinProbability(match)
                }
                if (winProb != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    WinPredictorBar(probability = winProb, compact = false)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (selectedTab) {
                DetailTab.SCORECARD -> {
                    when {
                        isScorecardLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SurfaceElevated)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp,
                                        color = LiveEmerald
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Loading full scorecard…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        scorecard != null && scorecard.hasDetailedTables -> {
                            if (match.lifecycle == MatchLifecycle.RESULT) {
                                val summary = remember(match.id, scorecard, newsArticles) {
                                    com.cricketlivescore.data.model.computePostMatchSummary(
                                        match = match,
                                        scorecard = scorecard,
                                        newsArticles = newsArticles
                                    )
                                }
                                PostMatchSummaryCard(
                                    summary = summary,
                                    isArchived = scorecard.fromArchive,
                                    onOpenUrl = { url ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }

                            val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
                            val inningsList = remember(scorecard.innings) { scorecard.innings.asReversed() }
                            val safeIndex = selectedInningIndex.coerceIn(0, inningsList.lastIndex)

                            // Innings-by-innings tabs (live/current innings always first on the left)
                            if (inningsList.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    inningsList.forEachIndexed { idx, inn ->
                                        val active = idx == safeIndex
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (active) cardTheme.accentContainer else cardTheme.background)
                                                .border(
                                                    1.dp,
                                                    if (active) cardTheme.accent else cardTheme.subtleBorder,
                                                    RoundedCornerShape(999.dp)
                                                )
                                                .clickable { selectedInningIndex = idx }
                                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = inn.inning.ifBlank { "Innings ${inningsList.size - idx}" },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    letterSpacing = 0.1.sp
                                                ),
                                                color = if (active) cardTheme.accent else cardTheme.secondaryText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            val latestBall = localCommentaryBalls.firstOrNull() ?: commentary?.balls?.firstOrNull()
                            FullInningScorecardSection(
                                inning = inningsList[safeIndex],
                                allInnings = scorecard.innings,
                                isLiveInning = isLive && safeIndex == 0,
                                latestCommentaryBatsman = latestBall?.batsman,
                                latestCommentaryBowler = latestBall?.bowler,
                                knownPlayerProfiles = knownPlayerProfiles,
                                formatLabel = match.displayFormatLabel,
                                matchSquad = matchSquad,
                                onPlayerClick = onPlayerClick
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Tap any player name to view profile & stats" +
                                    when {
                                        scorecard.fromArchive -> "  •  Archived offline (0 API hits)"
                                        scorecard.fromCache -> "  •  Cached"
                                        else -> ""
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        else -> {
                            // Summary scores fallback + browser scorecard buttons
                            if (match.innings.isNotEmpty()) {
                                Text(
                                    text = "INNINGS SUMMARY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    match.innings.forEach { inning ->
                                        DetailInningSummaryCard(inning = inning)
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                            }

                            FallbackScorecardCard(
                                notice = scorecardError
                                    ?: "Detailed batting & bowling tables aren't available from CricketData.org for this match.",
                                matchQuery = "${match.displayTitle} ${match.date} scorecard",
                                onOpenUrl = { url ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            )
                        }
                    }
                }

                DetailTab.COMMENTARY -> {
                    CommentarySection(
                        commentary = commentary,
                        localBalls = localCommentaryBalls,
                        isLoading = isCommentaryLoading,
                        error = commentaryError,
                        matchQuery = "${match.displayTitle} ${match.date} live commentary",
                        onRefresh = onRefreshCommentary,
                        onOpenUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    )
                }

                DetailTab.LIVE_ANIMATION -> {
                    val activeInning = scorecard?.innings?.let { list ->
                        if (list.isNotEmpty()) list.asReversed()[selectedInningIndex.coerceIn(0, list.lastIndex)] else null
                    }
                    LiveGroundAnimationSection(
                        match = match,
                        inning = activeInning,
                        latestBall = commentary?.balls?.firstOrNull() ?: localCommentaryBalls.firstOrNull(),
                        scoreDelta = scoreDelta,
                        isCommentaryLoading = isCommentaryLoading,
                        onRefreshCommentary = onRefreshCommentary,
                        matchSquad = matchSquad,
                        venueWeather = venueWeather,
                        isWeatherLoading = isWeatherLoading,
                        weatherError = weatherError
                    )
                }

                DetailTab.INFO -> {
                    if (venueWeather != null || isWeatherLoading || weatherError != null) {
                        VenueWeatherCard(
                            weather = venueWeather,
                            isLoading = isWeatherLoading,
                            error = weatherError
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Text(
                        text = "MATCH INFO",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        DetailInfoRow(
                            icon = Icons.Rounded.SportsCricket,
                            label = "Format",
                            value = "${match.displayFormatLabel} • ${if (match.isWomen) "Women" else "Men"}"
                        )
                        DetailInfoDivider()
                        DetailInfoRow(
                            icon = Icons.Rounded.Category,
                            label = "Category",
                            value = match.category.label
                        )
                        DetailInfoDivider()
                        DetailInfoRow(
                            icon = Icons.Rounded.LocationOn,
                            label = "Venue",
                            value = scorecard?.venue ?: match.venue
                        )
                        DetailInfoDivider()
                        DetailInfoRow(
                            icon = Icons.Rounded.CalendarToday,
                            label = "Date",
                            value = if (match.date.isNotBlank() && match.displayDate != match.date) {
                                "${match.displayDate} (${match.date})"
                            } else {
                                match.displayDate
                            }
                        )
                        scorecard?.tossSummary?.let { toss ->
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.Info,
                                label = "Toss",
                                value = toss
                            )
                        }
                        scorecard?.playerOfTheMatch?.let { potm ->
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.EmojiEvents,
                                label = "Player of the Match",
                                value = potm
                            )
                        }
                        scorecard?.playerOfTheSeries?.let { pots ->
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.EmojiEvents,
                                label = "Player of the Series",
                                value = pots
                            )
                        }
                        if (scorecard != null && scorecard.umpires.isNotEmpty()) {
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.Groups,
                                label = "Umpires",
                                value = scorecard.umpires.joinToString(", ")
                            )
                        }
                        scorecard?.matchReferee?.let { ref ->
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.Groups,
                                label = "Match Referee",
                                value = ref
                            )
                        }
                        scorecard?.weather?.let { w ->
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.Info,
                                label = "Weather",
                                value = w
                            )
                        }
                        if (!match.seriesName.isNullOrBlank()) {
                            DetailInfoDivider()
                            DetailInfoRow(
                                icon = Icons.Rounded.Info,
                                label = "Series",
                                value = match.seriesName
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MatchMomentPopup(
                event = activeMoment,
                onDismiss = onDismissMoment
            )
            FloatingWeatherAlertBanner(
                alert = weatherAlert,
                onDismiss = onDismissWeatherAlert
            )
        }
        }
    }
}

@Composable
private fun CommentarySection(
    commentary: com.cricketlivescore.data.model.MatchCommentary?,
    localBalls: List<com.cricketlivescore.data.model.CommentaryBall> = emptyList(),
    isLoading: Boolean,
    error: String?,
    matchQuery: String,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val mergedBalls = remember(localBalls, commentary?.balls) {
        (localBalls + commentary?.balls.orEmpty()).distinctBy { it.id }
    }
    when {
        isLoading && mergedBalls.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(vertical = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = LiveEmerald
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading ball-by-ball commentary…",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        mergedBalls.isNotEmpty() -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val headerLabel = if (localBalls.isNotEmpty() && commentary?.hasBalls != true) {
                        "LIVE SCORE COMMENTARY (${mergedBalls.size} • 0 API hits)"
                    } else {
                        "RECENT BALLS (${mergedBalls.size})"
                    }
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    if (commentary?.fromCache == true) {
                        Text(
                            text = "Cached",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextMuted
                        )
                    }
                }
                mergedBalls.take(40).forEach { ball ->
                    CommentaryBallRow(ball = ball)
                }
            }
        }

        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FallbackScorecardCard(
                    notice = error
                        ?: "Live ball-by-ball commentary isn't returned by CricketData.org for this fixture on the current API plan. Tap below to refresh or follow live commentary online.",
                    matchQuery = matchQuery,
                    onOpenUrl = onOpenUrl
                )
                OutlinedButton(
                    onClick = onRefresh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = LiveEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Retry Commentary",
                        color = LiveEmerald,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentaryBallRow(ball: com.cricketlivescore.data.model.CommentaryBall) {
    val (badgeBg, badgeFg) = when (ball.eventType) {
        com.cricketlivescore.data.model.BallEventType.WICKET ->
            androidx.compose.ui.graphics.Color(0xFF451215) to androidx.compose.ui.graphics.Color(0xFFEF4444)
        com.cricketlivescore.data.model.BallEventType.SIX ->
            LiveEmeraldContainer to LiveEmerald
        com.cricketlivescore.data.model.BallEventType.FOUR ->
            FormatBlueContainer to FormatBlue
        com.cricketlivescore.data.model.BallEventType.WIDE,
        com.cricketlivescore.data.model.BallEventType.NO_BALL ->
            androidx.compose.ui.graphics.Color(0xFF33260A) to androidx.compose.ui.graphics.Color(0xFFFBBF24)
        else -> SurfaceElevatedHigh to TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = ball.overLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = TextPrimary,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(badgeBg)
                    .border(0.8.dp, badgeFg.copy(alpha = 0.45f), androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ball.badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (ball.badgeText.length > 2) 8.sp else 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = badgeFg,
                    maxLines = 1
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (ball.bowler.isNotBlank() || ball.batsman.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        ball.bowler.takeIf { it.isNotBlank() },
                        ball.batsman.takeIf { it.isNotBlank() }
                    ).joinToString(" to "),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = ball.text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                ),
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun FullInningScorecardSection(
    inning: InningCard,
    allInnings: List<InningCard> = listOf(inning),
    isLiveInning: Boolean,
    latestCommentaryBatsman: String?,
    latestCommentaryBowler: String?,
    knownPlayerProfiles: Map<String, com.cricketlivescore.data.model.PlayerProfile> = emptyMap(),
    formatLabel: String = "",
    matchSquad: com.cricketlivescore.data.model.MatchSquad? = null,
    onPlayerClick: (String, String) -> Unit
) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    val activeBatterRoles = remember(inning.batting, latestCommentaryBatsman) {
        resolveActiveBatterRoles(inning.batting, latestCommentaryBatsman)
    }
    val currentBowlerIdx = remember(inning.bowling, latestCommentaryBowler, isLiveInning) {
        resolveCurrentBowlerIndex(inning.bowling, latestCommentaryBowler, isLiveInning)
    }
    val purpleCapIdx = remember(inning.bowling) {
        resolvePurpleCapBowlerIndex(inning.bowling)
    }
    val yetToBatPlayers = remember(inning, allInnings, knownPlayerProfiles, formatLabel, matchSquad) {
        computeYetToBatPlayers(
            inning = inning,
            allInnings = allInnings,
            knownProfiles = knownPlayerProfiles,
            formatLabel = formatLabel,
            matchSquad = matchSquad
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Batting Table
        if (inning.batting.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardTheme.background)
                    .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardTheme.surfaceHigh)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BATTER",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StatCell("R", widthDp = 32, isHeader = true)
                    StatCell("B", widthDp = 30, isHeader = true)
                    StatCell("4s", widthDp = 26, isHeader = true)
                    StatCell("6s", widthDp = 26, isHeader = true)
                    StatCell("SR", widthDp = 44, isHeader = true)
                }

                inning.batting.forEachIndexed { idx, row ->
                    BattingTableRow(
                        row = row,
                        activeRole = activeBatterRoles[idx],
                        onClick = { onPlayerClick(row.playerId, row.name) }
                    )
                    if (idx < inning.batting.lastIndex) {
                        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f), thickness = 0.6.dp)
                    }
                }

                // Extras row
                inning.extras?.let { extras ->
                    HorizontalDivider(color = BorderSubtle, thickness = 0.8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Extras",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextSecondary
                        )
                        Text(
                            text = extras.breakdownText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = TextPrimary
                        )
                    }
                }

                // Yet to Bat section (directly below Extras)
                if (yetToBatPlayers.isNotEmpty()) {
                    HorizontalDivider(color = BorderSubtle, thickness = 0.8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceElevatedHigh.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "YET TO BAT (${yetToBatPlayers.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        StatCell("AVG", widthDp = 42, isHeader = true)
                        StatCell("SR", widthDp = 46, isHeader = true)
                    }
                    yetToBatPlayers.forEachIndexed { idx, player ->
                        val parsed = remember(player.name) { parsePlayerNameMarkers(player.name) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayerClick(player.playerId, player.name) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = parsed.cleanName,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    ),
                                    color = cardTheme.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                parsed.leadership?.let { role ->
                                    LeadershipBadge(role = role)
                                }
                                SquadSkillIcon(skill = player.skill, size = 14.dp)
                            }
                            StatCell(player.average, widthDp = 42)
                            StatCell(player.strikeRate, widthDp = 46)
                        }
                        if (idx < yetToBatPlayers.lastIndex) {
                            HorizontalDivider(color = cardTheme.subtleBorder.copy(alpha = 0.6f), thickness = 0.5.dp)
                        }
                    }
                }

                // Total row
                if (inning.totalRuns != null) {
                    HorizontalDivider(color = cardTheme.subtleBorder, thickness = 0.8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardTheme.surfaceHigh.copy(alpha = 0.75f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = cardTheme.primaryText
                        )
                        val totalText = buildString {
                            append(inning.totalRuns)
                            if (inning.totalWickets != null) append("-${inning.totalWickets}")
                            if (inning.totalOvers != null) append(" (${inning.totalOvers} ov)")
                            if (inning.runRate != null) {
                                append("  •  RR ${String.format(Locale.US, "%.2f", inning.runRate)}")
                            }
                        }
                        Text(
                            text = totalText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = cardTheme.accent
                        )
                    }
                }
            }
        }

        // Bowling Table
        if (inning.bowling.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardTheme.background)
                    .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardTheme.surfaceHigh)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BOWLER",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = cardTheme.secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    StatCell("O", widthDp = 34, isHeader = true)
                    StatCell("M", widthDp = 26, isHeader = true)
                    StatCell("R", widthDp = 32, isHeader = true)
                    StatCell("W", widthDp = 28, isHeader = true)
                    StatCell("ECON", widthDp = 44, isHeader = true)
                }

                val bowlerPerf = remember(inning.bowling) { classifyBowlerPerformance(inning.bowling) }
                inning.bowling.forEachIndexed { idx, row ->
                    val skill = remember(row.name, inning.batting) {
                        resolveBowlerSkill(row.name, inning.batting)
                    }
                    BowlingTableRow(
                        row = row,
                        skill = skill,
                        isCurrentBowler = idx == currentBowlerIdx,
                        isPurpleCap = idx == purpleCapIdx,
                        performance = bowlerPerf[idx] ?: BowlerPerformance.NEUTRAL,
                        onClick = { onPlayerClick(row.playerId, row.name) }
                    )
                    if (idx < inning.bowling.lastIndex) {
                        HorizontalDivider(color = cardTheme.subtleBorder.copy(alpha = 0.6f), thickness = 0.6.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BattingTableRow(
    row: BattingRow,
    activeRole: ActiveBatterRole?,
    onClick: () -> Unit
) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    val parsed = remember(row.name) { parsePlayerNameMarkers(row.name) }
    val retiredHurt = remember(row.dismissalText) { isRetiredHurt(row.dismissalText) }
    val milestone = remember(row.runs, row.balls, row.isNotOut, row.dismissalText) {
        resolveBattingMilestone(row.runs, row.balls, row.isNotOut, row.dismissalText)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = parsed.cleanName,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    ),
                    color = if (row.isNotOut) cardTheme.accent else cardTheme.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                parsed.leadership?.let { role ->
                    LeadershipBadge(role = role)
                }
                if (retiredHurt) {
                    RetiredHurtIcon(size = 13.dp)
                }
                milestone?.let { badge ->
                    BattingMilestoneIcon(badge = badge, size = 15.dp)
                }
                when (activeRole) {
                    ActiveBatterRole.ON_STRIKE -> OnStrikeBatterIcon(size = 17.dp)
                    ActiveBatterRole.NON_STRIKER -> NonStrikerBatterIcon(size = 17.dp)
                    null -> if (row.isNotOut) NonStrikerBatterIcon(size = 16.dp)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = row.dismissalText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = if (retiredHurt) androidx.compose.ui.graphics.Color(0xFFF87171) else cardTheme.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        StatCell(row.runs.toString(), widthDp = 32, bold = true)
        StatCell(row.balls.toString(), widthDp = 30)
        StatCell(row.fours.toString(), widthDp = 26)
        StatCell(row.sixes.toString(), widthDp = 26)
        StatCell(String.format(Locale.US, "%.1f", row.strikeRate), widthDp = 44)
    }
}

@Composable
private fun BowlingTableRow(
    row: BowlingRow,
    skill: BowlerSkill,
    isCurrentBowler: Boolean,
    isPurpleCap: Boolean = false,
    performance: BowlerPerformance = BowlerPerformance.NEUTRAL,
    onClick: () -> Unit
) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    val parsed = remember(row.name) { parsePlayerNameMarkers(row.name) }
    val perfColor = when (performance) {
        BowlerPerformance.BEST -> androidx.compose.ui.graphics.Color(0xFF22C55E)
        BowlerPerformance.EXPENSIVE -> androidx.compose.ui.graphics.Color(0xFFDC2626)
        BowlerPerformance.NEUTRAL -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = parsed.cleanName,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (isCurrentBowler || isPurpleCap || performance == BowlerPerformance.BEST) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = when (performance) {
                    BowlerPerformance.BEST -> androidx.compose.ui.graphics.Color(0xFF22C55E)
                    BowlerPerformance.EXPENSIVE -> cardTheme.primaryText
                    BowlerPerformance.NEUTRAL -> cardTheme.primaryText
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            parsed.leadership?.let { role ->
                LeadershipBadge(role = role)
            }
            if (isPurpleCap) {
                PurpleCapIcon(size = 15.dp)
            }
            BowlerSkillIcon(skill = skill, size = 15.dp)
            if (isCurrentBowler) {
                CurrentBowlerBallIcon(size = 12.dp)
            }
        }
        StatCell(String.format(Locale.US, "%.1f", row.overs), widthDp = 34, overrideColor = perfColor)
        StatCell(row.maidens.toString(), widthDp = 26, overrideColor = perfColor)
        StatCell(row.runs.toString(), widthDp = 32, overrideColor = perfColor)
        StatCell(
            row.wickets.toString(),
            widthDp = 28,
            bold = row.wickets > 0 || performance != BowlerPerformance.NEUTRAL,
            highlight = isPurpleCap || row.wickets >= 3,
            overrideColor = perfColor
        )
        StatCell(
            String.format(Locale.US, "%.1f", row.economy),
            widthDp = 44,
            bold = performance != BowlerPerformance.NEUTRAL,
            overrideColor = perfColor
        )
    }
}

@Composable
private fun StatCell(
    value: String,
    widthDp: Int,
    isHeader: Boolean = false,
    bold: Boolean = false,
    highlight: Boolean = false,
    overrideColor: androidx.compose.ui.graphics.Color? = null
) {
    val cardTheme = com.cricketlivescore.ui.theme.LocalCardTheme.current
    Text(
        text = value,
        style = if (isHeader) {
            MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
        } else {
            MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                fontFeatureSettings = "tnum"
            )
        },
        color = when {
            isHeader -> cardTheme.secondaryText
            overrideColor != null -> overrideColor
            highlight -> cardTheme.accent
            bold -> cardTheme.primaryText
            else -> cardTheme.secondaryText
        },
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.size(width = widthDp.dp, height = 18.dp)
    )
}

@Composable
private fun FallbackScorecardCard(
    notice: String,
    matchQuery: String,
    onOpenUrl: (String) -> Unit
) {
    val encoded = remember(matchQuery) {
        runCatching { URLEncoder.encode(matchQuery, "UTF-8") }.getOrDefault(matchQuery)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = notice,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onOpenUrl("https://www.google.com/search?q=espncricinfo+$encoded") },
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("ESPNcricinfo", color = FormatBlue, style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.size(4.dp))
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = FormatBlue, modifier = Modifier.size(13.dp))
            }
            OutlinedButton(
                onClick = { onOpenUrl("https://www.google.com/search?q=cricbuzz+$encoded") },
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Cricbuzz", color = LiveEmerald, style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.size(4.dp))
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun DetailInningSummaryCard(inning: InningScore) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(inning.cleanInningTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(buildInningMeta(inning), style = ScoreMetaStyle, color = TextSecondary)
        }
        Text(
            text = inning.formattedHyphenScore,
            style = ScoreDetailHeroStyle.copy(fontSize = 26.sp),
            color = TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun DetailInfoDivider() {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.padding(top = 2.dp).size(18.dp)
        )
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = TextPrimary
            )
        }
    }
}
