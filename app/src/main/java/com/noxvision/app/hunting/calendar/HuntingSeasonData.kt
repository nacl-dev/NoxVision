package com.noxvision.app.hunting.calendar

import java.util.Calendar
import java.util.Locale

object HuntingSeasonData {

    /**
     * [displayName] is stored in kill records and exports, so it must not change. Show [label].
     */
    enum class Bundesland(val displayName: String, val label: String = displayName) {
        BADEN_WUERTTEMBERG("Baden-Wuerttemberg", "Baden-Württemberg"),
        BAYERN("Bayern"),
        BERLIN("Berlin"),
        BRANDENBURG("Brandenburg"),
        BREMEN("Bremen"),
        HAMBURG("Hamburg"),
        HESSEN("Hessen"),
        MECKLENBURG_VORPOMMERN("Mecklenburg-Vorpommern"),
        NIEDERSACHSEN("Niedersachsen"),
        NORDRHEIN_WESTFALEN("Nordrhein-Westfalen"),
        RHEINLAND_PFALZ("Rheinland-Pfalz"),
        SAARLAND("Saarland"),
        SACHSEN("Sachsen"),
        SACHSEN_ANHALT("Sachsen-Anhalt"),
        SCHLESWIG_HOLSTEIN("Schleswig-Holstein"),
        THUERINGEN("Thueringen", "Thüringen")
    }

    enum class SeasonStatus {
        OPEN,

        /** Only allowed under the condition in the notes; never shown as simply open. */
        CONDITIONAL,

        /** Listed by the state without a season; the period fields have no meaning. */
        CLOSED
    }

    /** Day the tables were last compared with the ordinances (yyyymmdd). */
    const val REVIEWED_ON = 20261223

    /** From the day after this one the screen warns that the data may be outdated (yyyymmdd). */
    const val REVIEW_DUE = 20270331

    data class HuntingSeason(
        val wildlifeType: String,
        val gender: String?,
        val startMonth: Int,
        val startDay: Int,
        val endMonth: Int,
        val endDay: Int,
        val notes: String? = null,
        val status: SeasonStatus = SeasonStatus.OPEN,
        /** Last day a temporary rule applies (yyyymmdd). */
        val validUntil: Int? = null
    ) {
        val isAllYear: Boolean
            get() = startMonth == 1 && startDay == 1 && endMonth == 12 && endDay == 31

        fun isInSeason(month: Int, day: Int): Boolean {
            if (status == SeasonStatus.CLOSED) return false
            val start = startMonth * 100 + startDay
            val end = endMonth * 100 + endDay
            val current = month * 100 + day

            return if (start <= end) {
                current in start..end
            } else {
                current >= start || current <= end
            }
        }

        /** "01.08. – 31.01." */
        fun formatSeasonPeriod(): String = String.format(
            Locale.ROOT, "%02d.%02d. – %02d.%02d.", startDay, startMonth, endDay, endMonth
        )
    }

    private val parsed: Map<Bundesland, List<HuntingSeason>> by lazy {
        HuntingSeasonTables.tables.mapValues { (_, table) -> parseSeasonTable(table) }
    }

    fun getSource(bundesland: Bundesland): SeasonSource = HuntingSeasonTables.sources.getValue(bundesland)

    fun isReviewOverdue(today: Calendar = Calendar.getInstance()): Boolean = today.toDateInt() > REVIEW_DUE

    /** All rows of the state, without temporary rules that have expired. */
    fun getSeasonsForBundesland(
        bundesland: Bundesland,
        today: Calendar = Calendar.getInstance()
    ): List<HuntingSeason> {
        val date = today.toDateInt()
        return parsed.getValue(bundesland).filter { it.validUntil == null || date <= it.validUntil }
    }

    /** Seasons open today without a special condition. */
    fun getSeasonsInEffect(
        bundesland: Bundesland,
        today: Calendar = Calendar.getInstance()
    ): List<HuntingSeason> = getSeasonsForBundesland(bundesland, today)
        .filter { it.status == SeasonStatus.OPEN && it.isInSeason(today) }

    /** Unconditional seasons that start within [withinDays], with the days until then. */
    fun getUpcomingSeasons(
        bundesland: Bundesland,
        withinDays: Int = 30,
        today: Calendar = Calendar.getInstance()
    ): List<Pair<HuntingSeason, Int>> {
        val open = getSeasonsForBundesland(bundesland, today).filter { it.status == SeasonStatus.OPEN }
        return (1..withinDays).flatMap { days ->
            val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, days) }
            val dayBefore = (day.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
            open.filter { season ->
                !season.isAllYear &&
                    season.startMonth == day.get(Calendar.MONTH) + 1 &&
                    season.startDay == day.get(Calendar.DAY_OF_MONTH) &&
                    (season.validUntil == null || day.toDateInt() <= season.validUntil) &&
                    // Two rows that follow each other without a gap are no new season.
                    open.none {
                        it.wildlifeType == season.wildlifeType && it.gender == season.gender &&
                            it.isInSeason(dayBefore)
                    }
            }.map { it to days }
        }
    }

    private fun HuntingSeason.isInSeason(day: Calendar): Boolean =
        isInSeason(day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH))

    private fun Calendar.toDateInt(): Int =
        get(Calendar.YEAR) * 10_000 + (get(Calendar.MONTH) + 1) * 100 + get(Calendar.DAY_OF_MONTH)
}

/** Parses the row format described at [HuntingSeasonTables]; throws on any malformed row. */
internal fun parseSeasonTable(table: String): List<HuntingSeasonData.HuntingSeason> =
    table.lines().map { it.trim() }.filter { it.isNotEmpty() }.flatMap { row ->
        val cells = row.split('|').map { it.trim() }
        require(cells.size in 3..5 && cells.take(3).none { it.isEmpty() }) { "Malformed season row: $row" }
        val note = cells.getOrNull(3)?.ifEmpty { null }
        val validUntil = cells.getOrNull(4)?.toInt()

        cells[2].split(',').map { it.trim() }.map { period ->
            val conditional = period.startsWith("!")
            require(!conditional || note != null) { "Conditional season without a note: $row" }
            val (start, end) = when (val range = period.removePrefix("!")) {
                "ganz", "-" -> (1 to 1) to (31 to 12)
                else -> {
                    val days = range.split('-')
                    require(days.size == 2) { "Malformed period in: $row" }
                    parseDay(days[0], row) to parseDay(days[1], row)
                }
            }
            HuntingSeasonData.HuntingSeason(
                wildlifeType = cells[0],
                gender = cells[1],
                startMonth = start.second,
                startDay = start.first,
                endMonth = end.second,
                endDay = end.first,
                notes = note,
                status = when {
                    period == "-" -> HuntingSeasonData.SeasonStatus.CLOSED
                    conditional -> HuntingSeasonData.SeasonStatus.CONDITIONAL
                    else -> HuntingSeasonData.SeasonStatus.OPEN
                },
                validUntil = validUntil
            )
        }
    }

private val daysPerMonth = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

private fun parseDay(text: String, row: String): Pair<Int, Int> {
    val (day, month) = text.split('.').map { it.toInt() }
    require(month in 1..12 && day in 1..daysPerMonth[month - 1]) { "Invalid day '$text' in: $row" }
    return day to month
}
