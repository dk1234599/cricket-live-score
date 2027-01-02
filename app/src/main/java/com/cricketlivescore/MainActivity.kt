// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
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
import com.cricketlivescore.data.api.CricketReactionsClient
import com.cricketlivescore.data.repository.NetworkCricketRepository
import com.cricketlivescore.ui.CricketViewModel
import com.cricketlivescore.ui.LiveScoresScreen
import com.cricketlivescore.ui.theme.CricketLiveScoreTheme
import com.cricketlivescore.widget.CricketAppWidgetProvider

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        val apiKeyManager = com.cricketlivescore.data.api.SharedPrefsApiKeyManager(
            context = applicationContext,
            primaryKey = BuildConfig.CRICKET_API_KEY,
            backupKey = BuildConfig.CRICKET_API_KEY_BACKUP
        )
        NetworkCricketRepository(
            apiClient = CricketApiClient(
                apiKey = BuildConfig.CRICKET_API_KEY,
                backupApiKey = BuildConfig.CRICKET_API_KEY_BACKUP,
                apiKeyManager = apiKeyManager
            ),
            localCache = com.cricketlivescore.data.repository.SharedPrefsLocalCricketCache(applicationContext),
            archive = com.cricketlivescore.data.repository.FilePermanentMatchArchive(applicationContext)
        )
    }

    private val newsRepository by lazy { CricketNewsClient() }
    private val reactionsRepository by lazy { CricketReactionsClient() }
    private val weatherRepository by lazy { com.cricketlivescore.data.api.OpenMeteoWeatherClient() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val appContext = applicationContext
            val viewModel: CricketViewModel = viewModel(
                factory = CricketViewModel.Factory(
                    repository = repository,
                    newsRepository = newsRepository,
                    reactionsRepository = reactionsRepository,
                    onMatchesSynced = { matches ->
                        CricketAppWidgetProvider.saveSnapshot(appContext, matches)
                    },
                    themePreferences = com.cricketlivescore.ui.theme.SharedPrefsCardThemePreferences(appContext),
                    weatherRepository = weatherRepository,
                    onWeatherRainAlert = { alert ->
                        com.cricketlivescore.utils.WeatherAlertNotifier.notifyOnce(appContext, alert)
                    }
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            CricketLiveScoreTheme(cardTheme = uiState.selectedCardTheme) {
                LiveScoresScreen(
                    uiState = uiState,
                    onIntroComplete = viewModel::markIntroPlayed,
                    onSelectCardTheme = viewModel::selectCardTheme,
                    onSelectMainTab = viewModel::selectMainTab,
                    onSelectMatchesTab = viewModel::selectMatchesTab,
                    onSelectCategoryFilter = viewModel::selectCategoryFilter,
                    onSelectServer = viewModel::selectServer,
                    onSearchPlayers = viewModel::searchPlayers,
                    onPlayerClick = viewModel::openPlayer,
                    onDismissPlayerSheet = viewModel::dismissPlayerSheet,
                    onRefresh = { viewModel.refresh(isUserInitiated = true, forceRefresh = true) },
                    onLoadMoreMatches = viewModel::loadMoreMatches,
                    onDismissFallbackNotice = viewModel::dismissFallbackNotice,
                    onRefreshReactions = { viewModel.refreshReactions(forceRefresh = true) },
                    onRefreshNews = { viewModel.refreshNews(forceRefresh = true) },
                    onRefreshScorecard = viewModel::refreshScorecard,
                    onRefreshCommentary = viewModel::refreshCommentary,
                    onDismissMatchMoment = viewModel::dismissMatchMoment,
                    onDismissWeatherAlert = viewModel::dismissWeatherAlert,
                    onOpenMatch = viewModel::openMatch,
                    onSelectDetailTab = viewModel::selectDetailTab,
                    onDismissSheet = viewModel::dismissMatchSheet,
                    onDismissErrorBanner = viewModel::dismissErrorBanner
                )
            }
        }
    }
}
