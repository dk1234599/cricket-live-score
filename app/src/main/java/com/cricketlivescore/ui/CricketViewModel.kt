package com.cricketlivescore.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.repository.CricketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Holds UI state for the redesigned Cricbuzz-inspired OLED Cricket Live app.
 *
 * Strictly performs a single initial load and manual refreshes only (no polling timers)
 * so usage stays comfortably within CricAPI's free 100 hits/day quota.
 */
class CricketViewModel(
    private val repository: CricketRepository,
    private val timeFormatter: () -> String = ::defaultTimeLabel,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(CricketUiState(referenceTimeMillis = clockMillis()))
    val uiState: StateFlow<CricketUiState> = _uiState.asStateFlow()

    init {
        refresh(isUserInitiated = false)
    }

    fun selectMainTab(tab: MainTab) {
        _uiState.update { it.copy(activeMainTab = tab) }
    }

    fun selectMatchesTab(tab: MatchesTab) {
        _uiState.update { it.copy(selectedMatchesTab = tab) }
    }

    fun selectCategoryFilter(filter: MatchCategoryFilter) {
        _uiState.update { it.copy(selectedCategoryFilter = filter) }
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

    fun refresh(isUserInitiated: Boolean = true) {
        val current = _uiState.value
        if (current.isRefreshing || (isUserInitiated && current.isInitialLoading)) return

        _uiState.update { state ->
            state.copy(
                isInitialLoading = !state.hasData && !isUserInitiated,
                isRefreshing = isUserInitiated || state.hasData,
                error = if (state.hasData) state.error else null
            )
        }

        viewModelScope.launch {
            when (val result = repository.getCurrentMatches()) {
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
                            lastUpdatedLabel = timeFormatter(),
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

    class Factory(
        private val repository: CricketRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CricketViewModel(repository) as T
        }
    }
}

private fun defaultTimeLabel(): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date())
}
