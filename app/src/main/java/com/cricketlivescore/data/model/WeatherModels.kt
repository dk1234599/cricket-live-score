// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.model

import java.util.Locale

enum class WeatherConditionType(val label: String) {
    CLEAR("Clear"),
    CLOUDY("Cloudy"),
    FOG("Hazy"),
    DRIZZLE("Drizzle"),
    RAIN("Rain"),
    STORM("Storm"),
    SNOW("Snow")
}

data class WeatherRainAlert(
    val venueLabel: String,
    val hoursAhead: Int,
    val maxPrecipitationProbability: Int,
    val message: String,
    val alertKey: String
)

data class VenueWeather(
    val venue: String,
    val city: String,
    val temperatureC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val cloudCoverPercent: Int,
    val uvIndex: Double?,
    val isDay: Boolean,
    val weatherCode: Int,
    val condition: WeatherConditionType,
    val maxRainChanceNext3h: Int,
    val rainAlert: WeatherRainAlert? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

fun mapWmoWeatherCode(code: Int): WeatherConditionType = when (code) {
    0, 1 -> WeatherConditionType.CLEAR
    2, 3 -> WeatherConditionType.CLOUDY
    45, 48 -> WeatherConditionType.FOG
    51, 53, 55, 56, 57 -> WeatherConditionType.DRIZZLE
    61, 63, 65, 66, 67, 80, 81, 82 -> WeatherConditionType.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherConditionType.SNOW
    95, 96, 99 -> WeatherConditionType.STORM
    else -> WeatherConditionType.CLOUDY
}

fun isRainOrStormWmoCode(code: Int): Boolean =
    code in 51..67 || code in 80..82 || code in 95..99

/**
 * Inspects Open-Meteo's next 2–3 hourly forecast points and builds a floating alert
 * if precipitation probability >= 40% or rain/drizzle/storm codes are predicted.
 */
fun evaluateRainAlert(
    venueLabel: String,
    hourlyProbabilities: List<Int>,
    hourlyCodes: List<Int>,
    hourlyCloudCover: List<Int>
): WeatherRainAlert? {
    val window = minOf(3, maxOf(hourlyProbabilities.size, hourlyCodes.size))
    if (window <= 0) return null

    var triggerIndex = -1
    var maxProb = 0
    for (i in 0 until window) {
        val prob = hourlyProbabilities.getOrNull(i) ?: 0
        val code = hourlyCodes.getOrNull(i) ?: 0
        val cloud = hourlyCloudCover.getOrNull(i) ?: 0
        if (prob > maxProb) maxProb = prob
        if (triggerIndex < 0 && (prob >= 40 || isRainOrStormWmoCode(code) || (cloud >= 90 && prob >= 30))) {
            triggerIndex = i
        }
    }
    if (triggerIndex < 0) return null

    val hoursAhead = (triggerIndex + 1).coerceIn(1, 3)
    val cleanVenue = venueLabel.trim().ifBlank { "the venue" }
    val probText = if (maxProb > 0) " ($maxProb% chance)" else ""
    val msg = "Weather Alert: Rain/heavy clouds predicted at $cleanVenue in ~$hoursAhead hour${if (hoursAhead == 1) "" else "s"}$probText — chance of delayed/interrupted play."
    val key = "${cleanVenue.lowercase(Locale.US)}_${hoursAhead}_${(maxProb / 10) * 10}"

    return WeatherRainAlert(
        venueLabel = cleanVenue,
        hoursAhead = hoursAhead,
        maxPrecipitationProbability = maxProb,
        message = msg,
        alertKey = key
    )
}

/**
 * Extracts a geocoding-friendly city name from cricket venue strings such as
 * "Melbourne Cricket Ground, Melbourne" or "Wankhede Stadium, Mumbai".
 */
fun extractCityFromVenue(venue: String): String {
    val clean = venue.trim()
    if (clean.isEmpty() || clean.equals("Venue TBD", ignoreCase = true)) return ""
    val parts = clean.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val candidate = if (parts.size >= 2) parts.last() else parts.first()
    // Strip trailing country tags if like "London, England" -> pick previous part
    val countrySkip = setOf("india", "australia", "england", "pakistan", "south africa", "new zealand", "sri lanka", "bangladesh", "uae", "west indies", "usa")
    return if (parts.size >= 3 && candidate.lowercase(Locale.US) in countrySkip) {
        parts[parts.lastIndex - 1]
    } else {
        candidate
    }
}
