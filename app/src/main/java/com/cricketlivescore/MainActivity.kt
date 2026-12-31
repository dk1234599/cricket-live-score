package com.cricketlivescore

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.api.CricketNewsClient
import com.cricketlivescore.data.repository.NetworkCricketRepository
import com.cricketlivescore.ui.CricketViewModel
import com.cricketlivescore.ui.LiveScoresScreen
import com.cricketlivescore.ui.theme.CricketLiveScoreTheme

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        NetworkCricketRepository(
            apiClient = CricketApiClient(
                apiKey = BuildConfig.CRICKET_API_KEY
            )
        )
    }

    private val newsRepository by lazy {
        CricketNewsClient()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            CricketLiveScoreTheme {
                val viewModel: CricketViewModel = viewModel(
                    factory = CricketViewModel.Factory(
                        repository = repository,
                        newsRepository = newsRepository
                    )
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LiveScoresScreen(
                    uiState = uiState,
                    onSelectMainTab = viewModel::selectMainTab,
                    onSelectMatchesTab = viewModel::selectMatchesTab,
                    onSelectCategoryFilter = viewModel::selectCategoryFilter,
                    onSelectServer = viewModel::selectServer,
                    onSearchPlayers = viewModel::searchPlayers,
                    onPlayerClick = viewModel::openPlayer,
                    onDismissPlayerSheet = viewModel::dismissPlayerSheet,
                    onRefresh = { viewModel.refresh(isUserInitiated = true, forceRefresh = true) },
                    onRefreshNews = { viewModel.refreshNews(forceRefresh = true) },
                    onRefreshScorecard = viewModel::refreshScorecard,
                    onOpenMatch = viewModel::openMatch,
                    onSelectDetailTab = viewModel::selectDetailTab,
                    onDismissSheet = viewModel::dismissMatchSheet,
                    onDismissErrorBanner = viewModel::dismissErrorBanner
                )
            }
        }
    }
}
