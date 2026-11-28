package com.noxvision.app.hunting.weather

import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.hunting.sun.SunCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Weather from MET Norway (Locationforecast 2.0, https://api.met.no). Free, also for commercial
 * use, no key. Terms: identify the app in the User-Agent, use at most 4 decimals for
 * coordinates, cache responses, and credit MET Norway (data licensed CC BY 4.0 / NLOD).
 */
class WeatherApiClient(
    private val baseUrl: String = BASE_URL,
    private val userAgent: String = DEFAULT_USER_AGENT,
    /** Opens the HTTP connection; the app routes it around the camera Wi-Fi (no internet). */
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val BASE_URL = "https://api.met.no/weatherapi/locationforecast/2.0/complete"
        const val DEFAULT_USER_AGENT = "NoxVision github.com/nacl-dev/NoxVision"

        /** Hours of forecast kept for the wind timeline. */
        const val FORECAST_HOURS = 24
    }

    /** Coordinates are rounded to two decimals (~1 km): enough for weather, kinder to privacy. */
    internal fun buildUrl(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%s?lat=%.2f&lon=%.2f", baseUrl, latitude, longitude)

    suspend fun fetchWeather(latitude: Double, longitude: Double): Result<CachedWeather> =
        withContext(Dispatchers.IO) {
            try {
                val connection = openConnection(URL(buildUrl(latitude, longitude)))
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                // MET Norway rejects requests without an identifying User-Agent (HTTP 403).
                connection.setRequestProperty("User-Agent", userAgent)
                connection.setRequestProperty("Accept", "application/json")
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        return@withContext Result.failure(Exception("HTTP $code"))
                    }
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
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

    internal fun parse(
        body: String,
        latitude: Double,
        longitude: Double,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault()
    ): CachedWeather {
        val steps = json.decodeFromString<MetForecast>(body).properties.timeseries
            .mapNotNull { step -> parseTime(step.time)?.let { it to step } }
        require(steps.isNotEmpty()) { "Empty forecast" }

        // Current conditions: the latest step that has started, else the first one.
        val (_, current) = steps.lastOrNull { it.first <= nowMillis } ?: steps.first()
        val details = current.data.instant.details
        val symbol = current.data.next1Hours?.summary?.symbolCode
            ?: current.data.next6Hours?.summary?.symbolCode
        val temperature = details.airTemperature ?: 0.0
        val windSpeed = details.windSpeed ?: 0.0

        // Timeline starts one hour before the running hour, so the evening view has context.
        val firstHour = nowMillis - nowMillis % 3_600_000L - 3_600_000L
        val hourly = steps
            .filter { (time, _) -> time >= firstHour }
            .mapNotNull { (time, step) ->
                val d = step.data.instant.details
                HourlyForecast(
                    time = time,
                    windSpeed = d.windSpeed ?: return@mapNotNull null,
                    windDirection = d.windFromDirection?.roundToInt() ?: return@mapNotNull null,
                    temperature = d.airTemperature ?: return@mapNotNull null,
                    precipitationProbability = step.data.next1Hours?.details?.precipitationProbability?.roundToInt()
                )
            }
            .take(FORECAST_HOURS)

        // MET Norway has no sunrise/sunset in this endpoint; computed offline for today.
        val sun = SunCalculator.sunDay(nowMillis, latitude, longitude, zone) as? SunCalculator.SunDay.Normal

        return CachedWeather(
            id = 0,
            timestamp = nowMillis,
            latitude = latitude,
            longitude = longitude,
            temperature = temperature,
            feelsLike = windChill(temperature, windSpeed),
            humidity = details.relativeHumidity?.roundToInt() ?: 0,
            pressure = details.pressure?.roundToInt() ?: 0,
            windSpeed = windSpeed,
            windDirection = details.windFromDirection?.roundToInt() ?: 0,
            windGust = details.windGust?.takeIf { it > 0.0 },
            cloudiness = details.cloudFraction?.roundToInt() ?: 0,
            // No visibility in the API: treat a mostly fogged area as poor visibility.
            visibility = if ((details.fogFraction ?: 0.0) >= 50.0) 800 else 10_000,
            // Localised at display time from the WMO-style code stored in [icon].
            description = "",
            icon = WeatherCodes.iconKey(
                WeatherCodes.fromMetSymbol(symbol),
                isDay = symbol?.endsWith("_night") != true
            ),
            sunrise = sun?.sunriseMillis ?: 0L,
            sunset = sun?.sunsetMillis ?: 0L,
            hourlyJson = if (hourly.isEmpty()) "" else json.encodeToString(hourly)
        )
    }

    private fun parseTime(iso: String): Long? = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse(iso)?.time
    }.getOrNull()

    /** Perceived temperature (wind chill, Environment Canada formula) below 10 °C with wind. */
    internal fun windChill(celsius: Double, windMs: Double): Double {
        val kmh = windMs * 3.6
        if (celsius > 10.0 || kmh < 4.8) return celsius
        val v = kmh.pow(0.16)
        return 13.12 + 0.6215 * celsius - 11.37 * v + 0.3965 * celsius * v
    }

    /** Decodes the hourly forecast stored with a cached weather entry. */
    fun decodeHourly(cached: CachedWeather): List<HourlyForecast> =
        if (cached.hourlyJson.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<HourlyForecast>>(cached.hourlyJson) }.getOrDefault(emptyList())
}
