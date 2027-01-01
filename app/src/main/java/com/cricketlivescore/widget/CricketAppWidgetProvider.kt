// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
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
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Compact 3x1 dark OLED Android Home Screen AppWidget inspired by Cricinfo.
 *
 * Supports cycling through cached live/recent matches directly on the widget via
 * Previous (⌄) and Next (⌃) buttons (zero API calls), plus manual Refresh (↻)
 * keeping usage well within CricAPI's free 100 hits/day quota.
 */
class CricketAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = buildRemoteViews(context)
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV_MATCH -> cycleMatch(context, delta = -1)
            ACTION_NEXT_MATCH -> cycleMatch(context, delta = 1)
            ACTION_REFRESH_WIDGET -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val client = CricketApiClient(apiKey = BuildConfig.CRICKET_API_KEY)
                        when (val result = client.fetchCricScore()) {
                            is ApiResult.Success -> saveSnapshot(context, result.value.matches)
                            is ApiResult.Error -> {
                                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                prefs.edit().putString(KEY_ERROR_HEADER, "RETRY • OFFLINE").apply()
                            }
                        }
                        updateAllWidgets(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun cycleMatch(context: Context, delta: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = readSnapshotArray(prefs).length()
        if (count <= 1) return
        val current = prefs.getInt(KEY_CURRENT_INDEX, 0)
        val next = ((current + delta) % count + count) % count
        prefs.edit().putInt(KEY_CURRENT_INDEX, next).apply()
        updateAllWidgets(context)
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.cricketlivescore.widget.ACTION_REFRESH"
        const val ACTION_PREV_MATCH = "com.cricketlivescore.widget.ACTION_PREV"
        const val ACTION_NEXT_MATCH = "com.cricketlivescore.widget.ACTION_NEXT"

        private const val PREFS_NAME = "cricket_widget_prefs"
        private const val KEY_MATCHES_JSON = "matches_json"
        private const val KEY_CURRENT_INDEX = "current_index"
        private const val KEY_ERROR_HEADER = "error_header"
        private const val MAX_CACHED_MATCHES = 8

        /**
         * Stores up to [MAX_CACHED_MATCHES] active live/recent/upcoming matches locally
         * so users can cycle through them right on the 3x1 widget with zero extra API calls.
         */
        fun saveSnapshot(context: Context, matches: List<CricketMatch>) {
            val now = System.currentTimeMillis()
            val seenIds = mutableSetOf<String>()
            val prioritized = buildList<CricketMatch> {
                matches.filter { it.isActivelyLive(now) && seenIds.add(it.id) }.forEach(::add)
                matches.filter { it.lifecycle == MatchLifecycle.RESULT && seenIds.add(it.id) }.forEach(::add)
                matches.filter { it.lifecycle == MatchLifecycle.UPCOMING && seenIds.add(it.id) }.forEach(::add)
            }.take(MAX_CACHED_MATCHES)

            if (prioritized.isEmpty()) return

            val arr = JSONArray()
            prioritized.forEach { match ->
                val t1 = match.teams.getOrNull(0).orEmpty()
                val t2 = match.teams.getOrNull(1).orEmpty()
                val f1 = countryFlagEmoji(t1).orEmpty()
                val f2 = countryFlagEmoji(t2).orEmpty()
                val c1 = if (t1.isNotBlank()) match.shortCodeForTeam(t1) else "T1"
                val c2 = if (t2.isNotBlank()) match.shortCodeForTeam(t2) else "T2"
                val label1 = if (f1.isNotEmpty()) "$f1 $c1" else c1
                val label2 = if (f2.isNotEmpty()) "$f2 $c2" else c2

                val i1 = match.inningsForTeam(t1).lastOrNull()
                val i2 = match.inningsForTeam(t2).lastOrNull()

                val obj = JSONObject().apply {
                    put("isLive", match.lifecycle == MatchLifecycle.LIVE)
                    put("badge", match.lifecycle.badgeLabel)
                    put("format", match.displayFormatLabel)
                    put("t1Label", label1)
                    put("t1Score", i1?.formattedScore ?: "—")
                    put("t1Overs", i1?.takeIf { it.overs > 0.0 }?.let { "(${it.formattedOvers} ov)" }.orEmpty())
                    put("t2Label", label2)
                    put("t2Score", i2?.formattedScore ?: "—")
                    put("t2Overs", i2?.takeIf { it.overs > 0.0 }?.let { "(${it.formattedOvers} ov)" }.orEmpty())
                    put("leadIndex", determineLeadingTeamIndex(match, t1, t2, i1?.runs, i2?.runs))
                }
                arr.put(obj)
            }

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val currentIdx = prefs.getInt(KEY_CURRENT_INDEX, 0).coerceIn(0, arr.length() - 1)
            prefs.edit()
                .putString(KEY_MATCHES_JSON, arr.toString())
                .putInt(KEY_CURRENT_INDEX, currentIdx)
                .remove(KEY_ERROR_HEADER)
                .apply()

            updateAllWidgets(context)
        }

        private fun determineLeadingTeamIndex(
            match: CricketMatch,
            t1: String,
            t2: String,
            runs1: Int?,
            runs2: Int?
        ): Int {
            val s = match.status.lowercase(Locale.US)
            val n1 = t1.trim().lowercase(Locale.US)
            val n2 = t2.trim().lowercase(Locale.US)
            val c1 = if (t1.isNotBlank()) match.shortCodeForTeam(t1).lowercase(Locale.US) else ""
            val c2 = if (t2.isNotBlank()) match.shortCodeForTeam(t2).lowercase(Locale.US) else ""

            val winsOrLeads = s.contains(" won") || s.contains(" lead")
            if (winsOrLeads) {
                if (n1.isNotEmpty() && s.contains(n1)) return 0
                if (n2.isNotEmpty() && s.contains(n2)) return 1
                if (c1.isNotEmpty() && Regex("""\b${Regex.escape(c1)}\b""").containsMatchIn(s)) return 0
                if (c2.isNotEmpty() && Regex("""\b${Regex.escape(c2)}\b""").containsMatchIn(s)) return 1
            }

            if (runs1 != null && runs2 != null && runs1 != runs2) {
                return if (runs2 > runs1) 1 else 0
            }
            return -1
        }

        private fun readSnapshotArray(prefs: android.content.SharedPreferences): JSONArray {
            val raw = prefs.getString(KEY_MATCHES_JSON, null) ?: return JSONArray()
            return runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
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

            val arr = readSnapshotArray(prefs)
            val errHeader = prefs.getString(KEY_ERROR_HEADER, null)

            if (arr.length() > 0) {
                val idx = prefs.getInt(KEY_CURRENT_INDEX, 0).coerceIn(0, arr.length() - 1)
                val obj = arr.getJSONObject(idx)
                val isLive = obj.optBoolean("isLive", false)
                val badge = obj.optString("badge", "LIVE")
                val format = obj.optString("format", "ODI")
                val counter = if (arr.length() > 1) "  ${idx + 1}/${arr.length()}" else ""
                val headerText = errHeader ?: "$badge • $format$counter"

                views.setViewVisibility(R.id.widget_live_dot, if (isLive && errHeader == null) View.VISIBLE else View.GONE)
                views.setTextViewText(R.id.widget_header, headerText)
                views.setTextColor(
                    R.id.widget_header,
                    Color.parseColor(if (isLive && errHeader == null) "#F4F7FC" else "#9CA3AF")
                )

                val leadIndex = obj.optInt("leadIndex", -1)
                views.setTextViewText(R.id.widget_team1_label, obj.optString("t1Label", "TEAM 1"))
                views.setTextViewText(R.id.widget_team1_score, obj.optString("t1Score", "—"))
                views.setTextViewText(R.id.widget_team1_overs, obj.optString("t1Overs", ""))
                views.setViewVisibility(R.id.widget_team1_trophy, if (leadIndex == 0) View.VISIBLE else View.GONE)

                views.setTextViewText(R.id.widget_team2_label, obj.optString("t2Label", "TEAM 2"))
                views.setTextViewText(R.id.widget_team2_score, obj.optString("t2Score", "—"))
                views.setTextViewText(R.id.widget_team2_overs, obj.optString("t2Overs", ""))
                views.setViewVisibility(R.id.widget_team2_trophy, if (leadIndex == 1) View.VISIBLE else View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_live_dot, View.GONE)
                views.setTextViewText(R.id.widget_header, errHeader ?: "CRICKET LIVE")
                views.setTextColor(R.id.widget_header, Color.parseColor("#9CA3AF"))
                views.setTextViewText(R.id.widget_team1_label, "Open app or")
                views.setTextViewText(R.id.widget_team1_score, "—")
                views.setTextViewText(R.id.widget_team1_overs, "")
                views.setViewVisibility(R.id.widget_team1_trophy, View.GONE)
                views.setTextViewText(R.id.widget_team2_label, "tap refresh")
                views.setTextViewText(R.id.widget_team2_score, "—")
                views.setTextViewText(R.id.widget_team2_overs, "")
                views.setViewVisibility(R.id.widget_team2_trophy, View.GONE)
            }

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

            // Refresh (↻), Previous (⌄), Next (⌃) button PendingIntents
            views.setOnClickPendingIntent(
                R.id.widget_refresh_btn,
                broadcastPendingIntent(context, 101, ACTION_REFRESH_WIDGET)
            )
            views.setOnClickPendingIntent(
                R.id.widget_prev_btn,
                broadcastPendingIntent(context, 102, ACTION_PREV_MATCH)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next_btn,
                broadcastPendingIntent(context, 103, ACTION_NEXT_MATCH)
            )

            return views
        }

        private fun broadcastPendingIntent(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, CricketAppWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** Requests Android 8+ launcher to pin the compact 3x1 widget with one tap. */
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
