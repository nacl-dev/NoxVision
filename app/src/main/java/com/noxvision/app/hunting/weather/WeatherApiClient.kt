package com.noxvision.app.hunting.weather

import com.noxvision.app.hunting.database.entities.CachedWeather
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Weather from Open-Meteo (https://open-meteo.com). Public API without key; free for
 * non-commercial use. Data licensed under CC BY 4.0: the UI must show the attribution
 * [ATTRIBUTION].
 */
class WeatherApiClient(
    private val baseUrl: String = BASE_URL,
    /** Opens the HTTP connection; the app routes it around the camera Wi-Fi (no internet). */
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val BASE_URL = "https://api.open-meteo.com/v1/forecast"
        const val ATTRIBUTION = "Weather data by Open-Meteo.com (CC BY 4.0)"

        private const val CURRENT = "temperature_2m,apparent_temperature,relative_humidity_2m," +
            "pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,cloud_cover," +
            "visibility,weather_code,is_day"
        private const val HOURLY = "temperature_2m,wind_speed_10m,wind_direction_10m,precipitation_probability"

        /** Hours of forecast kept for the wind timeline. */
        const val FORECAST_HOURS = 24
    }

    /** Coordinates are rounded to two decimals (~1 km): enough for weather, kinder to privacy. */
    internal fun buildUrl(latitude: Double, longitude: Double): String =
        String.format(
            Locale.US,
            "%s?latitude=%.2f&longitude=%.2f&current=%s&hourly=%s&daily=sunrise,sunset" +
                "&forecast_days=2&timezone=auto&timeformat=unixtime&wind_speed_unit=ms",
            baseUrl, latitude, longitude, CURRENT, HOURLY
        )

    suspend fun fetchWeather(latitude: Double, longitude: Double): Result<CachedWeather> =
        withContext(Dispatchers.IO) {
            try {
                val connection = openConnection(URL(buildUrl(latitude, longitude)))
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.setRequestProperty("Accept", "application/json")
                try {
                    val code = connection.responseCode
                    val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) {
                        val reason = runCatching { json.decodeFromString<OpenMeteoError>(body).reason }.getOrNull()
                        return@withContext Result.failure(Exception("HTTP $code${reason?.let { ": $it" } ?: ""}"))
                    }
                    Result.success(parse(body, latitude, longitude, System.currentTimeMillis()))
                } finally {
                    connection.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    internal fun parse(body: String, latitude: Double, longitude: Double, nowMillis: Long): CachedWeather {
        val response = json.decodeFromString<OpenMeteoResponse>(body)
        val current = response.current
        val daily = response.daily

        // Today's sunrise/sunset: the daily entry whose sunset lies after the current time
        // is today or later; fall back to the first day.
        val dayIndex = daily?.sunset?.indexOfFirst { it * 1000 >= nowMillis - 12 * 3_600_000L }
            ?.takeIf { it >= 0 } ?: 0

        val hourly = response.hourly?.let { h ->
            h.time.indices.mapNotNull { i ->
                val time = h.time[i] * 1000
                val speed = h.windSpeed.getOrNull(i) ?: return@mapNotNull null
                val direction = h.windDirection.getOrNull(i) ?: return@mapNotNull null
                val temperature = h.temperature.getOrNull(i) ?: return@mapNotNull null
                HourlyForecast(time, speed, direction, temperature, h.precipitationProbability.getOrNull(i))
            }
                // Keep from the current hour onwards.
                .filter { it.time >= nowMillis - 3_600_000L }
                .take(FORECAST_HOURS)
        }.orEmpty()

        return CachedWeather(
            id = 0,
            timestamp = nowMillis,
            latitude = latitude,
            longitude = longitude,
            temperature = current.temperature,
            feelsLike = current.apparentTemperature ?: current.temperature,
            humidity = current.humidity ?: 0,
            pressure = current.pressure?.toInt() ?: 0,
            windSpeed = current.windSpeed,
            windDirection = current.windDirection ?: 0,
            windGust = current.windGusts?.takeIf { it > 0.0 },
            cloudiness = current.cloudCover ?: 0,
            visibility = current.visibility?.toInt() ?: 10_000,
            // Localised at display time from the WMO code stored in [icon].
            description = "",
            icon = WeatherCodes.iconKey(current.weatherCode ?: 0, isDay = current.isDay != 0),
            sunrise = daily?.sunrise?.getOrNull(dayIndex)?.times(1000) ?: 0L,
            sunset = daily?.sunset?.getOrNull(dayIndex)?.times(1000) ?: 0L,
            hourlyJson = if (hourly.isEmpty()) "" else json.encodeToString(hourly)
        )
    }

    /** Decodes the hourly forecast stored with a cached weather entry. */
    fun decodeHourly(cached: CachedWeather): List<HourlyForecast> =
        if (cached.hourlyJson.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<HourlyForecast>>(cached.hourlyJson) }.getOrDefault(emptyList())
}
