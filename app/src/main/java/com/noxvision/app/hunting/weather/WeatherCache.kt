package com.noxvision.app.hunting.weather

import android.content.Context
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.network.InternetAccess
import com.noxvision.app.util.AppLogger
import java.util.Locale

class WeatherCache(context: Context) {
    private val appContext = context.applicationContext
    private val weatherDao = HuntingDatabase.getDatabase(context).weatherDao()
    private val apiClient = WeatherApiClient(
        userAgent = "NoxVision/${appVersion(appContext)} github.com/nacl-dev/NoxVision",
        openConnection = { InternetAccess.openConnection(appContext, it) }
    )

    companion object {
        /** After a failed request, wait this long before trying again (several screens ask). */
        private const val RETRY_AFTER_FAILURE_MS = 2 * 60_000L

        @Volatile
        private var lastFailureAt = 0L
    }

    suspend fun getWeather(latitude: Double, longitude: Double, forceRefresh: Boolean = false): CachedWeather? {
        // Try to get cached weather first
        val cached = weatherDao.getCachedWeather()

        if (cached != null && !cached.isExpired() && !forceRefresh) {
            return cached
        }

        val now = System.currentTimeMillis()
        if (!forceRefresh && now - lastFailureAt < RETRY_AFTER_FAILURE_MS) {
            return cached
        }
        if (InternetAccess.isCutOff(appContext)) {
            lastFailureAt = now
            AppLogger.log("Weather: no internet while connected to the camera (mobile data off?)", AppLogger.LogType.INFO)
            return cached
        }

        // Try to fetch fresh weather
        val result = apiClient.fetchWeather(latitude, longitude)
        if (result.isSuccess) {
            val fresh = result.getOrNull()
            if (fresh != null) {
                weatherDao.insert(fresh)
                lastFailureAt = 0L
                return fresh
            }
        }
        lastFailureAt = now
        val errorMessage = result.exceptionOrNull()?.message ?: "Unknown weather error"
        AppLogger.log("Weather fetch failed: $errorMessage", AppLogger.LogType.ERROR)

        // Return cached even if expired (offline mode)
        return cached
    }

    suspend fun getCachedWeather(): CachedWeather? {
        return weatherDao.getCachedWeather()
    }

}

object WeatherIconHelper {
    fun getWeatherEmoji(iconCode: String): String {
        return when (iconCode) {
            "01d" -> "\u2600\uFE0F" // Clear day
            "01n" -> "\uD83C\uDF19" // Clear night
            "02d", "02n" -> "\u26C5" // Few clouds
            "03d", "03n" -> "\u2601\uFE0F" // Scattered clouds
            "04d", "04n" -> "\u2601\uFE0F" // Broken clouds
            "09d", "09n" -> "\uD83C\uDF27\uFE0F" // Shower rain
            "10d", "10n" -> "\uD83C\uDF26\uFE0F" // Rain
            "11d", "11n" -> "\u26C8\uFE0F" // Thunderstorm
            "13d", "13n" -> "\u2744\uFE0F" // Snow
            "50d", "50n" -> "\uD83C\uDF2B\uFE0F" // Mist
            else -> "\u2601\uFE0F"
        }
    }

    fun getWindDescription(speedMs: Double): String {
        return when {
            speedMs < 0.5 -> "Windstille"
            speedMs < 1.6 -> "Leiser Zug"
            speedMs < 3.4 -> "Leichte Brise"
            speedMs < 5.5 -> "Schwache Brise"
            speedMs < 8.0 -> "Maessige Brise"
            speedMs < 10.8 -> "Frische Brise"
            speedMs < 13.9 -> "Starker Wind"
            speedMs < 17.2 -> "Steifer Wind"
            speedMs < 20.8 -> "Stuermischer Wind"
            speedMs < 24.5 -> "Sturm"
            speedMs < 28.5 -> "Schwerer Sturm"
            speedMs < 32.7 -> "Orkanartiger Sturm"
            else -> "Orkan"
        }
    }

    fun formatTemperature(celsius: Double): String {
        return String.format(Locale.GERMANY, "%.1f\u00B0C", celsius)
    }

    fun formatWindSpeed(speedMs: Double): String {
        val kmh = speedMs * 3.6
        return String.format(Locale.GERMANY, "%.1f km/h", kmh)
    }
}

private fun appVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "dev"
} catch (_: Exception) {
    "dev"
}
