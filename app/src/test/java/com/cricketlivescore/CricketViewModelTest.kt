package com.cricketlivescore

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.DetailTab
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MainTab
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.model.QuotaInfo
import com.cricketlivescore.data.model.parseMatchTimestampMillis
import com.cricketlivescore.data.repository.CricketRepository
import com.cricketlivescore.ui.CricketViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CricketViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedNow = parseMatchTimestampMillis("2026-12-31T17:00:00", "2026-12-31")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeCricketRepository(
        var nextResult: ApiResult<MatchesResult>
    ) : CricketRepository {
        var callCount = 0
        override suspend fun getCurrentMatches(
            server: com.cricketlivescore.data.model.DataSourceServer,
            forceRefresh: Boolean
        ): ApiResult<MatchesResult> {
            callCount++
            return nextResult
        }
    }

    private val sampleMatches = listOf(
        CricketMatch(
            id = "t20-intl",
            name = "India vs Australia, 2nd T20I",
            format = MatchFormat.T20I,
            rawMatchType = "t20",
            status = "Match in progress",
            venue = "Wankhede Stadium",
            date = "2026-12-31",
            dateTimeGmt = "2026-12-31T14:00:00",
            seriesName = "Australia Tour of India",
            teams = listOf("India", "Australia"),
            teamShortCodes = emptyMap(),
            innings = listOf(InningScore(155, 4, 16.2, "India Inning 1")),
            lifecycle = MatchLifecycle.LIVE,
            category = MatchCategory.INTERNATIONAL,
            isWomen = false
        ),
        CricketMatch(
            id = "bbl-league",
            name = "Adelaide Strikers vs Melbourne Stars, 17th Match",
            format = MatchFormat.T20I,
            rawMatchType = "t20",
            status = "Stars won by 10 runs",
            venue = "Adelaide Oval",
            date = "2026-12-30",
            dateTimeGmt = "2026-12-30T08:00:00",
            seriesName = "Big Bash League",
            teams = listOf("Adelaide Strikers", "Melbourne Stars"),
            teamShortCodes = emptyMap(),
            innings = listOf(InningScore(167, 5, 20.0, "Melbourne Stars Inning 1")),
            lifecycle = MatchLifecycle.RESULT,
            category = MatchCategory.LEAGUE,
            isWomen = false
        ),
        CricketMatch(
            id = "women-upcoming",
            name = "India Women vs England Women, 1st ODI",
            format = MatchFormat.ODI,
            rawMatchType = "odi",
            status = "Match starts at 09:00 GMT",
            venue = "DY Patil Stadium",
            date = "2027-01-02",
            dateTimeGmt = "2027-01-02T09:00:00",
            seriesName = "Women's ODI Series",
            teams = listOf("India Women", "England Women"),
            teamShortCodes = emptyMap(),
            innings = emptyList(),
            lifecycle = MatchLifecycle.UPCOMING,
            category = MatchCategory.INTERNATIONAL,
            isWomen = true
        )
    )

    @Test
    fun init_loadsOnceAndSupportsTabsAndCategoryFilters() = runTest {
        val repo = FakeCricketRepository(
            ApiResult.Success(MatchesResult(sampleMatches, QuotaInfo(4, 100)))
        )
        val viewModel = CricketViewModel(
            repository = repo,
            timeFormatter = { "16:30" },
            clockMillis = { fixedNow }
        )
        advanceUntilIdle()

        assertEquals(1, repo.callCount)
        assertFalse(viewModel.uiState.value.isInitialLoading)
        assertEquals(MainTab.HOME, viewModel.uiState.value.activeMainTab)
        assertEquals(1, viewModel.uiState.value.featuredCarouselMatches.size)
        assertEquals("t20-intl", viewModel.uiState.value.featuredCarouselMatches[0].id)
        assertEquals("16:30", viewModel.uiState.value.lastUpdatedLabel)
        assertEquals(96, viewModel.uiState.value.quota?.remaining)

        // Switch to Matches tab and test sub-tabs + category chips
        viewModel.selectMainTab(MainTab.MATCHES)
        assertEquals(MainTab.MATCHES, viewModel.uiState.value.activeMainTab)
        assertEquals(listOf("t20-intl"), viewModel.uiState.value.matchesTabItems.map { it.id })

        viewModel.selectMatchesTab(MatchesTab.RECENT)
        viewModel.selectCategoryFilter(MatchCategoryFilter.LEAGUES)
        assertEquals(listOf("bbl-league"), viewModel.uiState.value.matchesTabItems.map { it.id })

        viewModel.selectMatchesTab(MatchesTab.SCHEDULED)
        viewModel.selectCategoryFilter(MatchCategoryFilter.WOMEN)
        assertEquals(listOf("women-upcoming"), viewModel.uiState.value.matchesTabItems.map { it.id })
    }

    @Test
    fun openMatch_setsRequestedDetailTabAndDismissClears() = runTest {
        val repo = FakeCricketRepository(
            ApiResult.Success(MatchesResult(sampleMatches, null))
        )
        val viewModel = CricketViewModel(repo, clockMillis = { fixedNow })
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.selectedMatch)
        viewModel.openMatch(sampleMatches[0], initialTab = DetailTab.INFO)
        assertNotNull(viewModel.uiState.value.selectedMatch)
        assertEquals(DetailTab.INFO, viewModel.uiState.value.selectedDetailTab)

        viewModel.selectDetailTab(DetailTab.SCORECARD)
        assertEquals(DetailTab.SCORECARD, viewModel.uiState.value.selectedDetailTab)

        viewModel.dismissMatchSheet()
        assertNull(viewModel.uiState.value.selectedMatch)
    }

    @Test
    fun refreshFailureWithExistingData_preservesMatchesAndShowsDismissibleError() = runTest {
        val repo = FakeCricketRepository(
            ApiResult.Success(MatchesResult(sampleMatches, QuotaInfo(99, 100)))
        )
        val viewModel = CricketViewModel(repo, timeFormatter = { "16:30" }, clockMillis = { fixedNow })
        advanceUntilIdle()

        repo.nextResult = ApiResult.Error(ApiError.QuotaExceeded("Daily quota reached"))
        viewModel.refresh(isUserInitiated = true)
        advanceUntilIdle()

        assertEquals(2, repo.callCount)
        assertEquals(3, viewModel.uiState.value.matches.size)
        assertTrue(viewModel.uiState.value.error is ApiError.QuotaExceeded)

        viewModel.dismissErrorBanner()
        assertNull(viewModel.uiState.value.error)
    }
}
