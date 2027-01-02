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
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val themePreferences: com.cricketlivescore.ui.theme.CardThemePreferences =
        com.cricketlivescore.ui.theme.InMemoryCardThemePreferences(),
    private val weatherRepository: com.cricketlivescore.data.api.WeatherRepository =
        com.cricketlivescore.data.api.NoOpWeatherRepository,
    private val onWeatherRainAlert: (com.cricketlivescore.data.model.WeatherRainAlert) -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CricketUiState(
            referenceTimeMillis = clockMillis(),
            selectedCardTheme = themePreferences.loadTheme(),
            staticInfoByMatchId = repository.getAllStaticMatchInfo(),
            marqueeResetToken = 1,
            archivedMatchCount = repository.getArchivedMatchCount(),
            archivedScorecardCount = repository.getArchivedScorecardCount()
        )
    )
    val uiState: StateFlow<CricketUiState> = _uiState.asStateFlow()

    private val scoreSnapshotsByMatchId = mutableMapOf<String, com.cricketlivescore.data.model.ScoreSnapshot>()
    private var diffSequence = 0L
    private var hasAttemptedNewsLoad = false
    private var hasAttemptedReactionsLoad = false

    init {
        refresh(isUserInitiated = false)
    }

    fun selectCardTheme(theme: com.cricketlivescore.ui.theme.OledCardTheme) {
        themePreferences.saveTheme(theme)
        _uiState.update { it.copy(selectedCardTheme = theme) }
    }

    fun cycleCardTheme() {
        val next = _uiState.value.selectedCardTheme.next()
        selectCardTheme(next)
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
                isScorecardLoading = true,
                selectedMatchSquad = null,
                selectedCommentary = null,
                commentaryError = null,
                isCommentaryLoading = initialTab == DetailTab.COMMENTARY || initialTab == DetailTab.LIVE_ANIMATION,
                selectedVenueWeather = null,
                weatherError = null,
                isWeatherLoading = false
            )
        }
        loadScorecardForMatch(match, forceRefresh = false)
        loadWeatherForVenue(match.id, match.venue, isLiveMatch = match.lifecycle == MatchLifecycle.LIVE)
        if (initialTab == DetailTab.COMMENTARY || initialTab == DetailTab.LIVE_ANIMATION) {
            loadCommentaryForMatch(match, forceRefresh = false)
        }
    }

    fun dismissWeatherAlert() {
        _uiState.update { state ->
            val key = state.activeWeatherAlert?.alertKey
            state.copy(
                activeWeatherAlert = null,
                dismissedWeatherAlertKeys = if (key != null) state.dismissedWeatherAlertKeys + key else state.dismissedWeatherAlertKeys
            )
        }
    }

    private fun loadWeatherForVenue(matchId: String, venue: String, isLiveMatch: Boolean) {
        val cleanVenue = venue.trim()
        if (cleanVenue.isEmpty() || cleanVenue.equals("Venue TBD", ignoreCase = true)) return
        _uiState.update { it.copy(isWeatherLoading = true, weatherError = null) }
        viewModelScope.launch {
            when (val result = weatherRepository.getWeatherForVenue(cleanVenue)) {
                is ApiResult.Success -> {
                    val weather = result.value
                    val alert = weather.rainAlert?.takeIf { isLiveMatch }
                    _uiState.update { state ->
                        val nextAlert = if (alert != null && alert.alertKey !in state.dismissedWeatherAlertKeys) {
                            alert
                        } else {
                            state.activeWeatherAlert
                        }
                        if (state.selectedMatch?.id == matchId) {
                            state.copy(
                                selectedVenueWeather = weather,
                                isWeatherLoading = false,
                                weatherError = null,
                                activeWeatherAlert = nextAlert
                            )
                        } else {
                            state.copy(activeWeatherAlert = nextAlert)
                        }
                    }
                    if (alert != null && alert.alertKey !in _uiState.value.dismissedWeatherAlertKeys) {
                        onWeatherRainAlert(alert)
                    }
                }
                is ApiResult.Error -> {
                    if (_uiState.value.selectedMatch?.id == matchId) {
                        _uiState.update {
                            it.copy(
                                isWeatherLoading = false,
                                weatherError = result.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun refreshScorecard() {
        val match = _uiState.value.selectedMatch ?: return
        loadScorecardForMatch(match, forceRefresh = true)
    }

    fun refreshCommentary() {
        val match = _uiState.value.selectedMatch ?: return
        loadCommentaryForMatch(match, forceRefresh = true)
    }

    fun dismissMatchMoment(matchId: String) {
        _uiState.update { state ->
            if (!state.activeMatchMoments.containsKey(matchId)) return@update state
            state.copy(activeMatchMoments = state.activeMatchMoments - matchId)
        }
    }

    private fun recordMomentEvents(
        matchId: String,
        candidates: List<com.cricketlivescore.data.model.MatchMomentEvent>
    ) {
        if (candidates.isEmpty()) return
        _uiState.update { state ->
            val fresh = candidates.firstOrNull { it.eventId !in state.seenMomentEventIds }
                ?: return@update state
            // Mark all candidate IDs from this batch as seen so they don't chain-spam later
            val nextSeen = state.seenMomentEventIds + candidates.map { it.eventId }
            val nextActive = state.activeMatchMoments + (matchId to fresh)
            state.copy(seenMomentEventIds = nextSeen, activeMatchMoments = nextActive)
        }
    }

    private fun processScoreSnapshot(
        match: CricketMatch,
        scorecard: com.cricketlivescore.data.model.MatchScorecard?
    ) {
        val currentSnap = com.cricketlivescore.data.model.buildScoreSnapshot(match, scorecard) ?: return
        val prevSnap = scoreSnapshotsByMatchId[match.id]
        // Only advance snapshot when newer or on first observation
        val isNewerOrEqual = prevSnap == null ||
            currentSnap.inningIndex > prevSnap.inningIndex ||
            (currentSnap.inningIndex == prevSnap.inningIndex &&
                (currentSnap.runs >= prevSnap.runs || currentSnap.wickets >= prevSnap.wickets || currentSnap.balls >= prevSnap.balls))
        if (!isNewerOrEqual) return

        scoreSnapshotsByMatchId[match.id] = currentSnap
        val delta = com.cricketlivescore.data.model.diffScoreSnapshots(
            previous = prevSnap,
            current = currentSnap,
            sequenceId = ++diffSequence
        ) ?: return

        _uiState.update { state ->
            val existingLocal = state.localCommentaryByMatchId[match.id].orEmpty()
            val nextLocal = (listOf(delta.commentaryBall) + existingLocal).take(40)
            state.copy(
                localCommentaryByMatchId = state.localCommentaryByMatchId + (match.id to nextLocal),
                latestScoreDeltas = state.latestScoreDeltas + (match.id to delta),
                marqueeResetToken = if (delta.inningChanged) state.marqueeResetToken + 1 else state.marqueeResetToken
            )
        }
        delta.momentEvent?.let { ev ->
            recordMomentEvents(match.id, listOf(ev))
        }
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
                    // Cache static metadata (series, venue, umpires, referee, toss, weather) ONCE per match
                    val existingStatic = _uiState.value.staticInfoByMatchId[match.id]
                    val freshStatic = result.value.toStaticInfo(
                        fallbackSeries = match.seriesName,
                        fallbackVenue = match.venue
                    )
                    if (existingStatic == null ||
                        (existingStatic.tossSummary == null && freshStatic.tossSummary != null) ||
                        (existingStatic.umpires.isEmpty() && freshStatic.umpires.isNotEmpty()) ||
                        (existingStatic.matchReferee == null && freshStatic.matchReferee != null)
                    ) {
                        val mergedStatic = com.cricketlivescore.data.model.MatchStaticInfo(
                            matchId = match.id,
                            seriesName = freshStatic.seriesName ?: existingStatic?.seriesName,
                            venue = freshStatic.venue ?: existingStatic?.venue,
                            weather = freshStatic.weather ?: existingStatic?.weather,
                            umpires = if (freshStatic.umpires.isNotEmpty()) freshStatic.umpires else existingStatic?.umpires.orEmpty(),
                            matchReferee = freshStatic.matchReferee ?: existingStatic?.matchReferee,
                            tossSummary = freshStatic.tossSummary ?: existingStatic?.tossSummary
                        )
                        repository.saveStaticMatchInfo(mergedStatic)
                        _uiState.update {
                            it.copy(staticInfoByMatchId = it.staticInfoByMatchId + (match.id to mergedStatic))
                        }
                    }

                    if (match.lifecycle == MatchLifecycle.LIVE) {
                        processScoreSnapshot(match, result.value)
                    }

                    if (_uiState.value.selectedMatch?.id == match.id) {
                        _uiState.update {
                            it.copy(
                                selectedScorecard = result.value,
                                isScorecardLoading = false,
                                scorecardError = null,
                                quota = result.value.quota ?: it.quota,
                                archivedScorecardCount = repository.getArchivedScorecardCount()
                            )
                        }
                        val scVenue = result.value.venue?.trim()
                        if (_uiState.value.selectedVenueWeather == null &&
                            !scVenue.isNullOrEmpty() &&
                            !scVenue.equals(match.venue, ignoreCase = true)
                        ) {
                            loadWeatherForVenue(match.id, scVenue, match.lifecycle == MatchLifecycle.LIVE)
                        }
                        if (match.lifecycle == MatchLifecycle.LIVE) {
                            recordMomentEvents(
                                matchId = match.id,
                                candidates = com.cricketlivescore.data.model.detectMomentEventsFromScorecard(
                                    matchId = match.id,
                                    scorecard = result.value
                                )
                            )
                        }
                        if (_uiState.value.selectedMatchSquad == null &&
                            result.value.innings.any { it.yetToBat.isEmpty() }
                        ) {
                            launchSquadFetch(match.id)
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

    private fun launchSquadFetch(matchId: String) {
        viewModelScope.launch {
            val result = repository.getMatchSquad(matchId)
            if (result is ApiResult.Success && _uiState.value.selectedMatch?.id == matchId) {
                _uiState.update { it.copy(selectedMatchSquad = result.value) }
            }
        }
    }

    private fun loadCommentaryForMatch(match: CricketMatch, forceRefresh: Boolean) {
        _uiState.update { it.copy(isCommentaryLoading = true, commentaryError = null) }
        viewModelScope.launch {
            when (
                val result = repository.getMatchCommentary(
                    matchId = match.id,
                    isLive = match.lifecycle == MatchLifecycle.LIVE,
                    forceRefresh = forceRefresh
                )
            ) {
                is ApiResult.Success -> {
                    if (_uiState.value.selectedMatch?.id == match.id) {
                        _uiState.update {
                            it.copy(
                                selectedCommentary = result.value,
                                isCommentaryLoading = false,
                                commentaryError = null,
                                quota = result.value.quota ?: it.quota
                            )
                        }
                        if (match.lifecycle == MatchLifecycle.LIVE) {
                            recordMomentEvents(
                                matchId = match.id,
                                candidates = com.cricketlivescore.data.model.detectMomentEventsFromCommentary(
                                    matchId = match.id,
                                    commentary = result.value
                                )
                            )
                        }
                    }
                }
                is ApiResult.Error -> {
                    if (_uiState.value.selectedMatch?.id == match.id) {
                        _uiState.update {
                            it.copy(
                                isCommentaryLoading = false,
                                commentaryError = result.error.message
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
                    _uiState.update { state ->
                        val nextKnown = state.knownPlayerProfiles + (result.value.id to result.value)
                        if (state.selectedPlayerName == playerName) {
                            state.copy(
                                selectedPlayerProfile = result.value,
                                knownPlayerProfiles = nextKnown,
                                isPlayerLoading = false,
                                playerError = null
                            )
                        } else {
                            state.copy(knownPlayerProfiles = nextKnown)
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
        val currentMatch = _uiState.value.selectedMatch
        if ((tab == DetailTab.COMMENTARY || tab == DetailTab.LIVE_ANIMATION) && currentMatch != null &&
            _uiState.value.selectedCommentary == null && !_uiState.value.isCommentaryLoading
        ) {
            loadCommentaryForMatch(currentMatch, forceRefresh = false)
        }
    }

    fun dismissMatchSheet() {
        _uiState.update {
            it.copy(
                selectedMatch = null,
                selectedScorecard = null,
                selectedMatchSquad = null,
                isScorecardLoading = false,
                scorecardError = null,
                selectedCommentary = null,
                isCommentaryLoading = false,
                commentaryError = null,
                selectedVenueWeather = null,
                isWeatherLoading = false,
                weatherError = null
            )
        }
    }

    fun dismissErrorBanner() {
        _uiState.update { current ->
            if (current.hasData) current.copy(error = null) else current
        }
    }

    fun dismissFallbackNotice() {
        _uiState.update { it.copy(fallbackNotice = null) }
    }

    fun loadMoreMatches() {
        val current = _uiState.value
        if (current.isLoadingMore || !current.hasMoreMatches || current.isRefreshing) return
        val server = current.selectedServer
        val offset = current.nextOffset
        _uiState.update { it.copy(isLoadingMore = true) }

        viewModelScope.launch {
            when (val result = repository.loadMoreMatches(offset = offset, server = server)) {
                is ApiResult.Success -> {
                    val merged = result.value.matches
                    onMatchesSynced(merged)
                    _uiState.update {
                        it.copy(
                            matches = merged,
                            isLoadingMore = false,
                            hasMoreMatches = result.value.hasMore,
                            nextOffset = result.value.nextOffset,
                            quota = result.value.quota ?: it.quota,
                            activeSourceLabel = result.value.activeSourceLabel,
                            activeKeySource = result.value.activeKeySource
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            error = result.error
                        )
                    }
                }
            }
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
                    refreshedMatches.forEach { m ->
                        if (m.lifecycle == MatchLifecycle.LIVE) {
                            processScoreSnapshot(m, null)
                        }
                        val statusEvent = com.cricketlivescore.data.model.detectMomentEventFromStatus(m)
                        if (statusEvent != null) {
                            recordMomentEvents(m.id, listOf(statusEvent))
                        }
                    }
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
                            activeKeySource = result.value.activeKeySource,
                            fallbackNotice = result.value.fallbackNotice,
                            hasMoreMatches = result.value.hasMore,
                            nextOffset = result.value.nextOffset,
                            dataFromCache = result.value.fromCache,
                            lastUpdatedLabel = if (result.value.fromCache && it.lastUpdatedLabel != null) {
                                it.lastUpdatedLabel
                            } else {
                                timeFormatter()
                            },
                            referenceTimeMillis = clockMillis(),
                            archivedMatchCount = repository.getArchivedMatchCount(),
                            archivedScorecardCount = repository.getArchivedScorecardCount()
                        )
                    }
                    // Proactively check weather for the first live match (30-min cached per venue)
                    val firstLiveWithVenue = refreshedMatches.firstOrNull {
                        it.lifecycle == MatchLifecycle.LIVE &&
                            it.venue.isNotBlank() &&
                            !it.venue.equals("Venue TBD", ignoreCase = true)
                    }
                    if (firstLiveWithVenue != null && _uiState.value.selectedMatch == null) {
                        loadWeatherForVenue(firstLiveWithVenue.id, firstLiveWithVenue.venue, isLiveMatch = true)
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
        private val onMatchesSynced: (List<CricketMatch>) -> Unit = {},
        private val themePreferences: com.cricketlivescore.ui.theme.CardThemePreferences =
            com.cricketlivescore.ui.theme.InMemoryCardThemePreferences(),
        private val weatherRepository: com.cricketlivescore.data.api.WeatherRepository =
            com.cricketlivescore.data.api.NoOpWeatherRepository,
        private val onWeatherRainAlert: (com.cricketlivescore.data.model.WeatherRainAlert) -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CricketViewModel(
                repository = repository,
                newsRepository = newsRepository,
                reactionsRepository = reactionsRepository,
                onMatchesSynced = onMatchesSynced,
                themePreferences = themePreferences,
                weatherRepository = weatherRepository,
                onWeatherRainAlert = onWeatherRainAlert
            ) as T
        }
    }
}

private fun defaultTimeLabel(): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date())
}
