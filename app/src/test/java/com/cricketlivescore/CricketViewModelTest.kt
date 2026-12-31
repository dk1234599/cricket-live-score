package com.cricketlivescore

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchFilter
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.QuotaInfo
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
        override suspend fun getCurrentMatches(): ApiResult<MatchesResult> {
            callCount++
            return nextResult
        }
    }

    private val sampleMatches = listOf(
        CricketMatch(
            id = "t20-1",
            name = "India vs Australia",
            format = MatchFormat.T20I,
            rawMatchType = "t20",
            status = "Match in progress",
            venue = "Wankhede Stadium",
            date = "2026-12-31",
            teams = listOf("India", "Australia"),
            innings = listOf(InningScore(155, 4, 16.2, "India Inning 1")),
            lifecycle = MatchLifecycle.LIVE
        ),
        CricketMatch(
            id = "test-1",
            name = "England vs South Africa",
            format = MatchFormat.TEST,
            rawMatchType = "test",
            status = "Day 2: Tea",
            venue = "Newlands",
            date = "2026-12-30",
            teams = listOf("England", "South Africa"),
            innings = listOf(InningScore(312, 8, 92.0, "England Inning 1")),
            lifecycle = MatchLifecycle.LIVE
        ),
        CricketMatch(
            id = "odi-1",
            name = "New Zealand vs Pakistan",
            format = MatchFormat.ODI,
            rawMatchType = "odi",
            status = "New Zealand won by 5 wickets",
            venue = "Eden Park",
            date = "2026-12-29",
            teams = listOf("New Zealand", "Pakistan"),
            innings = emptyList(),
            lifecycle = MatchLifecycle.RESULT
        )
    )

    @Test
    fun init_loadsOnceAndSupportsFiltering() = runTest {
        val repo = FakeCricketRepository(
            ApiResult.Success(MatchesResult(sampleMatches, QuotaInfo(4, 100)))
        )
        val viewModel = CricketViewModel(repo, timeFormatter = { "16:30" })
        advanceUntilIdle()

        assertEquals(1, repo.callCount)
        assertFalse(viewModel.uiState.value.isInitialLoading)
        assertEquals(3, viewModel.uiState.value.filteredMatches.size)
        assertEquals("16:30", viewModel.uiState.value.lastUpdatedLabel)
        assertEquals(4, viewModel.uiState.value.quota?.hitsToday)

        viewModel.selectFilter(MatchFilter.T20I)
        assertEquals(1, viewModel.uiState.value.filteredMatches.size)
        assertEquals("t20-1", viewModel.uiState.value.filteredMatches[0].id)

        viewModel.selectFilter(MatchFilter.TEST)
        assertEquals(1, viewModel.uiState.value.filteredMatches.size)
        assertEquals("test-1", viewModel.uiState.value.filteredMatches[0].id)

        viewModel.selectFilter(MatchFilter.ODI)
        assertEquals(1, viewModel.uiState.value.filteredMatches.size)
        assertEquals("odi-1", viewModel.uiState.value.filteredMatches[0].id)

        viewModel.selectFilter(MatchFilter.ALL)
        assertEquals(3, viewModel.uiState.value.filteredMatches.size)
    }

    @Test
    fun refreshFailureWithExistingData_preservesMatchesAndShowsDismissibleError() = runTest {
        val repo = FakeCricketRepository(
            ApiResult.Success(MatchesResult(sampleMatches, QuotaInfo(99, 100)))
        )
        val viewModel = CricketViewModel(repo, timeFormatter = { "16:30" })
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

    @Test
    fun selectMatch_opensAndClosesDetailSheetState() = runTest {
        val repo = FakeCricketRepository(
            ApiResult.Success(MatchesResult(sampleMatches, null))
        )
        val viewModel = CricketViewModel(repo)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.selectedMatch)
        viewModel.selectMatch(sampleMatches[0])
        assertNotNull(viewModel.uiState.value.selectedMatch)
        assertEquals("t20-1", viewModel.uiState.value.selectedMatch?.id)

        viewModel.selectMatch(null)
        assertNull(viewModel.uiState.value.selectedMatch)
    }
}
