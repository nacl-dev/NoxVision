package com.noxvision.app.hunting.sun

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Sunrise and sunset from the standard sunrise equation (NOAA approximation, accurate to about
 * one to two minutes at mid latitudes). Pure Kotlin, no location services needed.
 */
object SunCalculator {

    /** Sun events for one local day. */
    sealed interface SunDay {
        data class Normal(val sunriseMillis: Long, val sunsetMillis: Long) : SunDay

        /** Sun stays below the horizon all day. */
        data object PolarNight : SunDay

        /** Sun stays above the horizon all day. */
        data object MidnightSun : SunDay
    }

    private const val J1970 = 2440587.5
    private const val J2000 = 2451545.0
    private const val DAY_MS = 86_400_000.0

    /** Standard altitude of the sun's centre at sunrise/sunset (refraction + disc radius). */
    private const val SUNRISE_ALTITUDE_DEG = -0.833
    private const val OBLIQUITY_DEG = 23.4397

    private fun rad(deg: Double) = deg * PI / 180.0
    private fun deg(rad: Double) = rad * 180.0 / PI

    /**
     * Sunrise and sunset for the local calendar day containing [timeMillis] in [zone].
     */
    fun sunDay(timeMillis: Long, latitude: Double, longitude: Double, zone: TimeZone): SunDay {
        // Julian date at local noon of that day keeps the day index stable across time zones.
        val localNoon = Calendar.getInstance(zone).apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val julianNoon = localNoon / DAY_MS + J1970

        val n = Math.round(julianNoon - J2000 + 0.0008).toDouble()
        val meanSolarNoon = n - longitude / 360.0

        val meanAnomaly = (357.5291 + 0.98560028 * meanSolarNoon).mod(360.0)
        val m = rad(meanAnomaly)
        val center = 1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m)
        val eclipticLongitude = (meanAnomaly + center + 180.0 + 102.9372).mod(360.0)
        val lambda = rad(eclipticLongitude)

        val transit = J2000 + meanSolarNoon + 0.0053 * sin(m) - 0.0069 * sin(2 * lambda)
        val declination = asin(sin(lambda) * sin(rad(OBLIQUITY_DEG)))

        val phi = rad(latitude)
        val cosHourAngle = (sin(rad(SUNRISE_ALTITUDE_DEG)) - sin(phi) * sin(declination)) /
            (cos(phi) * cos(declination))

        if (cosHourAngle > 1.0) return SunDay.PolarNight
        if (cosHourAngle < -1.0) return SunDay.MidnightSun

        val hourAngleDays = deg(acos(cosHourAngle)) / 360.0
        return SunDay.Normal(
            sunriseMillis = julianToMillis(transit - hourAngleDays),
            sunsetMillis = julianToMillis(transit + hourAngleDays)
        )
    }

    /** True between sunset and the next sunrise at the given place. */
    fun isNight(timeMillis: Long, latitude: Double, longitude: Double, zone: TimeZone): Boolean {
        if (abs(latitude) > 90.0 || abs(longitude) > 180.0) return false
        return when (val day = sunDay(timeMillis, latitude, longitude, zone)) {
            is SunDay.Normal -> timeMillis < day.sunriseMillis || timeMillis >= day.sunsetMillis
            SunDay.PolarNight -> true
            SunDay.MidnightSun -> false
        }
    }

    private fun julianToMillis(julian: Double): Long = ((julian - J1970) * DAY_MS).roundToLong()
}
