package com.noxvision.app.hunting.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Open-Meteo `/v1/forecast` response (only the fields the app requests). */
@Serializable
data class OpenMeteoResponse(
    val current: OpenMeteoCurrent,
    val hourly: OpenMeteoHourly? = null,
    val daily: OpenMeteoDaily? = null
)

@Serializable
data class OpenMeteoCurrent(
    val time: Long,
    @SerialName("temperature_2m") val temperature: Double,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Int? = null,
    @SerialName("pressure_msl") val pressure: Double? = null,
    @SerialName("wind_speed_10m") val windSpeed: Double,
    @SerialName("wind_direction_10m") val windDirection: Int? = null,
    @SerialName("wind_gusts_10m") val windGusts: Double? = null,
    @SerialName("cloud_cover") val cloudCover: Int? = null,
    val visibility: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("is_day") val isDay: Int? = null
)

@Serializable
data class OpenMeteoHourly(
    val time: List<Long>,
    @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed: List<Double?> = emptyList(),
    @SerialName("wind_direction_10m") val windDirection: List<Int?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList()
)

@Serializable
data class OpenMeteoDaily(
    val time: List<Long>,
    val sunrise: List<Long> = emptyList(),
    val sunset: List<Long> = emptyList()
)

@Serializable
data class OpenMeteoError(val error: Boolean = false, val reason: String? = null)

/** One forecast hour, stored as JSON in [com.noxvision.app.hunting.database.entities.CachedWeather.hourlyJson]. */
@Serializable
data class HourlyForecast(
    /** Start of the hour, epoch millis. */
    val time: Long,
    val windSpeed: Double,
    val windDirection: Int,
    val temperature: Double,
    val precipitationProbability: Int? = null
)
