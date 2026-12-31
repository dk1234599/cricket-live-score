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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            CricketLiveScoreTheme {
                val viewModel: CricketViewModel = viewModel(
                    factory = CricketViewModel.Factory(repository)
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LiveScoresScreen(
                    uiState = uiState,
                    onSelectFilter = viewModel::selectFilter,
                    onRefresh = { viewModel.refresh(isUserInitiated = true) },
                    onMatchClick = viewModel::selectMatch,
                    onDismissSheet = { viewModel.selectMatch(null) },
                    onDismissErrorBanner = viewModel::dismissErrorBanner
                )
            }
        }
    }
}
