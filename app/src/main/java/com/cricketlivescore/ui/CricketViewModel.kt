package com.cricketlivescore.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketNewsRepository
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DataSourceServer
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.model.NewsFeedResult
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

/**
 * Holds UI state for the Cricbuzz-inspired OLED Cricket Live app.
 *
 * Strictly performs manual refreshes (plus repository TTL caching) to stay within
 * CricAPI's free 100 hits/day quota. News RSS loads lazily on first visit to the News tab.
 */
class CricketViewModel(
    private val repository: CricketRepository,
    private val newsRepository: CricketNewsRepository = EmptyNewsRepository,
    private val timeFormatter: () -> String = ::defaultTimeLabel,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(CricketUiState(referenceTimeMillis = clockMillis()))
    val uiState: StateFlow<CricketUiState> = _uiState.asStateFlow()

    private var hasAttemptedNewsLoad = false

    init {
        refresh(isUserInitiated = false)
    }

    fun selectMainTab(tab: MainTab) {
        _uiState.update { it.copy(activeMainTab = tab) }
        if (tab == MainTab.NEWS && !hasAttemptedNewsLoad) {
            refreshNews(forceRefresh = false)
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
        // Uses repository cache first to avoid unnecessary quota hits when toggling servers
        refresh(isUserInitiated = true, forceRefresh = false)
    }

    fun openMatch(match: CricketMatch, initialTab: DetailTab = DetailTab.SCORECARD) {
        _uiState.update {
            it.copy(
                selectedMatch = match,
                selectedDetailTab = initialTab
            )
        }
    }

    fun selectDetailTab(tab: DetailTab) {
        _uiState.update { it.copy(selectedDetailTab = tab) }
    }

    fun dismissMatchSheet() {
        _uiState.update { it.copy(selectedMatch = null) }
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
        private val newsRepository: CricketNewsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CricketViewModel(
                repository = repository,
                newsRepository = newsRepository
            ) as T
        }
    }
}

private fun defaultTimeLabel(): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date())
}
