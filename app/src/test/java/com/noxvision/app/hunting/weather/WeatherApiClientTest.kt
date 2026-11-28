package com.noxvision.app.hunting.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class WeatherApiClientTest {

    private val client = WeatherApiClient()
    private val berlin = TimeZone.getTimeZone("Europe/Berlin")

    // Shape of a MET Norway Locationforecast 2.0 "complete" response (trimmed).
    private val sample = """
        {
          "type": "Feature",
          "geometry": { "type": "Point", "coordinates": [13.4, 52.52, 40] },
          "properties": {
            "meta": { "updated_at": "2026-11-28T14:31:10Z", "units": {} },
            "timeseries": [
              { "time": "2026-11-28T14:00:00Z", "data": {
                  "instant": { "details": { "air_temperature": 3.6, "wind_speed": 3.0, "wind_from_direction": 228.0 } },
                  "next_1_hours": { "summary": { "symbol_code": "cloudy" }, "details": { "probability_of_precipitation": 40.0 } } } },
              { "time": "2026-11-28T15:00:00Z", "data": {
                  "instant": { "details": {
                    "air_pressure_at_sea_level": 1016.4, "air_temperature": 3.4, "cloud_area_fraction": 100.0,
                    "fog_area_fraction": 0.0, "relative_humidity": 88.1, "wind_from_direction": 231.2,
                    "wind_speed": 3.2, "wind_speed_of_gust": 7.9 } },
                  "next_1_hours": { "summary": { "symbol_code": "lightrain_night" }, "details": { "probability_of_precipitation": 55.0 } } } },
              { "time": "2026-11-28T16:00:00Z", "data": {
                  "instant": { "details": { "air_temperature": 3.1, "wind_speed": 3.5, "wind_from_direction": 240.0 } },
                  "next_1_hours": { "summary": { "symbol_code": "rain" }, "details": { "probability_of_precipitation": 60.0 } } } },
              { "time": "2026-11-28T17:00:00Z", "data": {
                  "instant": { "details": { "wind_speed": 3.9, "wind_from_direction": 250.0 } } } }
            ]
          }
        }
    """.trimIndent()

    // 2026-11-28 15:20 UTC
    private val now = 1795879200_000L

    @Test
    fun parsesCurrentConditionsFromTheRunningHour() {
        val w = client.parse(sample, 52.52, 13.40, now, berlin)
        assertEquals(3.4, w.temperature, 0.001)
        assertEquals(88, w.humidity)
        assertEquals(1016, w.pressure)
        assertEquals(3.2, w.windSpeed, 0.001)
        assertEquals(231, w.windDirection)
        assertEquals(7.9, w.windGust!!, 0.001)
        assertEquals(100, w.cloudiness)
        assertEquals(10_000, w.visibility)
        assertEquals("wmo:61:n", w.icon)
    }

    @Test
    fun feelsLikeUsesWindChillBelowTenDegrees() {
        val w = client.parse(sample, 52.52, 13.40, now, berlin)
        assertTrue("feels colder than air", w.feelsLike < w.temperature)
        assertEquals(20.0, client.windChill(20.0, 5.0), 0.0)
        assertEquals(5.0, client.windChill(5.0, 0.5), 0.0)
    }

    @Test
    fun sunTimesAreComputedForToday() {
        val w = client.parse(sample, 52.52, 13.40, now, berlin)
        assertTrue(w.sunrise in (now - 12 * 3_600_000L)..now)
        assertTrue(w.sunset in w.sunrise..(w.sunrise + 12 * 3_600_000L))
    }

    @Test
    fun keepsHourlyForecastFromTheCurrentHourAndSkipsGaps() {
        val w = client.parse(sample, 52.52, 13.40, now, berlin)
        val hourly = client.decodeHourly(w)
        // 14:00 is the hour before (kept), the 17:00 entry has no temperature and is skipped.
        assertEquals(listOf(1795874400_000L, 1795878000_000L, 1795881600_000L), hourly.map { it.time })
        assertEquals(240, hourly.last().windDirection)
        assertEquals(60, hourly.last().precipitationProbability)
    }

    @Test
    fun fogMeansPoorVisibility() {
        val foggy = sample.replace("\"fog_area_fraction\": 0.0", "\"fog_area_fraction\": 80.0")
        assertEquals(800, client.parse(foggy, 52.52, 13.40, now, berlin).visibility)
    }

    @Test
    fun missingOptionalFieldsUseDefaults() {
        val minimal = """{"properties":{"timeseries":[{"time":"2026-11-28T15:00:00Z","data":{"instant":{"details":{"air_temperature":10.0}}}}]}}"""
        val w = client.parse(minimal, 1.0, 2.0, now, berlin)
        assertEquals(0, w.windDirection)
        assertNull(w.windGust)
        assertEquals("wmo:3:d", w.icon)
        assertEquals("", w.hourlyJson)
    }

    @Test
    fun urlRoundsCoordinatesAndNeedsNoKey() {
        val url = client.buildUrl(52.520008, 13.404954)
        assertTrue(url, url.endsWith("?lat=52.52&lon=13.40"))
        assertTrue(url.startsWith("https://api.met.no/"))
    }

    @Test
    fun metSymbolsMapToWeatherCodes() {
        assertEquals(0, WeatherCodes.fromMetSymbol("clearsky_day"))
        assertEquals(2, WeatherCodes.fromMetSymbol("partlycloudy_night"))
        assertEquals(45, WeatherCodes.fromMetSymbol("fog"))
        assertEquals(61, WeatherCodes.fromMetSymbol("lightrain"))
        assertEquals(82, WeatherCodes.fromMetSymbol("heavyrainshowers_day"))
        assertEquals(86, WeatherCodes.fromMetSymbol("heavysnowshowers_polartwilight"))
        assertEquals(66, WeatherCodes.fromMetSymbol("lightsleet"))
        assertEquals(95, WeatherCodes.fromMetSymbol("rainshowersandthunder_day"))
        assertEquals(3, WeatherCodes.fromMetSymbol(null))
    }
}
