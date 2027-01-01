// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.cricketlivescore.BuildConfig
import com.cricketlivescore.MainActivity
import com.cricketlivescore.R
import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.ui.components.countryFlagEmoji
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Compact 3x1 dark OLED Android Home Screen AppWidget inspired by Cricinfo.
 *
 * Fixes reliable Refresh (↻), Previous (⌄), and Next (⌃) interactions with:
 * - Distinct PendingIntent requestCodes + unique data URIs + FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE
 * - Immediate "Updating..." UI feedback on tap
 * - Safe goAsync() + bounded timeout background fetch with cricScore -> currentMatches fallback
 * - Synchronous SharedPreferences.commit() before redrawing RemoteViews
 * - Hourly updatePeriodMillis alongside manual refresh (max 24 calls/day, quota-safe)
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

        // Trigger a gentle background refresh if data is missing or stale (> 10 minutes)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSync = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
        val isEmpty = readSnapshotArray(prefs).length() == 0
        val isStale = (System.currentTimeMillis() - lastSync) > AUTO_STALE_REFRESH_MS
        if (isEmpty || isStale) {
            refreshInBackground(context, showToast = false)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV_MATCH -> cycleMatch(context, delta = -1)
            ACTION_NEXT_MATCH -> cycleMatch(context, delta = 1)
            ACTION_REFRESH_WIDGET -> refreshInBackground(context, showToast = true)
        }
    }

    private fun refreshInBackground(context: Context, showToast: Boolean) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Immediately show "Updating..." state inside the widget before network call starts
        prefs.edit()
            .putBoolean(KEY_IS_UPDATING, true)
            .remove(KEY_ERROR_HEADER)
            .commit()
        updateAllWidgets(appContext)

        if (showToast) {
            postToast(appContext, "Updating live cricket score…")
        }

        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val client = CricketApiClient(
                    apiKey = BuildConfig.CRICKET_API_KEY,
                    httpClient = widgetOkHttpClient()
                )

                val fetchOutcome = withTimeoutOrNull(WIDGET_FETCH_TIMEOUT_MS) {
                    val primary = client.fetchCricScore()
                    when (primary) {
                        is ApiResult.Success -> {
                            if (primary.value.matches.isNotEmpty()) {
                                primary
                            } else {
                                client.fetchCurrentMatches(offset = 0)
                            }
                        }
                        is ApiResult.Error -> {
                            if (primary.error is ApiError.MissingApiKey ||
                                primary.error is ApiError.QuotaExceeded
                            ) {
                                primary
                            } else {
                                val fallback = client.fetchCurrentMatches(offset = 0)
                                if (fallback is ApiResult.Success) fallback else primary
                            }
                        }
                    }
                }

                when (fetchOutcome) {
                    is ApiResult.Success -> {
                        if (fetchOutcome.value.matches.isNotEmpty()) {
                            saveSnapshot(appContext, fetchOutcome.value.matches)
                        } else {
                            prefs.edit()
                                .putBoolean(KEY_IS_UPDATING, false)
                                .putString(KEY_ERROR_HEADER, "NO LIVE MATCHES")
                                .commit()
                        }
                    }
                    is ApiResult.Error -> {
                        val errLabel = when (fetchOutcome.error) {
                            is ApiError.MissingApiKey -> "NO API KEY"
                            is ApiError.QuotaExceeded -> "QUOTA LIMIT"
                            else -> "OFFLINE • RETRY"
                        }
                        prefs.edit()
                            .putBoolean(KEY_IS_UPDATING, false)
                            .putString(KEY_ERROR_HEADER, errLabel)
                            .commit()
                        if (showToast) {
                            postToast(appContext, fetchOutcome.error.message)
                        }
                    }
                    null -> {
                        prefs.edit()
                            .putBoolean(KEY_IS_UPDATING, false)
                            .putString(KEY_ERROR_HEADER, "TIMEOUT • RETRY")
                            .commit()
                    }
                }
            } catch (_: Throwable) {
                prefs.edit()
                    .putBoolean(KEY_IS_UPDATING, false)
                    .putString(KEY_ERROR_HEADER, "RETRY")
                    .commit()
            } finally {
                // Always clear updating flag and push fresh RemoteViews before finishing goAsync()
                prefs.edit().putBoolean(KEY_IS_UPDATING, false).commit()
                updateAllWidgets(appContext)
                runCatching { pendingResult.finish() }
            }
        }
    }

    private fun cycleMatch(context: Context, delta: Int) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = readSnapshotArray(prefs).length()
        if (count <= 1) {
            postToast(appContext, if (count == 0) "Tap refresh to load matches." else "Only 1 match cached.")
            updateAllWidgets(appContext)
            return
        }
        val current = prefs.getInt(KEY_CURRENT_INDEX, 0)
        val next = ((current + delta) % count + count) % count
        prefs.edit()
            .putInt(KEY_CURRENT_INDEX, next)
            .putBoolean(KEY_IS_UPDATING, false)
            .remove(KEY_ERROR_HEADER)
            .commit()
        updateAllWidgets(appContext)
    }

    private fun postToast(context: Context, message: String) {
        Handler(Looper.getMainLooper()).post {
            runCatching {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.cricketlivescore.widget.ACTION_REFRESH"
        const val ACTION_PREV_MATCH = "com.cricketlivescore.widget.ACTION_PREV"
        const val ACTION_NEXT_MATCH = "com.cricketlivescore.widget.ACTION_NEXT"

        const val REQUEST_CODE_OPEN = 100
        const val REQUEST_CODE_REFRESH = 101
        const val REQUEST_CODE_PREV = 102
        const val REQUEST_CODE_NEXT = 103

        private const val PREFS_NAME = "cricket_widget_prefs"
        private const val KEY_MATCHES_JSON = "matches_json"
        private const val KEY_CURRENT_INDEX = "current_index"
        private const val KEY_ERROR_HEADER = "error_header"
        private const val KEY_IS_UPDATING = "is_updating"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val MAX_CACHED_MATCHES = 8
        private const val AUTO_STALE_REFRESH_MS = 10L * 60L * 1000L
        private const val WIDGET_FETCH_TIMEOUT_MS = 8_500L

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun widgetOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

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

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevArr = readSnapshotArray(prefs)
            val prevIdx = prefs.getInt(KEY_CURRENT_INDEX, 0).coerceAtLeast(0)
            val prevMatchId = prevArr.optJSONObject(prevIdx)?.optString("id").orEmpty()

            val arr = JSONArray()
            var preservedIdx = -1
            prioritized.forEachIndexed { idx, match ->
                if (prevMatchId.isNotEmpty() && match.id == prevMatchId) {
                    preservedIdx = idx
                }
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
                    put("id", match.id)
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

            val nextIdx = if (preservedIdx >= 0) {
                preservedIdx
            } else {
                prevIdx.coerceIn(0, arr.length() - 1)
            }

            prefs.edit()
                .putString(KEY_MATCHES_JSON, arr.toString())
                .putInt(KEY_CURRENT_INDEX, nextIdx)
                .putLong(KEY_LAST_SYNC_MS, now)
                .putBoolean(KEY_IS_UPDATING, false)
                .remove(KEY_ERROR_HEADER)
                .commit()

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
            val isUpdating = prefs.getBoolean(KEY_IS_UPDATING, false)
            val errHeader = prefs.getString(KEY_ERROR_HEADER, null)

            if (arr.length() > 0) {
                val idx = prefs.getInt(KEY_CURRENT_INDEX, 0).coerceIn(0, arr.length() - 1)
                val obj = arr.getJSONObject(idx)
                val isLive = obj.optBoolean("isLive", false)
                val badge = obj.optString("badge", "LIVE")
                val format = obj.optString("format", "ODI")
                val counter = if (arr.length() > 1) "  ${idx + 1}/${arr.length()}" else ""

                val headerText = when {
                    isUpdating -> "Updating…"
                    errHeader != null -> errHeader
                    else -> "$badge • $format$counter"
                }

                views.setViewVisibility(
                    R.id.widget_live_dot,
                    if (isLive && !isUpdating && errHeader == null) View.VISIBLE else View.GONE
                )
                views.setTextViewText(R.id.widget_header, headerText)
                views.setTextColor(
                    R.id.widget_header,
                    Color.parseColor(
                        when {
                            isUpdating -> "#2EE59D"
                            isLive && errHeader == null -> "#F4F7FC"
                            else -> "#9CA3AF"
                        }
                    )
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
                views.setTextViewText(
                    R.id.widget_header,
                    when {
                        isUpdating -> "Updating…"
                        errHeader != null -> errHeader
                        else -> "CRICKET LIVE"
                    }
                )
                views.setTextColor(
                    R.id.widget_header,
                    Color.parseColor(if (isUpdating) "#2EE59D" else "#9CA3AF")
                )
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
                REQUEST_CODE_OPEN,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    data = Uri.parse("cricketlive://widget/open")
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            // Unique requestCodes + unique data URIs for Refresh (↻), Previous (⌄), Next (⌃)
            views.setOnClickPendingIntent(
                R.id.widget_refresh_btn,
                broadcastPendingIntent(context, REQUEST_CODE_REFRESH, ACTION_REFRESH_WIDGET)
            )
            views.setOnClickPendingIntent(
                R.id.widget_prev_btn,
                broadcastPendingIntent(context, REQUEST_CODE_PREV, ACTION_PREV_MATCH)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next_btn,
                broadcastPendingIntent(context, REQUEST_CODE_NEXT, ACTION_NEXT_MATCH)
            )

            return views
        }

        private fun broadcastPendingIntent(
            context: Context,
            requestCode: Int,
            action: String
        ): PendingIntent {
            val intent = Intent(context, CricketAppWidgetProvider::class.java).apply {
                this.action = action
                `package` = context.packageName
                data = Uri.parse("cricketlive://widget/$action")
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
