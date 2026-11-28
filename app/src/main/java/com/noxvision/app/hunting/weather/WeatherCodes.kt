package com.noxvision.app.hunting.weather

import androidx.annotation.StringRes
import com.noxvision.app.R
import com.noxvision.app.hunting.database.entities.CachedWeather

/**
 * WMO weather interpretation codes (MET Norway symbols are mapped onto them). The cached [CachedWeather.icon]
 * holds a key "wmo:<code>:<d|n>"; texts are resolved at display time in the app language.
 */
object WeatherCodes {
    private const val PREFIX = "wmo:"

    fun iconKey(code: Int, isDay: Boolean): String = "$PREFIX$code:${if (isDay) "d" else "n"}"

    /**
     * Maps a MET Norway symbol code ("lightrainshowers_night", "heavysnow", …) to the WMO code
     * used for icons, texts and hunting hints. Unknown or missing symbols count as overcast.
     */
    fun fromMetSymbol(symbol: String?): Int {
        val base = symbol?.substringBefore('_') ?: return 3
        return when {
            "thunder" in base -> 95
            base == "clearsky" -> 0
            base == "fair" -> 1
            base == "partlycloudy" -> 2
            base == "cloudy" -> 3
            base == "fog" -> 45
            "sleet" in base -> if (base.startsWith("heavy")) 67 else 66
            base == "heavysnowshowers" -> 86
            "snowshowers" in base -> 85
            base == "heavysnow" -> 75
            base == "lightsnow" -> 71
            base == "snow" -> 73
            base == "heavyrainshowers" -> 82
            base == "rainshowers" -> 81
            base == "lightrainshowers" -> 80
            base == "heavyrain" -> 65
            base == "rain" -> 63
            base == "lightrain" -> 61
            else -> 3
        }
    }

    /** WMO code from a stored icon key, or null for legacy (OpenWeather) keys. */
    fun codeOf(iconKey: String): Int? =
        iconKey.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.substringBefore(':')?.toIntOrNull()

    private fun isNight(iconKey: String) = iconKey.endsWith(":n")

    fun emoji(iconKey: String): String {
        val code = codeOf(iconKey) ?: return WeatherIconHelper.getWeatherEmoji(iconKey)
        return when (code) {
            0 -> if (isNight(iconKey)) "🌙" else "☀️"
            1, 2 -> "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 61, 63, 80, 81 -> "🌦️"
            56, 57, 65, 66, 67, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "☁️"
        }
    }

    @StringRes
    fun descriptionRes(code: Int): Int = when (code) {
        0 -> R.string.wmo_clear
        1, 2 -> R.string.wmo_partly_cloudy
        3 -> R.string.wmo_overcast
        45, 48 -> R.string.wmo_fog
        51, 53, 55 -> R.string.wmo_drizzle
        56, 57, 66, 67 -> R.string.wmo_freezing_rain
        61, 63 -> R.string.wmo_rain
        65, 82 -> R.string.wmo_heavy_rain
        80, 81 -> R.string.wmo_showers
        71, 73, 77, 85 -> R.string.wmo_snow
        75, 86 -> R.string.wmo_heavy_snow
        95, 96, 99 -> R.string.wmo_thunderstorm
        else -> R.string.wmo_overcast
    }
}

/** Conditions that make a hunt (shot, tracking, sitting out) harder or unsafe. */
enum class WeatherIssue(@param:StringRes val labelRes: Int) {
    STRONG_WIND(R.string.issue_strong_wind),
    EXTREME_TEMPERATURE(R.string.issue_extreme_temperature),
    POOR_VISIBILITY(R.string.issue_poor_visibility),
    THUNDERSTORM(R.string.issue_thunderstorm),
    HEAVY_RAIN(R.string.issue_heavy_rain)
}

object HuntingWeather {
    /** Above this wind speed (m/s, ~Bft 5) game is restless and shots get unreliable. */
    const val STRONG_WIND_MS = 8.0

    fun issues(weather: CachedWeather): List<WeatherIssue> = buildList {
        val code = WeatherCodes.codeOf(weather.icon)
        if (weather.windSpeed > STRONG_WIND_MS) add(WeatherIssue.STRONG_WIND)
        if (weather.temperature < -10 || weather.temperature > 30) add(WeatherIssue.EXTREME_TEMPERATURE)
        if (weather.visibility < 1000 || code == 45 || code == 48) add(WeatherIssue.POOR_VISIBILITY)
        if (code in listOf(95, 96, 99)) add(WeatherIssue.THUNDERSTORM)
        if (code in listOf(65, 67, 82)) add(WeatherIssue.HEAVY_RAIN)
    }
}
