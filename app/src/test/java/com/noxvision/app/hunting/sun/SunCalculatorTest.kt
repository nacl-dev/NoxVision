package com.noxvision.app.hunting.sun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

class SunCalculatorTest {

    private val berlin = TimeZone.getTimeZone("Europe/Berlin")
    private val berlinLat = 52.52
    private val berlinLon = 13.405

    private fun at(zone: TimeZone, year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    private fun assertNear(expected: Long, actual: Long, toleranceMinutes: Int = 3) {
        val diffMinutes = abs(expected - actual) / 60_000.0
        assertTrue("off by $diffMinutes min", diffMinutes <= toleranceMinutes)
    }

    @Test
    fun berlinSummerSolstice() {
        // Reference (timeanddate.com): sunrise 04:43, sunset 21:33 CEST.
        val day = SunCalculator.sunDay(at(berlin, 2026, 6, 21, 12, 0), berlinLat, berlinLon, berlin)
        day as SunCalculator.SunDay.Normal
        assertNear(at(berlin, 2026, 6, 21, 4, 43), day.sunriseMillis)
        assertNear(at(berlin, 2026, 6, 21, 21, 33), day.sunsetMillis)
    }

    @Test
    fun berlinWinterSolstice() {
        // Reference: sunrise 08:15, sunset 15:54 CET.
        val day = SunCalculator.sunDay(at(berlin, 2026, 12, 21, 12, 0), berlinLat, berlinLon, berlin)
        day as SunCalculator.SunDay.Normal
        assertNear(at(berlin, 2026, 12, 21, 8, 15), day.sunriseMillis)
        assertNear(at(berlin, 2026, 12, 21, 15, 54), day.sunsetMillis)
    }

    @Test
    fun nightAndDayInBerlin() {
        assertTrue(SunCalculator.isNight(at(berlin, 2026, 11, 28, 22, 0), berlinLat, berlinLon, berlin))
        assertTrue(SunCalculator.isNight(at(berlin, 2026, 11, 28, 5, 30), berlinLat, berlinLon, berlin))
        assertFalse(SunCalculator.isNight(at(berlin, 2026, 11, 28, 12, 0), berlinLat, berlinLon, berlin))
    }

    @Test
    fun polarDays() {
        val tromso = TimeZone.getTimeZone("Europe/Oslo")
        assertEquals(
            SunCalculator.SunDay.PolarNight,
            SunCalculator.sunDay(at(tromso, 2026, 12, 21, 12, 0), 69.65, 18.96, tromso)
        )
        assertEquals(
            SunCalculator.SunDay.MidnightSun,
            SunCalculator.sunDay(at(tromso, 2026, 6, 21, 12, 0), 69.65, 18.96, tromso)
        )
    }

    @Test
    fun invalidCoordinatesAreNeverNight() {
        assertFalse(SunCalculator.isNight(0L, 123.0, 0.0, berlin))
    }
}
