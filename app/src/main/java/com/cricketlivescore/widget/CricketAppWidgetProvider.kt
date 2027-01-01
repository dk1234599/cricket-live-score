package com.cricketlivescore.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.cricketlivescore.BuildConfig
import com.cricketlivescore.MainActivity
import com.cricketlivescore.R
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.ui.components.countryFlagEmoji
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Pinnable dark OLED Android Home Screen widget showing the top live (or latest) cricket match.
 *
 * Uses strictly manual refresh (`updatePeriodMillis="0"`) so it never burns the 100 hits/day free quota.
 */
class CricketAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val client = CricketApiClient(apiKey = BuildConfig.CRICKET_API_KEY)
                    when (val result = client.fetchCricScore()) {
                        is ApiResult.Success -> {
                            saveSnapshot(context, result.value.matches)
                        }
                        is ApiResult.Error -> {
                            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            prefs.edit().putString(KEY_STATUS, result.error.message.take(64)).apply()
                        }
                    }
                    updateAllWidgets(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.cricketlivescore.widget.ACTION_REFRESH"
        private const val PREFS_NAME = "cricket_widget_prefs"
        private const val KEY_HEADER = "header"
        private const val KEY_IS_LIVE = "is_live"
        private const val KEY_TEAM1_LABEL = "t1_label"
        private const val KEY_TEAM1_SCORE = "t1_score"
        private const val KEY_TEAM2_LABEL = "t2_label"
        private const val KEY_TEAM2_SCORE = "t2_score"
        private const val KEY_STATUS = "status"

        /** Saves the top active live (or latest) match to SharedPreferences and refreshes any placed widgets. */
        fun saveSnapshot(context: Context, matches: List<CricketMatch>) {
            val now = System.currentTimeMillis()
            val pick = matches.firstOrNull { it.isActivelyLive(now) }
                ?: matches.firstOrNull { it.lifecycle == MatchLifecycle.RESULT }
                ?: matches.firstOrNull()
                ?: return

            val t1 = pick.teams.getOrNull(0).orEmpty()
            val t2 = pick.teams.getOrNull(1).orEmpty()
            val f1 = countryFlagEmoji(t1).orEmpty()
            val f2 = countryFlagEmoji(t2).orEmpty()
            val c1 = if (t1.isNotBlank()) pick.shortCodeForTeam(t1) else "TEAM 1"
            val c2 = if (t2.isNotBlank()) pick.shortCodeForTeam(t2) else "TEAM 2"
            val label1 = if (f1.isNotEmpty()) "$f1 $c1" else c1
            val label2 = if (f2.isNotEmpty()) "$f2 $c2" else c2

            val i1 = pick.inningsForTeam(t1).lastOrNull()
            val i2 = pick.inningsForTeam(t2).lastOrNull()
            val s1 = i1?.formattedScoreWithOvers ?: "Yet to bat"
            val s2 = i2?.formattedScoreWithOvers ?: "Yet to bat"

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_HEADER, "${pick.displayFormatLabel}  •  ${pick.cardHeaderLine}")
                .putBoolean(KEY_IS_LIVE, pick.lifecycle == MatchLifecycle.LIVE)
                .putString(KEY_TEAM1_LABEL, label1)
                .putString(KEY_TEAM1_SCORE, s1)
                .putString(KEY_TEAM2_LABEL, label2)
                .putString(KEY_TEAM2_SCORE, s2)
                .putString(KEY_STATUS, pick.status)
                .apply()

            updateAllWidgets(context)
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CricketAppWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val views = buildRemoteViews(context)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget_cricket_live)

            val isLive = prefs.getBoolean(KEY_IS_LIVE, false)
            views.setViewVisibility(R.id.widget_live_dot, if (isLive) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_header, prefs.getString(KEY_HEADER, "CRICKET LIVE"))
            views.setTextViewText(R.id.widget_team1_label, prefs.getString(KEY_TEAM1_LABEL, "Cricket Live"))
            views.setTextViewText(R.id.widget_team1_score, prefs.getString(KEY_TEAM1_SCORE, "—"))
            views.setTextViewText(R.id.widget_team2_label, prefs.getString(KEY_TEAM2_LABEL, "Tap refresh"))
            views.setTextViewText(R.id.widget_team2_score, prefs.getString(KEY_TEAM2_SCORE, "—"))
            views.setTextViewText(
                R.id.widget_status,
                prefs.getString(KEY_STATUS, "Open app or tap refresh to load live scores")
            )
            views.setTextColor(
                R.id.widget_status,
                Color.parseColor(if (isLive) "#2EE59D" else "#4FD1C5")
            )

            // Tap widget body to launch MainActivity
            val openPending = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            // Tap refresh icon to run manual 1-hit update
            val refreshIntent = Intent(context, CricketAppWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                101,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

            return views
        }

        /** Requests Android 8+ launcher to pin the OLED widget to the home screen with one tap. */
        fun requestPinWidget(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CricketAppWidgetProvider::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(component, null, null)
            } else {
                Toast.makeText(
                    context,
                    "Add Cricket Live widget from your launcher's Widgets menu.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
