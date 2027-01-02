// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.VenueWeather
import com.cricketlivescore.data.model.WeatherConditionType
import com.cricketlivescore.data.model.WeatherRainAlert
import com.cricketlivescore.ui.theme.LocalCardTheme
import kotlinx.coroutines.delay
import java.util.Locale

private val RainAmber = Color(0xFFF59E0B)
private val RainAmberBg = Color(0xFF2B1E08)
private val RainBlue = Color(0xFF38BDF8)

/**
 * Clean OLED card displaying live venue weather from Open-Meteo (free, no API key):
 * Temperature (°C), Humidity (%), Cloud Cover / Sunlight (UV / Day-Night), Wind Speed (km/h),
 * and next 3-hour rain risk indicator.
 */
@Composable
fun VenueWeatherCard(
    weather: VenueWeather?,
    isLoading: Boolean,
    error: String?,
    modifier: Modifier = Modifier
) {
    val cardTheme = LocalCardTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardTheme.background)
            .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LIVE VENUE WEATHER",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                ),
                color = cardTheme.secondaryText
            )
            if (weather != null) {
                Text(
                    text = weather.city,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = cardTheme.accent
                )
            }
        }

        when {
            isLoading && weather == null -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = cardTheme.accent
                    )
                    Text(
                        text = "Fetching Open-Meteo weather…",
                        style = MaterialTheme.typography.bodySmall,
                        color = cardTheme.secondaryText
                    )
                }
            }

            weather != null -> {
                val (icon, tint) = weatherIconAndTint(weather.condition, weather.isDay)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tint.copy(alpha = 0.16f))
                                .border(1.dp, tint.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = weather.condition.label,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", weather.temperatureC)}°C",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = cardTheme.primaryText
                            )
                            Text(
                                text = "${weather.condition.label} • ${if (weather.isDay) "Daylight" else "Night"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = cardTheme.secondaryText
                            )
                        }
                    }

                    val rainRiskColor = if (weather.maxRainChanceNext3h >= 40) RainAmber else cardTheme.accent
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Rain (3h): ${weather.maxRainChanceNext3h}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = rainRiskColor
                        )
                        weather.uvIndex?.let { uv ->
                            Text(
                                text = "UV ${String.format(Locale.US, "%.1f", uv)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = cardTheme.secondaryText
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherMetricPill(
                        icon = Icons.Rounded.WaterDrop,
                        label = "Humidity",
                        value = "${weather.humidityPercent}%",
                        tint = RainBlue,
                        modifier = Modifier.weight(1f)
                    )
                    WeatherMetricPill(
                        icon = Icons.Rounded.Cloud,
                        label = "Clouds",
                        value = "${weather.cloudCoverPercent}%",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.weight(1f)
                    )
                    WeatherMetricPill(
                        icon = Icons.Rounded.Air,
                        label = "Wind",
                        value = "${String.format(Locale.US, "%.0f", weather.windSpeedKmh)} km/h",
                        tint = cardTheme.accent,
                        modifier = Modifier.weight(1f)
                    )
                }

                weather.rainAlert?.let { alert ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RainAmberBg)
                            .border(0.8.dp, RainAmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thunderstorm,
                            contentDescription = null,
                            tint = RainAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = alert.message,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color(0xFFFDE68A)
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = error ?: "Live weather unavailable for this venue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cardTheme.secondaryText
                )
            }
        }
    }
}

@Composable
private fun WeatherMetricPill(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val cardTheme = LocalCardTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(cardTheme.surfaceHigh)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = cardTheme.primaryText,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = cardTheme.secondaryText,
            maxLines = 1
        )
    }
}

/**
 * Floating/flying auto-dismissible in-app weather alert pill predicting rain or heavy clouds
 * 2–3 hours ahead at a live cricket venue.
 */
@Composable
fun FloatingWeatherAlertBanner(
    alert: WeatherRainAlert?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(alert?.alertKey) {
        if (alert != null) {
            delay(7500L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = alert != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        if (alert != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RainAmberBg)
                    .border(1.2.dp, RainAmber, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(RainAmber.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thunderstorm,
                        contentDescription = null,
                        tint = RainAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = alert.message,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 15.sp
                    ),
                    color = Color(0xFFFDE68A),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss weather alert",
                    tint = Color(0xFFFDE68A),
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                )
            }
        }
    }
}

private fun weatherIconAndTint(condition: WeatherConditionType, isDay: Boolean): Pair<ImageVector, Color> =
    when (condition) {
        WeatherConditionType.CLEAR -> if (isDay) Icons.Rounded.WbSunny to Color(0xFFFACC15) else Icons.Rounded.NightlightRound to Color(0xFF93C5FD)
        WeatherConditionType.CLOUDY -> Icons.Rounded.Cloud to Color(0xFFCBD5E1)
        WeatherConditionType.FOG -> Icons.Rounded.Cloud to Color(0xFF94A3B8)
        WeatherConditionType.DRIZZLE -> Icons.Rounded.Grain to RainBlue
        WeatherConditionType.RAIN -> Icons.Rounded.WaterDrop to RainBlue
        WeatherConditionType.STORM -> Icons.Rounded.Thunderstorm to RainAmber
        WeatherConditionType.SNOW -> Icons.Rounded.Grain to Color.White
    }
