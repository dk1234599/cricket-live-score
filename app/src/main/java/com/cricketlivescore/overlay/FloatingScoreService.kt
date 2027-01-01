// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.cricketlivescore.BuildConfig
import com.cricketlivescore.MainActivity
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.ui.components.countryFlagEmoji
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Compact, draggable dark OLED floating pill overlay showing a pinned live cricket score.
 *
 * Strictly manual refresh (tapping the tiny refresh icon) to protect the 100 hits/day free quota.
 */
class FloatingScoreService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var titleTextView: TextView? = null
    private var scoreTextView: TextView? = null
    private var refreshButton: ImageButton? = null

    private var pinnedMatchId: String = ""
    private var pinnedFlagsLabel: String = ""
    private var isRefreshingOverlay = false

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val apiClient by lazy { CricketApiClient(apiKey = BuildConfig.CRICKET_API_KEY) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Enable 'Display over other apps' to pin live score.", Toast.LENGTH_LONG).show()
            stopSelf()
            return START_NOT_STICKY
        }

        pinnedMatchId = intent?.getStringExtra(EXTRA_MATCH_ID).orEmpty()
        pinnedFlagsLabel = intent?.getStringExtra(EXTRA_FLAGS_LABEL).orEmpty()
        val scoreLine = intent?.getStringExtra(EXTRA_SCORE_LINE).orEmpty()
        val oversLine = intent?.getStringExtra(EXTRA_OVERS_LINE).orEmpty()

        startForeground(NOTIFICATION_ID, buildNotification(pinnedFlagsLabel, scoreLine))

        if (overlayView == null) {
            createOverlayView()
        }
        updateOverlayText(pinnedFlagsLabel, scoreLine, oversLine)
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayView() {
        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#EE11141B"))
                setStroke(dp(1), Color.parseColor("#FF235C46"))
            }
            elevation = dp(8).toFloat()
        }

        // Live green dot
        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                marginEnd = dp(7)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF2EE59D"))
            }
        }
        root.addView(dot)

        // Text stack (Flags/teams + bold tabular score/overs)
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(8)
            }
        }

        titleTextView = TextView(this).apply {
            setTextColor(Color.parseColor("#FF98A3B5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
        }
        scoreTextView = TextView(this).apply {
            setTextColor(Color.parseColor("#FFF4F7FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            fontFeatureSettings = "tnum"
            maxLines = 1
        }
        textColumn.addView(titleTextView)
        textColumn.addView(scoreTextView)
        root.addView(textColumn)

        // Tiny manual refresh button
        refreshButton = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                marginEnd = dp(2)
            }
            setImageResource(android.R.drawable.ic_popup_sync)
            setColorFilter(Color.parseColor("#FF2EE59D"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF1A222E"))
            }
            setPadding(dp(5), dp(5), dp(5), dp(5))
            contentDescription = "Refresh pinned score"
            setOnClickListener { refreshPinnedMatch() }
        }
        root.addView(refreshButton)

        // Tiny close button
        val closeButton = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.parseColor("#FF98A3B5"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF1A222E"))
            }
            setPadding(dp(5), dp(5), dp(5), dp(5))
            contentDescription = "Close pinned score"
            setOnClickListener { stopSelf() }
        }
        root.addView(closeButton)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24)
            y = dp(120)
        }

        // Draggable touch handler; short tap opens MainActivity
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    overlayView?.let { windowManager?.updateViewLayout(it, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        runCatching { startActivity(openIntent) }
                    }
                    true
                }
                else -> false
            }
        }

        overlayView = root
        layoutParams = params
        windowManager?.addView(root, params)
    }

    private fun updateOverlayText(flagsLabel: String, scoreLine: String, oversLine: String) {
        titleTextView?.text = flagsLabel.ifBlank { "LIVE CRICKET" }
        scoreTextView?.text = buildString {
            append(scoreLine.ifBlank { "In progress" })
            if (oversLine.isNotBlank()) append(" ($oversLine)")
        }
    }

    private fun refreshPinnedMatch() {
        if (isRefreshingOverlay || pinnedMatchId.isBlank()) return
        isRefreshingOverlay = true
        refreshButton?.alpha = 0.4f

        serviceScope.launch {
            when (val result = apiClient.fetchCricScore()) {
                is ApiResult.Success -> {
                    val match = result.value.matches.firstOrNull { it.id == pinnedMatchId }
                    if (match != null) {
                        val summary = formatPinnedSummary(match)
                        updateOverlayText(summary.flagsLabel, summary.scoreLine, summary.oversLine)
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(NOTIFICATION_ID, buildNotification(summary.flagsLabel, summary.scoreLine))
                    } else {
                        Toast.makeText(this@FloatingScoreService, "Match no longer in live feed.", Toast.LENGTH_SHORT).show()
                    }
                }
                is ApiResult.Error -> {
                    Toast.makeText(this@FloatingScoreService, result.error.message, Toast.LENGTH_SHORT).show()
                }
            }
            isRefreshingOverlay = false
            refreshButton?.alpha = 1f
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pinned Live Score",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps your pinned live cricket score floating on screen"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, score: String): Notification {
        val openPending = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingScoreService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title.ifBlank { "Cricket Live Score" })
            .setContentText(score.ifBlank { "Live match pinned" })
            .setContentIntent(openPending)
            .addAction(
                Notification.Action.Builder(
                    null, "Unpin", stopPending
                ).build()
            )
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        overlayView?.let { runCatching { windowManager?.removeView(it) } }
        overlayView = null
        super.onDestroy()
    }

    data class PinnedSummary(
        val flagsLabel: String,
        val scoreLine: String,
        val oversLine: String
    )

    companion object {
        const val ACTION_STOP = "com.cricketlivescore.overlay.STOP"
        const val EXTRA_MATCH_ID = "extra_match_id"
        const val EXTRA_FLAGS_LABEL = "extra_flags_label"
        const val EXTRA_SCORE_LINE = "extra_score_line"
        const val EXTRA_OVERS_LINE = "extra_overs_line"
        private const val CHANNEL_ID = "pinned_live_score_channel"
        private const val NOTIFICATION_ID = 4041

        fun formatPinnedSummary(match: CricketMatch): PinnedSummary {
            val t1 = match.teams.getOrNull(0).orEmpty()
            val t2 = match.teams.getOrNull(1).orEmpty()
            val c1 = if (t1.isNotBlank()) match.shortCodeForTeam(t1) else ""
            val c2 = if (t2.isNotBlank()) match.shortCodeForTeam(t2) else ""
            val f1 = countryFlagEmoji(t1).orEmpty()
            val f2 = countryFlagEmoji(t2).orEmpty()

            val flagsLabel = buildString {
                if (f1.isNotEmpty()) append("$f1 ")
                append(c1)
                if (c2.isNotEmpty()) {
                    append(" vs ")
                    if (f2.isNotEmpty()) append("$f2 ")
                    append(c2)
                }
            }.trim()

            val latest = match.innings.lastOrNull()
            val scoreLine = latest?.formattedHyphenScore ?: match.status.take(20)
            val oversLine = latest?.takeIf { it.overs > 0.0 }?.formattedOvers.orEmpty()
            return PinnedSummary(flagsLabel, scoreLine, oversLine)
        }

        fun startForMatch(context: Context, match: CricketMatch) {
            val summary = formatPinnedSummary(match)
            val intent = Intent(context, FloatingScoreService::class.java).apply {
                putExtra(EXTRA_MATCH_ID, match.id)
                putExtra(EXTRA_FLAGS_LABEL, summary.flagsLabel)
                putExtra(EXTRA_SCORE_LINE, summary.scoreLine)
                putExtra(EXTRA_OVERS_LINE, summary.oversLine)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
