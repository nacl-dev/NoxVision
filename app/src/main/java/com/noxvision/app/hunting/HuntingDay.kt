package com.noxvision.app.hunting

import androidx.annotation.StringRes
import com.noxvision.app.R
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.sun.SunCalculator
import java.util.Calendar
import java.util.TimeZone

/**
 * Eight compass sectors for wind. Meteorological convention: the direction the wind
 * comes FROM (wind "aus Südwest" = [SW]).
 */
enum class WindSector(@param:StringRes val labelRes: Int, val centerDegrees: Int) {
    N(R.string.wind_n, 0),
    NE(R.string.wind_ne, 45),
    E(R.string.wind_e, 90),
    SE(R.string.wind_se, 135),
    S(R.string.wind_s, 180),
    SW(R.string.wind_sw, 225),
    W(R.string.wind_w, 270),
    NW(R.string.wind_nw, 315);

    val bit: Int get() = 1 shl ordinal

    companion object {
        fun fromDegrees(degrees: Int): WindSector {
            val normalized = ((degrees % 360) + 360) % 360
            return entries[((normalized + 22) / 45) % 8]
        }

        fun fromMask(mask: Int): List<WindSector> = entries.filter { mask and it.bit != 0 }

        fun toMask(sectors: Collection<WindSector>): Int = sectors.fold(0) { acc, s -> acc or s.bit }
    }
}

/** Wind below this speed (m/s) is too weak to carry scent in a reliable direction. */
const val CALM_WIND_MS = 0.5

enum class StandWindFit {
    /** Current wind is one of the stand's good directions. */
    GOOD,

    /** Wind is not listed for this stand: the game would likely wind the hunter. */
    BAD,

    /** No good directions stored for this stand. */
    UNKNOWN,

    /** Calm or variable wind; scent drifts with thermals. */
    CALM
}

object StandAdvisor {
    fun fit(stand: HuntingStand, windSpeedMs: Double, windDirectionDegrees: Int): StandWindFit = when {
        stand.goodWindMask == 0 -> StandWindFit.UNKNOWN
        windSpeedMs < CALM_WIND_MS -> StandWindFit.CALM
        stand.goodWindMask and WindSector.fromDegrees(windDirectionDegrees).bit != 0 -> StandWindFit.GOOD
        else -> StandWindFit.BAD
    }
}

/**
 * Legal shooting time for hoofed game except wild boar (Schalenwild außer Schwarzwild) under
 * § 19 Abs. 1 Nr. 4 BJagdG: night time is from 1.5 h after sunset to 1.5 h before sunrise.
 * The Länder may deviate; the app shows this as guidance, not legal advice.
 */
data class LegalDaytime(val startMillis: Long, val endMillis: Long)

object HuntingTimes {
    private const val OFFSET_MS = 90 * 60 * 1000L

    fun legalDaytime(sunDay: SunCalculator.SunDay.Normal): LegalDaytime =
        LegalDaytime(sunDay.sunriseMillis - OFFSET_MS, sunDay.sunsetMillis + OFFSET_MS)
}

/**
 * German hunting year (Jagdjahr): 1 April to 31 March. [startYear] 2026 is "2026/27".
 */
data class HuntingYear(val startYear: Int) {
    val label: String get() = "%d/%02d".format(startYear, (startYear + 1) % 100)

    fun range(zone: TimeZone): LongRange {
        val start = Calendar.getInstance(zone).apply {
            clear()
            set(startYear, Calendar.APRIL, 1, 0, 0, 0)
        }.timeInMillis
        val end = Calendar.getInstance(zone).apply {
            clear()
            set(startYear + 1, Calendar.APRIL, 1, 0, 0, 0)
        }.timeInMillis - 1
        return start..end
    }

    fun contains(timeMillis: Long, zone: TimeZone): Boolean = timeMillis in range(zone)

    companion object {
        fun of(timeMillis: Long, zone: TimeZone): HuntingYear {
            val cal = Calendar.getInstance(zone).apply { timeInMillis = timeMillis }
            val year = cal.get(Calendar.YEAR)
            return HuntingYear(if (cal.get(Calendar.MONTH) >= Calendar.APRIL) year else year - 1)
        }
    }
}

/** One line of the bag list: game type, sex/age class and count. */
data class BagLine(val wildlifeType: String, val gender: String?, val count: Int)

object BagList {
    /**
     * Counts kills per game type and sex/age class within one hunting year, ordered by type
     * and then by count.
     */
    fun summarize(records: List<HuntRecord>, year: HuntingYear, zone: TimeZone): List<BagLine> =
        records
            .filter { year.contains(it.timestamp, zone) }
            .groupBy { it.wildlifeType to it.gender }
            .map { (key, list) -> BagLine(key.first, key.second, list.size) }
            .sortedWith(compareBy<BagLine> { it.wildlifeType }.thenByDescending { it.count })

    /** Hunting years that have at least one entry, newest first, always including the current one. */
    fun years(records: List<HuntRecord>, now: Long, zone: TimeZone): List<HuntingYear> =
        (records.map { HuntingYear.of(it.timestamp, zone) } + HuntingYear.of(now, zone))
            .distinct()
            .sortedByDescending { it.startYear }
}

/** Game for which a Trichinella sample is mandatory before the meat may be used. */
fun needsTrichinaSample(wildlifeType: String, gender: String?): Boolean =
    wildlifeType == "Schwarzwild" || gender == "Dachs"
