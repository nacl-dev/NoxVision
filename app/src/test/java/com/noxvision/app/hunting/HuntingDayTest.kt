package com.noxvision.app.hunting

import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.sun.SunCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HuntingDayTest {

    private val berlin = TimeZone.getTimeZone("Europe/Berlin")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(berlin).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    @Test
    fun windSectorFromDegrees() {
        assertEquals(WindSector.N, WindSector.fromDegrees(0))
        assertEquals(WindSector.N, WindSector.fromDegrees(22))
        assertEquals(WindSector.NE, WindSector.fromDegrees(23))
        assertEquals(WindSector.SW, WindSector.fromDegrees(225))
        assertEquals(WindSector.NW, WindSector.fromDegrees(337))
        assertEquals(WindSector.N, WindSector.fromDegrees(338))
        assertEquals(WindSector.N, WindSector.fromDegrees(360))
        assertEquals(WindSector.W, WindSector.fromDegrees(-90))
    }

    @Test
    fun windMaskRoundTrip() {
        val mask = WindSector.toMask(listOf(WindSector.SW, WindSector.W))
        assertEquals(listOf(WindSector.SW, WindSector.W), WindSector.fromMask(mask))
        assertEquals(emptyList<WindSector>(), WindSector.fromMask(0))
    }

    private fun stand(mask: Int) = HuntingStand(
        name = "Eichenkanzel", latitude = 0.0, longitude = 0.0,
        type = HuntingStandType.KANZEL, notes = null, goodWindMask = mask
    )

    @Test
    fun standAdvisorRatesTheCurrentWind() {
        val westish = stand(WindSector.toMask(listOf(WindSector.SW, WindSector.W)))
        assertEquals(StandWindFit.GOOD, StandAdvisor.fit(westish, 3.0, 230))
        assertEquals(StandWindFit.BAD, StandAdvisor.fit(westish, 3.0, 45))
        assertEquals(StandWindFit.CALM, StandAdvisor.fit(westish, 0.2, 45))
        assertEquals(StandWindFit.UNKNOWN, StandAdvisor.fit(stand(0), 3.0, 230))
    }

    @Test
    fun legalDaytimeIsNinetyMinutesAroundSunriseAndSunset() {
        val day = SunCalculator.SunDay.Normal(sunriseMillis = 1_000_000_000L, sunsetMillis = 1_030_000_000L)
        val legal = HuntingTimes.legalDaytime(day)
        assertEquals(1_000_000_000L - 5_400_000L, legal.startMillis)
        assertEquals(1_030_000_000L + 5_400_000L, legal.endMillis)
    }

    @Test
    fun huntingYearStartsOnFirstApril() {
        assertEquals(2025, HuntingYear.of(at(2026, 3, 31, 23), berlin).startYear)
        assertEquals(2026, HuntingYear.of(at(2026, 4, 1, 0), berlin).startYear)
        assertEquals("2026/27", HuntingYear(2026).label)
        assertEquals("2099/00", HuntingYear(2099).label)
        assertTrue(HuntingYear(2026).contains(at(2027, 3, 31, 22), berlin))
        assertFalse(HuntingYear(2026).contains(at(2027, 4, 1, 1), berlin))
    }

    private fun record(time: Long, type: String, gender: String?) = HuntRecord(
        timestamp = time, latitude = null, longitude = null, wildlifeType = type, gender = gender,
        estimatedWeight = null, notes = null, thermalImagePath = null, moonPhase = null,
        weatherSnapshot = null, bundesland = null
    )

    @Test
    fun bagListCountsPerTypeAndSexWithinTheYear() {
        val records = listOf(
            record(at(2026, 5, 10), "Rehwild", "Bock"),
            record(at(2026, 6, 2), "Rehwild", "Bock"),
            record(at(2026, 9, 15), "Rehwild", "Ricke"),
            record(at(2026, 11, 3), "Schwarzwild", "Frischling"),
            record(at(2026, 3, 20), "Schwarzwild", "Keiler") // previous hunting year
        )
        val lines = BagList.summarize(records, HuntingYear(2026), berlin)
        assertEquals(
            listOf(
                BagLine("Rehwild", "Bock", 2),
                BagLine("Rehwild", "Ricke", 1),
                BagLine("Schwarzwild", "Frischling", 1)
            ),
            lines
        )
        assertEquals(listOf(2026, 2025), BagList.years(records, at(2026, 11, 28), berlin).map { it.startYear })
    }

    @Test
    fun trichinaSampleForBoarAndBadger() {
        assertTrue(needsTrichinaSample("Schwarzwild", "Frischling"))
        assertTrue(needsTrichinaSample("Raubwild", "Dachs"))
        assertFalse(needsTrichinaSample("Rehwild", "Bock"))
        assertFalse(needsTrichinaSample("Raubwild", "Fuchs"))
    }
}
