package com.cricketlivescore.ui

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.model.NewsArticle
import com.cricketlivescore.data.model.QuotaInfo
import com.cricketlivescore.data.model.filterAndSortMatchesForTab
import com.cricketlivescore.data.model.sortMatchesSmartly

data class CricketUiState(
    val matches: List<CricketMatch> = emptyList(),
    val activeMainTab: MainTab = MainTab.HOME,
    val selectedMatchesTab: MatchesTab = MatchesTab.LIVE,
    val selectedCategoryFilter: MatchCategoryFilter = MatchCategoryFilter.ALL,
    val selectedServer: DataSourceServer = DataSourceServer.AUTO_MERGE,
    val activeSourceLabel: String? = null,
    val dataFromCache: Boolean = false,
    val selectedMatch: CricketMatch? = null,
    val selectedDetailTab: DetailTab = DetailTab.SCORECARD,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: ApiError? = null,
    val quota: QuotaInfo? = null,
    val lastUpdatedLabel: String? = null,
    val referenceTimeMillis: Long = System.currentTimeMillis(),
    // News state
    val newsArticles: List<NewsArticle> = emptyList(),
    val newsLoadedSources: List<String> = emptyList(),
    val newsFailedSources: List<String> = emptyList(),
    val isNewsLoading: Boolean = false,
    val isNewsRefreshing: Boolean = false,
    val newsError: String? = null,
    val newsLastUpdatedLabel: String? = null
) {
    val hasData: Boolean
        get() = matches.isNotEmpty()

    val hasNewsData: Boolean
        get() = newsArticles.isNotEmpty()

    /** Smartly sorted full list for Home screen: active LIVE first, then UPCOMING, then RECENT. */
    val smartSortedMatches: List<CricketMatch>
        get() = sortMatchesSmartly(matches, referenceTimeMillis)

    /** Top featured matches for the swipeable Home carousel (max 6). */
    val featuredCarouselMatches: List<CricketMatch>
        get() {
            val activeLive = smartSortedMatches.filter { it.isActivelyLive(referenceTimeMillis) }
            if (activeLive.isNotEmpty()) return activeLive.take(6)
            return smartSortedMatches.take(5)
        }

    /** Matches shown inside the active Matches sub-tab and category chip filter. */
    val matchesTabItems: List<CricketMatch>
        get() = filterAndSortMatchesForTab(
            matches = matches,
            tab = selectedMatchesTab,
            categoryFilter = selectedCategoryFilter,
            nowMillis = referenceTimeMillis
        )

    /** Match counts per sub-tab (Live, Recent, Scheduled) ignoring the category chip. */
    val countsByMatchesTab: Map<MatchesTab, Int>
        get() = MatchesTab.entries.associateWith { tab ->
            filterAndSortMatchesForTab(
                matches = matches,
                tab = tab,
                categoryFilter = MatchCategoryFilter.ALL,
                nowMillis = referenceTimeMillis
            ).size
        }

    /** Match counts per category chip inside the currently selected Matches sub-tab. */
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
