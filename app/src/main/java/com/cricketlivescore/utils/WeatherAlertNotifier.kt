// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cricketlivescore.R
import com.cricketlivescore.data.model.WeatherRainAlert

/**
 * Optional Android local notification emitter for 2–3 hour advance rain/cloud alerts.
 * Safely no-ops if POST_NOTIFICATIONS is not granted on Android 13+.
 */
object WeatherAlertNotifier {
    private const val CHANNEL_ID = "weather_alerts"
    private const val CHANNEL_NAME = "Venue Weather Alerts"
    private val notifiedKeys = mutableSetOf<String>()

    fun notifyOnce(context: Context, alert: WeatherRainAlert) {
        if (!notifiedKeys.add(alert.alertKey)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Advance rain and cloud cover alerts at live cricket venues"
                }
                manager.createNotificationChannel(channel)
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Rain Alert • ${alert.venueLabel}")
                .setContentText(alert.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(alert.alertKey.hashCode(), notification)
        }
    }
}
