package com.noxvision.app.hunting.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** MET Norway Locationforecast 2.0 `complete` response (only the fields the app uses). */
@Serializable
data class MetForecast(val properties: MetProperties)

@Serializable
data class MetProperties(val timeseries: List<MetTimeStep> = emptyList())

@Serializable
data class MetTimeStep(
    /** ISO 8601 UTC, e.g. "2026-11-28T15:00:00Z". */
    val time: String,
    val data: MetData
)

@Serializable
data class MetData(
    val instant: MetInstant,
    @SerialName("next_1_hours") val next1Hours: MetPeriod? = null,
    @SerialName("next_6_hours") val next6Hours: MetPeriod? = null
)

@Serializable
data class MetInstant(val details: MetInstantDetails)

@Serializable
data class MetInstantDetails(
    @SerialName("air_temperature") val airTemperature: Double? = null,
    @SerialName("relative_humidity") val relativeHumidity: Double? = null,
    @SerialName("air_pressure_at_sea_level") val pressure: Double? = null,
    @SerialName("wind_speed") val windSpeed: Double? = null,
    @SerialName("wind_from_direction") val windFromDirection: Double? = null,
    @SerialName("wind_speed_of_gust") val windGust: Double? = null,
    @SerialName("cloud_area_fraction") val cloudFraction: Double? = null,
    @SerialName("fog_area_fraction") val fogFraction: Double? = null
)

@Serializable
data class MetPeriod(
    val summary: MetSummary? = null,
    val details: MetPeriodDetails? = null
)

@Serializable
data class MetSummary(@SerialName("symbol_code") val symbolCode: String)

@Serializable
data class MetPeriodDetails(
    @SerialName("probability_of_precipitation") val precipitationProbability: Double? = null
)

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
