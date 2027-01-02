package com.cricketlivescore.ui

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.model.NewsArticle
import com.cricketlivescore.data.model.PlayerProfile
import com.cricketlivescore.data.model.PlayerSearchItem
import com.cricketlivescore.data.model.QuotaInfo
import com.cricketlivescore.data.model.ReactionItem
import com.cricketlivescore.data.model.ReactionPlatform
import com.cricketlivescore.data.model.filterAndSortMatchesForTab
import com.cricketlivescore.data.model.sortMatchesSmartly

data class CricketUiState(
    val matches: List<CricketMatch> = emptyList(),
    val activeMainTab: MainTab = MainTab.HOME,
    val hasPlayedIntro: Boolean = false,
    val selectedCardTheme: com.cricketlivescore.ui.theme.OledCardTheme =
        com.cricketlivescore.ui.theme.OledCardTheme.OBSIDIAN_EMERALD,
    val staticInfoByMatchId: Map<String, com.cricketlivescore.data.model.MatchStaticInfo> = emptyMap(),
    val marqueeResetToken: Int = 0,
    val selectedMatchesTab: MatchesTab = MatchesTab.LIVE,
    val selectedCategoryFilter: MatchCategoryFilter = MatchCategoryFilter.ALL,
    val selectedServer: DataSourceServer = DataSourceServer.AUTO_MERGE,
    val activeSourceLabel: String? = null,
    val activeKeySource: com.cricketlivescore.data.model.ActiveApiSource =
        com.cricketlivescore.data.model.ActiveApiSource.PRIMARY_KEY,
    val fallbackNotice: String? = null,
    val hasMoreMatches: Boolean = false,
    val nextOffset: Int = 0,
    val isLoadingMore: Boolean = false,
    val dataFromCache: Boolean = false,
    val selectedMatch: CricketMatch? = null,
    val selectedDetailTab: DetailTab = DetailTab.SCORECARD,
    // Full scorecard state
    val selectedScorecard: MatchScorecard? = null,
    val isScorecardLoading: Boolean = false,
    val scorecardError: String? = null,
    val selectedMatchSquad: com.cricketlivescore.data.model.MatchSquad? = null,
    // Live ball-by-ball commentary state (+ zero-API local score-diff commentary)
    val selectedCommentary: com.cricketlivescore.data.model.MatchCommentary? = null,
    val localCommentaryByMatchId: Map<String, List<com.cricketlivescore.data.model.CommentaryBall>> = emptyMap(),
    val latestScoreDeltas: Map<String, com.cricketlivescore.data.model.ScoreDeltaEvent> = emptyMap(),
    val isCommentaryLoading: Boolean = false,
    val commentaryError: String? = null,
    // Milestone & wicket pop-up event tracking (deduped so each event fires once)
    val seenMomentEventIds: Set<String> = emptySet(),
    val activeMatchMoments: Map<String, com.cricketlivescore.data.model.MatchMomentEvent> = emptyMap(),
    // Player search & profile state
    val playerSearchResults: List<PlayerSearchItem> = emptyList(),
    val isSearchingPlayers: Boolean = false,
    val playerSearchError: String? = null,
    val hasSearchedPlayers: Boolean = false,
    val selectedPlayerName: String? = null,
    val selectedPlayerProfile: PlayerProfile? = null,
    val knownPlayerProfiles: Map<String, PlayerProfile> = emptyMap(),
    val isPlayerLoading: Boolean = false,
    val playerError: String? = null,
    // Feed status
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: ApiError? = null,
    val quota: QuotaInfo? = null,
    val lastUpdatedLabel: String? = null,
    val referenceTimeMillis: Long = System.currentTimeMillis(),
    // Reactions state
    val reactionItems: List<ReactionItem> = emptyList(),
    val reactionsFailedPlatforms: List<ReactionPlatform> = emptyList(),
    val isReactionsLoading: Boolean = false,
    val isReactionsRefreshing: Boolean = false,
    val reactionsError: String? = null,
    val reactionsLastUpdatedLabel: String? = null,
    // News state
    val newsArticles: List<NewsArticle> = emptyList(),
    val newsLoadedSources: List<String> = emptyList(),
    val newsFailedSources: List<String> = emptyList(),
    val isNewsLoading: Boolean = false,
    val isNewsRefreshing: Boolean = false,
    val newsError: String? = null,
    val newsLastUpdatedLabel: String? = null,
    // Venue weather & 2-3h rain alert state (Open-Meteo, free, no API key)
    val selectedVenueWeather: com.cricketlivescore.data.model.VenueWeather? = null,
    val isWeatherLoading: Boolean = false,
    val weatherError: String? = null,
    val activeWeatherAlert: com.cricketlivescore.data.model.WeatherRainAlert? = null,
    val dismissedWeatherAlertKeys: Set<String> = emptySet(),
    // Permanent local archive stats
    val archivedMatchCount: Int = 0,
    val archivedScorecardCount: Int = 0
) {
    val hasData: Boolean
        get() = matches.isNotEmpty()

    val hasReactionsData: Boolean
        get() = reactionItems.isNotEmpty()

    val hasNewsData: Boolean
        get() = newsArticles.isNotEmpty()

    val smartSortedMatches: List<CricketMatch>
        get() = sortMatchesSmartly(matches, referenceTimeMillis)

    val featuredCarouselMatches: List<CricketMatch>
        get() {
            val activeLive = smartSortedMatches.filter { it.isActivelyLive(referenceTimeMillis) }
            if (activeLive.isNotEmpty()) return activeLive.take(6)
            return smartSortedMatches.take(5)
        }

    val matchesTabItems: List<CricketMatch>
        get() = filterAndSortMatchesForTab(
            matches = matches,
            tab = selectedMatchesTab,
            categoryFilter = selectedCategoryFilter,
            nowMillis = referenceTimeMillis
        )

    val countsByMatchesTab: Map<MatchesTab, Int>
        get() = MatchesTab.entries.associateWith { tab ->
            filterAndSortMatchesForTab(
                matches = matches,
                tab = tab,
                categoryFilter = MatchCategoryFilter.ALL,
                nowMillis = referenceTimeMillis
            ).size
        }

    val countsByCategoryFilter: Map<MatchCategoryFilter, Int>
        get() = MatchCategoryFilter.entries.associateWith { filter ->
            filterAndSortMatchesForTab(
                matches = matches,
                tab = selectedMatchesTab,
                categoryFilter = filter,
                nowMillis = referenceTimeMillis
            ).size
        }
}
