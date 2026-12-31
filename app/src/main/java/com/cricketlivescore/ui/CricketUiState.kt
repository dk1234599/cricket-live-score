package com.cricketlivescore.ui

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.MatchFilter
import com.cricketlivescore.data.model.QuotaInfo

data class CricketUiState(
    val matches: List<CricketMatch> = emptyList(),
    val selectedFilter: MatchFilter = MatchFilter.ALL,
    val selectedMatch: CricketMatch? = null,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: ApiError? = null,
    val quota: QuotaInfo? = null,
    val lastUpdatedLabel: String? = null
) {
    val filteredMatches: List<CricketMatch>
        get() = matches.filter { selectedFilter.matches(it.format) }

    val countsByFilter: Map<MatchFilter, Int>
        get() = MatchFilter.entries.associateWith { filter ->
            matches.count { filter.matches(it.format) }
        }

    val hasData: Boolean
        get() = matches.isNotEmpty()
}
