package com.noxvision.app.hunting.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherApiClientTest {

    private val client = WeatherApiClient()

    // Shape of an Open-Meteo /v1/forecast response with timeformat=unixtime (trimmed).
    private val sample = """
        {
          "latitude": 52.52, "longitude": 13.42, "utc_offset_seconds": 3600, "timezone": "Europe/Berlin",
          "current": {
            "time": 1764342000, "interval": 900,
            "temperature_2m": 3.4, "apparent_temperature": 0.2, "relative_humidity_2m": 88,
            "pressure_msl": 1016.4, "wind_speed_10m": 3.2, "wind_direction_10m": 231,
            "wind_gusts_10m": 7.9, "cloud_cover": 100, "visibility": 18240.0,
            "weather_code": 61, "is_day": 0
          },
          "hourly": {
            "time": [1764338400, 1764342000, 1764345600, 1764349200],
            "temperature_2m": [3.6, 3.4, 3.1, null],
            "wind_speed_10m": [3.0, 3.2, 3.5, 3.9],
            "wind_direction_10m": [228, 231, 240, 250],
            "precipitation_probability": [40, 55, 60, 35]
          },
          "daily": {
            "time": [1764284400, 1764370800],
            "sunrise": [1764311580, 1764398040],
            "sunset": [1764341220, 1764427560]
          }
        }
    """.trimIndent()

    // 2025-11-28 15:00 UTC, between the first and second hourly entries' validity
    private val now = 1764342000_000L

    @Test
    fun parsesCurrentConditions() {
        val w = client.parse(sample, 52.52, 13.42, now)
        assertEquals(3.4, w.temperature, 0.001)
        assertEquals(0.2, w.feelsLike, 0.001)
        assertEquals(88, w.humidity)
        assertEquals(1016, w.pressure)
        assertEquals(3.2, w.windSpeed, 0.001)
        assertEquals(231, w.windDirection)
        assertEquals(7.9, w.windGust!!, 0.001)
        assertEquals(18240, w.visibility)
        assertEquals("wmo:61:n", w.icon)
        assertEquals(61, WeatherCodes.codeOf(w.icon))
    }

    @Test
    fun takesTodaysSunTimesInMillis() {
        val w = client.parse(sample, 52.52, 13.42, now)
        assertEquals(1764311580_000L, w.sunrise)
        assertEquals(1764341220_000L, w.sunset)
    }

    @Test
    fun keepsHourlyForecastFromTheCurrentHourAndSkipsGaps() {
        val w = client.parse(sample, 52.52, 13.42, now)
        val hourly = client.decodeHourly(w)
        // 14:00 is within the last hour (kept), the entry with null temperature is skipped.
        assertEquals(listOf(1764338400_000L, 1764342000_000L, 1764345600_000L), hourly.map { it.time })
        assertEquals(240, hourly.last().windDirection)
        assertEquals(60, hourly.last().precipitationProbability)
    }

    @Test
    fun missingOptionalFieldsUseDefaults() {
        val minimal = """{"current":{"time":1,"temperature_2m":10.0,"wind_speed_10m":0.0}}"""
        val w = client.parse(minimal, 1.0, 2.0, 1000L)
        assertEquals(10_000, w.visibility)
        assertEquals(0, w.windDirection)
        assertNull(w.windGust)
        assertEquals("", w.hourlyJson)
        assertTrue(client.decodeHourly(w).isEmpty())
    }

    @Test
    fun urlRoundsCoordinatesAndNeedsNoKey() {
        val url = client.buildUrl(52.520008, 13.404954)
        assertTrue(url, url.contains("latitude=52.52&longitude=13.40"))
        assertTrue(url.contains("wind_speed_unit=ms"))
        assertTrue(!url.contains("appid") && !url.contains("key="))
    }
}
