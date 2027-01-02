// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.VenueWeather
import com.cricketlivescore.data.model.evaluateRainAlert
import com.cricketlivescore.data.model.extractCityFromVenue
import com.cricketlivescore.data.model.mapWmoWeatherCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

interface WeatherRepository {
    suspend fun getWeatherForVenue(venue: String): ApiResult<VenueWeather>
}

object NoOpWeatherRepository : WeatherRepository {
    override suspend fun getWeatherForVenue(venue: String): ApiResult<VenueWeather> =
        ApiResult.Error(ApiError.ApiFailure("Weather unavailable"))
}

/**
 * Free, zero-API-key weather client powered by Open-Meteo Geocoding + Forecast APIs.
 * Caches weather per venue for 30 minutes to stay super lightweight.
 */
class OpenMeteoWeatherClient(
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val geocodingBaseUrl: HttpUrl = GEOCODING_URL.toHttpUrl(),
    private val forecastBaseUrl: HttpUrl = FORECAST_URL.toHttpUrl(),
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : WeatherRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val weatherCache = mutableMapOf<String, VenueWeather>()
    private val geoCache = mutableMapOf<String, Pair<Double, Double>>()

    override suspend fun getWeatherForVenue(venue: String): ApiResult<VenueWeather> =
        withContext(Dispatchers.IO) {
            val cleanVenue = venue.trim()
            if (cleanVenue.isEmpty() || cleanVenue.equals("Venue TBD", ignoreCase = true)) {
                return@withContext ApiResult.Error(ApiError.ApiFailure("Venue unavailable for weather."))
            }
            val key = cleanVenue.lowercase(Locale.US)
            val now = clockMillis()
            val cached = weatherCache[key]
            if (cached != null && (now - cached.fetchedAtMillis) < cacheTtlMillis) {
                return@withContext ApiResult.Success(cached)
            }

            val city = extractCityFromVenue(cleanVenue)
            if (city.isEmpty()) {
                return@withContext ApiResult.Error(ApiError.ApiFailure("Unable to determine venue city."))
            }

            val coords = resolveCoordinates(cleanVenue, city)
                ?: return@withContext ApiResult.Error(ApiError.ApiFailure("Location not found for $city."))

            val url = forecastBaseUrl.newBuilder()
                .addQueryParameter("latitude", coords.first.toString())
                .addQueryParameter("longitude", coords.second.toString())
                .addQueryParameter("current", "temperature_2m,relative_humidity_2m,is_day,weather_code,cloud_cover,wind_speed_10m")
                .addQueryParameter("hourly", "precipitation_probability,weather_code,cloud_cover,uv_index")
                .addQueryParameter("forecast_hours", "4")
                .addQueryParameter("timezone", "auto")
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext ApiResult.Error(
                            ApiError.NetworkError("Weather service returned HTTP ${response.code}.")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val parsed = json.decodeFromString<OpenMeteoForecastResponse>(body)
                    val cur = parsed.current
                        ?: return@withContext ApiResult.Error(ApiError.ParseError("Missing current weather data."))

                    val hourlyProbs = parsed.hourly?.precipitationProbability.orEmpty().map { it ?: 0 }
                    val hourlyCodes = parsed.hourly?.weatherCode.orEmpty().map { it ?: cur.weatherCode }
                    val hourlyClouds = parsed.hourly?.cloudCover.orEmpty().map { it ?: cur.cloudCover }
                    val currentUv = parsed.hourly?.uvIndex?.firstOrNull()
                    val shortVenue = cleanVenue.substringBefore(",").trim().ifBlank { city }
                    val rainAlert = evaluateRainAlert(
                        venueLabel = shortVenue,
                        hourlyProbabilities = hourlyProbs,
                        hourlyCodes = hourlyCodes,
                        hourlyCloudCover = hourlyClouds
                    )
                    val maxRainNext3h = hourlyProbs.take(3).maxOrNull() ?: 0

                    val weather = VenueWeather(
                        venue = cleanVenue,
                        city = city,
                        temperatureC = cur.temperature2m,
                        humidityPercent = cur.relativeHumidity2m,
                        windSpeedKmh = cur.windSpeed10m,
                        cloudCoverPercent = cur.cloudCover,
                        uvIndex = currentUv,
                        isDay = cur.isDay == 1,
                        weatherCode = cur.weatherCode,
                        condition = mapWmoWeatherCode(cur.weatherCode),
                        maxRainChanceNext3h = maxRainNext3h,
                        rainAlert = rainAlert,
                        fetchedAtMillis = clockMillis()
                    )
                    weatherCache[key] = weather
                    ApiResult.Success(weather)
                }
            } catch (_: Exception) {
                if (cached != null) {
                    ApiResult.Success(cached)
                } else {
                    ApiResult.Error(ApiError.NetworkError("Unable to load venue weather."))
                }
            }
        }

    private fun resolveCoordinates(venue: String, city: String): Pair<Double, Double>? {
        val venueLower = venue.lowercase(Locale.US)
        val cityLower = city.lowercase(Locale.US)

        // Check in-memory geo cache first
        geoCache[cityLower]?.let { return it }

        // Check built-in major cricket stadium dictionary for instant 0-latency lookup
        KNOWN_CRICKET_CITIES.entries.firstOrNull { (k, _) ->
            cityLower == k || venueLower.contains(k)
        }?.value?.let {
            geoCache[cityLower] = it
            return it
        }

        // Fall back to Open-Meteo's free geocoding API
        val url = geocodingBaseUrl.newBuilder()
            .addQueryParameter("name", city)
            .addQueryParameter("count", "1")
            .addQueryParameter("format", "json")
            .build()

        val request = Request.Builder().url(url).get().build()
        return runCatching {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<OpenMeteoGeoResponse>(body)
                val first = parsed.results?.firstOrNull() ?: return@use null
                val pair = first.latitude to first.longitude
                geoCache[cityLower] = pair
                pair
            }
        }.getOrNull()
    }

    @Serializable
    private data class OpenMeteoGeoResponse(
        val results: List<GeoResultDto>? = null
    )

    @Serializable
    private data class GeoResultDto(
        val latitude: Double = 0.0,
        val longitude: Double = 0.0
    )

    @Serializable
    private data class OpenMeteoForecastResponse(
        val current: CurrentWeatherDto? = null,
        val hourly: HourlyWeatherDto? = null
    )

    @Serializable
    private data class CurrentWeatherDto(
        @kotlinx.serialization.SerialName("temperature_2m")
        val temperature2m: Double = 0.0,
        @kotlinx.serialization.SerialName("relative_humidity_2m")
        val relativeHumidity2m: Int = 0,
        @kotlinx.serialization.SerialName("is_day")
        val isDay: Int = 1,
        @kotlinx.serialization.SerialName("weather_code")
        val weatherCode: Int = 0,
        @kotlinx.serialization.SerialName("cloud_cover")
        val cloudCover: Int = 0,
        @kotlinx.serialization.SerialName("wind_speed_10m")
        val windSpeed10m: Double = 0.0
    )

    @Serializable
    private data class HourlyWeatherDto(
        @kotlinx.serialization.SerialName("precipitation_probability")
        val precipitationProbability: List<Int?>? = null,
        @kotlinx.serialization.SerialName("weather_code")
        val weatherCode: List<Int?>? = null,
        @kotlinx.serialization.SerialName("cloud_cover")
        val cloudCover: List<Int?>? = null,
        @kotlinx.serialization.SerialName("uv_index")
        val uvIndex: List<Double?>? = null
    )

    companion object {
        const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
        const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
        const val DEFAULT_CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes per venue

        private val KNOWN_CRICKET_CITIES = mapOf(
            "mumbai" to (18.9389 to 72.8258),
            "delhi" to (28.6379 to 77.2432),
            "bengaluru" to (12.9788 to 77.5996),
            "bangalore" to (12.9788 to 77.5996),
            "chennai" to (13.0628 to 80.2793),
            "kolkata" to (22.5646 to 88.3433),
            "ahmedabad" to (23.0917 to 72.5975),
            "hyderabad" to (17.4065 to 78.5505),
            "pune" to (18.6745 to 73.7065),
            "mohali" to (30.6909 to 76.7375),
            "dharamsala" to (32.1976 to 76.3259),
            "melbourne" to (-37.8200 to 144.9834),
            "sydney" to (-33.8915 to 151.2249),
            "adelaide" to (-34.9155 to 138.5961),
            "brisbane" to (-27.4858 to 153.0381),
            "perth" to (-31.9511 to 115.8890),
            "hobart" to (-42.8774 to 147.3738),
            "london" to (51.5294 to -0.1727),
            "manchester" to (53.4569 to -2.2868),
            "birmingham" to (52.4558 to -1.9026),
            "leeds" to (53.8178 to -1.5821),
            "dubai" to (25.0468 to 55.2189),
            "abu dhabi" to (24.3967 to 54.5414),
            "sharjah" to (25.3309 to 55.4209),
            "johannesburg" to (-26.1317 to 28.0574),
            "cape town" to (-33.9700 to 18.4686),
            "centurion" to (-25.8599 to 28.1952),
            "durban" to (-29.8256 to 31.0289),
            "auckland" to (-36.8749 to 174.7448),
            "wellington" to (-41.2731 to 174.7858),
            "christchurch" to (-43.5372 to 172.6256),
            "colombo" to (6.9394 to 79.8722),
            "galle" to (6.0318 to 80.2158),
            "lahore" to (31.5136 to 74.3335),
            "karachi" to (24.8942 to 67.0815),
            "rawalpindi" to (33.6508 to 73.0761),
            "dhaka" to (23.8069 to 90.3635)
        )

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }
}
