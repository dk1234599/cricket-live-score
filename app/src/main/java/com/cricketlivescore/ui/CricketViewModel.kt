// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketNewsRepository
import com.cricketlivescore.data.api.CricketReactionsRepository
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.model.NewsFeedResult
import com.cricketlivescore.data.model.ReactionFeedResult
import com.cricketlivescore.data.repository.CricketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private object EmptyNewsRepository : CricketNewsRepository {
    override suspend fun fetchNews(forceRefresh: Boolean): ApiResult<NewsFeedResult> =
        ApiResult.Success(NewsFeedResult(emptyList(), emptyList(), emptyList()))
}

private object EmptyReactionsRepository : CricketReactionsRepository {
    override suspend fun fetchReactions(forceRefresh: Boolean): ApiResult<ReactionFeedResult> =
        ApiResult.Success(ReactionFeedResult(emptyList(), emptyList(), emptyList()))
}

class CricketViewModel(
    private val repository: CricketRepository,
    private val newsRepository: CricketNewsRepository = EmptyNewsRepository,
    private val reactionsRepository: CricketReactionsRepository = EmptyReactionsRepository,
    private val onMatchesSynced: (List<CricketMatch>) -> Unit = {},
    private val timeFormatter: () -> String = ::defaultTimeLabel,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(CricketUiState(referenceTimeMillis = clockMillis()))
    val uiState: StateFlow<CricketUiState> = _uiState.asStateFlow()

    private var hasAttemptedNewsLoad = false
    private var hasAttemptedReactionsLoad = false

    init {
        refresh(isUserInitiated = false)
    }

    fun markIntroPlayed() {
        _uiState.update { it.copy(hasPlayedIntro = true) }
    }

    fun selectMainTab(tab: MainTab) {
        _uiState.update { it.copy(activeMainTab = tab) }
        if (tab == MainTab.NEWS && !hasAttemptedNewsLoad) {
            refreshNews(forceRefresh = false)
        }
        if (tab == MainTab.REACTIONS && !hasAttemptedReactionsLoad) {
            refreshReactions(forceRefresh = false)
        }
    }

    fun selectMatchesTab(tab: MatchesTab) {
        _uiState.update { it.copy(selectedMatchesTab = tab) }
    }

    fun selectCategoryFilter(filter: MatchCategoryFilter) {
        _uiState.update { it.copy(selectedCategoryFilter = filter) }
    }

    fun selectServer(server: DataSourceServer) {
        if (_uiState.value.selectedServer == server) return
        _uiState.update { it.copy(selectedServer = server) }
        refresh(isUserInitiated = true, forceRefresh = false)
    }

    fun openMatch(match: CricketMatch, initialTab: DetailTab = DetailTab.SCORECARD) {
        _uiState.update {
            it.copy(
                selectedMatch = match,
                selectedDetailTab = initialTab,
                selectedScorecard = null,
                scorecardError = null,
                isScorecardLoading = true
            )
        }
        loadScorecardForMatch(match, forceRefresh = false)
    }

    fun refreshScorecard() {
        val match = _uiState.value.selectedMatch ?: return
        loadScorecardForMatch(match, forceRefresh = true)
    }

    private fun loadScorecardForMatch(match: CricketMatch, forceRefresh: Boolean) {
        _uiState.update { it.copy(isScorecardLoading = true, scorecardError = null) }
        viewModelScope.launch {
            when (
                val result = repository.getMatchScorecard(
                    matchId = match.id,
                    isLive = match.lifecycle == MatchLifecycle.LIVE,
                    forceRefresh = forceRefresh
                )
            ) {
                is ApiResult.Success -> {
                    if (_uiState.value.selectedMatch?.id == match.id) {
                        _uiState.update {
                            it.copy(
                                selectedScorecard = result.value,
                                isScorecardLoading = false,
                                scorecardError = null,
                                quota = result.value.quota ?: it.quota
                            )
                        }
                    }
                }
                is ApiResult.Error -> {
                    if (_uiState.value.selectedMatch?.id == match.id) {
                        _uiState.update {
                            it.copy(
                                isScorecardLoading = false,
                                scorecardError = result.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun searchPlayers(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        _uiState.update {
            it.copy(
                isSearchingPlayers = true,
                playerSearchError = null,
                hasSearchedPlayers = true
            )
        }
        viewModelScope.launch {
            when (val result = repository.searchPlayers(clean)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            playerSearchResults = result.value,
                            isSearchingPlayers = false,
                            playerSearchError = null
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSearchingPlayers = false,
                            playerSearchError = result.error.message
                        )
                    }
                }
            }
        }
    }

    fun openPlayer(playerId: String, playerName: String) {
        _uiState.update {
            it.copy(
                selectedPlayerName = playerName,
                selectedPlayerProfile = null,
                playerError = null,
                isPlayerLoading = playerId.isNotBlank()
            )
        }
        if (playerId.isBlank()) {
            _uiState.update {
                it.copy(
                    isPlayerLoading = false,
                    playerError = "Detailed CricAPI stats ID unavailable for this player. Open external stats below."
                )
            }
            return
        }
        viewModelScope.launch {
            when (val result = repository.getPlayerInfo(playerId)) {
                is ApiResult.Success -> {
                    if (_uiState.value.selectedPlayerName == playerName) {
                        _uiState.update {
                            it.copy(
                                selectedPlayerProfile = result.value,
                                isPlayerLoading = false,
                                playerError = null
                            )
                        }
                    }
                }
                is ApiResult.Error -> {
                    if (_uiState.value.selectedPlayerName == playerName) {
                        _uiState.update {
                            it.copy(
                                isPlayerLoading = false,
                                playerError = result.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun dismissPlayerSheet() {
        _uiState.update {
            it.copy(
                selectedPlayerName = null,
                selectedPlayerProfile = null,
                isPlayerLoading = false,
                playerError = null
            )
        }
    }

    fun selectDetailTab(tab: DetailTab) {
        _uiState.update { it.copy(selectedDetailTab = tab) }
    }

    fun dismissMatchSheet() {
        _uiState.update {
            it.copy(
                selectedMatch = null,
                selectedScorecard = null,
                isScorecardLoading = false,
                scorecardError = null
            )
        }
    }

    fun dismissErrorBanner() {
        _uiState.update { current ->
            if (current.hasData) current.copy(error = null) else current
        }
    }

    fun refresh(isUserInitiated: Boolean = true, forceRefresh: Boolean = isUserInitiated) {
        val current = _uiState.value
        if (current.isRefreshing || (isUserInitiated && current.isInitialLoading)) return

        val server = current.selectedServer
        _uiState.update { state ->
            state.copy(
                isInitialLoading = !state.hasData && !isUserInitiated,
                isRefreshing = isUserInitiated || state.hasData,
                error = if (state.hasData) state.error else null
            )
        }

        viewModelScope.launch {
            when (val result = repository.getCurrentMatches(server = server, forceRefresh = forceRefresh)) {
                is ApiResult.Success -> {
                    val refreshedMatches = result.value.matches
                    onMatchesSynced(refreshedMatches)
                    val refreshedSelected = _uiState.value.selectedMatch?.let { currentSelected ->
                        refreshedMatches.firstOrNull { it.id == currentSelected.id }
                    }
                    _uiState.update {
                        it.copy(
                            matches = refreshedMatches,
                            selectedMatch = refreshedSelected,
                            isInitialLoading = false,
                            isRefreshing = false,
                            error = null,
                            quota = result.value.quota ?: it.quota,
                            activeSourceLabel = result.value.activeSourceLabel,
                            dataFromCache = result.value.fromCache,
                            lastUpdatedLabel = if (result.value.fromCache && it.lastUpdatedLabel != null) {
                                it.lastUpdatedLabel
                            } else {
                                timeFormatter()
                            },
                            referenceTimeMillis = clockMillis()
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isInitialLoading = false,
                            isRefreshing = false,
                            error = result.error,
                            referenceTimeMillis = clockMillis()
                        )
                    }
                }
            }
        }
    }

    fun refreshReactions(forceRefresh: Boolean = true) {
        val current = _uiState.value
        if (current.isReactionsLoading || current.isReactionsRefreshing) return
        hasAttemptedReactionsLoad = true

        _uiState.update { state ->
            state.copy(
                isReactionsLoading = !state.hasReactionsData,
                isReactionsRefreshing = state.hasReactionsData,
                reactionsError = if (state.hasReactionsData) state.reactionsError else null
            )
        }

        viewModelScope.launch {
            when (val result = reactionsRepository.fetchReactions(forceRefresh = forceRefresh)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            reactionItems = result.value.items,
                            reactionsFailedPlatforms = result.value.failedPlatforms,
                            isReactionsLoading = false,
                            isReactionsRefreshing = false,
                            reactionsError = null,
                            reactionsLastUpdatedLabel = timeFormatter()
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isReactionsLoading = false,
                            isReactionsRefreshing = false,
                            reactionsError = result.error.message
                        )
                    }
                }
            }
        }
    }

    fun refreshNews(forceRefresh: Boolean = true) {
        val current = _uiState.value
        if (current.isNewsLoading || current.isNewsRefreshing) return
        hasAttemptedNewsLoad = true

        _uiState.update { state ->
            state.copy(
                isNewsLoading = !state.hasNewsData,
                isNewsRefreshing = state.hasNewsData,
                newsError = if (state.hasNewsData) state.newsError else null
            )
        }

        viewModelScope.launch {
            when (val result = newsRepository.fetchNews(forceRefresh = forceRefresh)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            newsArticles = result.value.articles,
                            newsLoadedSources = result.value.loadedSources,
                            newsFailedSources = result.value.failedSources,
                            isNewsLoading = false,
                            isNewsRefreshing = false,
                            newsError = null,
                            newsLastUpdatedLabel = timeFormatter()
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isNewsLoading = false,
                            isNewsRefreshing = false,
                            newsError = result.error.message
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val repository: CricketRepository,
        private val newsRepository: CricketNewsRepository,
        private val reactionsRepository: CricketReactionsRepository,
        private val onMatchesSynced: (List<CricketMatch>) -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CricketViewModel(
                repository = repository,
                newsRepository = newsRepository,
                reactionsRepository = reactionsRepository,
                onMatchesSynced = onMatchesSynced
            ) as T
        }
    }
}

private fun defaultTimeLabel(): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date())
}
