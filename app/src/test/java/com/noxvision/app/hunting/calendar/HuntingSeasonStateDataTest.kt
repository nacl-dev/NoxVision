package com.noxvision.app.hunting.calendar

import com.noxvision.app.hunting.calendar.HuntingSeasonData.Bundesland
import com.noxvision.app.hunting.calendar.HuntingSeasonData.SeasonStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

/** Checks the state tables themselves: complete, well-formed, and spot checks per state. */
class HuntingSeasonStateDataTest {

    private fun day(year: Int, month: Int, day: Int): Calendar = GregorianCalendar(year, month - 1, day)

    private val reviewDay = day(2026, 12, 23)

    /** Classes of [type] that are unconditionally open on [date]. */
    private fun open(state: Bundesland, type: String, date: Calendar): Set<String> =
        HuntingSeasonData.getSeasonsInEffect(state, date)
            .filter { it.wildlifeType == type }
            .flatMap { it.gender!!.split(", ") }
            .toSet()

    @Test
    fun everyStateHasATableAndASource() {
        Bundesland.entries.forEach { state ->
            val seasons = HuntingSeasonData.getSeasonsForBundesland(state, reviewDay)
            listOf("Rotwild", "Damwild", "Rehwild", "Schwarzwild", "Raubwild", "Wildenten").forEach { type ->
                assertTrue("$state has no $type", seasons.any { it.wildlifeType == type })
            }
            assertTrue("$state source", HuntingSeasonData.getSource(state).url.startsWith("https://"))
        }
    }

    @Test
    fun onlyTheClosedGroupIsClosedAndConditionsAreExplained() {
        Bundesland.entries.forEach { state ->
            HuntingSeasonData.getSeasonsForBundesland(state, reviewDay).forEach { season ->
                assertEquals(
                    "$state $season",
                    season.wildlifeType == HuntingSeasonTables.CLOSED_GROUP,
                    season.status == SeasonStatus.CLOSED
                )
                if (season.status == SeasonStatus.CONDITIONAL) assertTrue("$state $season", !season.notes.isNullOrBlank())
            }
        }
    }

    @Test
    fun protectedTimeOfLeadingFemalesIsKeptInEveryState() {
        // Doe and hind seasons never cover the time in which the young depend on them.
        Bundesland.entries.forEach { state ->
            listOf(day(2026, 5, 15), day(2026, 6, 15), day(2026, 7, 10)).forEach { date ->
                val does = open(state, "Rehwild", date)
                assertFalse("$state does on ${date.time}", does.any { it in setOf("Ricken", "Geißen", "Kitze") })
                val hinds = open(state, "Rotwild", date)
                assertFalse("$state hinds on ${date.time}", hinds.any { it in setOf("Alttiere", "Kälber", "alle") })
            }
        }
    }

    @Test
    fun roebuckSeasonStartsAsInTheOrdinances() {
        val firstDay = mapOf(
            Bundesland.BADEN_WUERTTEMBERG to (5 to 1), Bundesland.BAYERN to (4 to 16),
            Bundesland.BERLIN to (4 to 1), Bundesland.BRANDENBURG to (4 to 16),
            Bundesland.BREMEN to (5 to 1), Bundesland.HAMBURG to (5 to 1),
            Bundesland.HESSEN to (4 to 1), Bundesland.MECKLENBURG_VORPOMMERN to (4 to 16),
            Bundesland.NIEDERSACHSEN to (4 to 1), Bundesland.NORDRHEIN_WESTFALEN to (5 to 1),
            Bundesland.RHEINLAND_PFALZ to (5 to 1), Bundesland.SAARLAND to (4 to 1),
            Bundesland.SACHSEN to (4 to 16), Bundesland.SACHSEN_ANHALT to (5 to 1),
            Bundesland.SCHLESWIG_HOLSTEIN to (5 to 1), Bundesland.THUERINGEN to (5 to 1)
        )
        assertEquals(Bundesland.entries.toSet(), firstDay.keys)
        firstDay.forEach { (state, start) ->
            val first = day(2027, start.first, start.second)
            val before = (first.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
            assertTrue("$state", "Böcke" in open(state, "Rehwild", first))
            assertFalse("$state", "Böcke" in open(state, "Rehwild", before))
        }
    }

    @Test
    fun roebuckIsClosedInWinterWhereTheStateEndsInOctober() {
        val closed = Bundesland.entries.filter { "Böcke" !in open(it, "Rehwild", reviewDay) }
        assertEquals(
            setOf(
                Bundesland.BAYERN, Bundesland.BREMEN, Bundesland.HAMBURG,
                Bundesland.SACHSEN_ANHALT, Bundesland.THUERINGEN
            ),
            closed.toSet()
        )
    }

    @Test
    fun conditionalSeasonsAreNeverReportedAsOpen() {
        // Brandenburg allows greylag geese in October only to prevent crop damage.
        assertTrue(open(Bundesland.BRANDENBURG, "Gänse und Schwäne", day(2026, 10, 10)).none { it == "Graugans" })
        assertTrue("Graugans" in open(Bundesland.BRANDENBURG, "Gänse und Schwäne", day(2026, 11, 1)))
    }

    @Test
    fun generalClosedSeasonInBadenWuerttembergCoversEverySpecies() {
        listOf(day(2027, 2, 16), day(2027, 3, 15), day(2027, 4, 15)).forEach { date ->
            assertTrue("${date.time}", HuntingSeasonData.getSeasonsInEffect(Bundesland.BADEN_WUERTTEMBERG, date).isEmpty())
        }
        assertTrue("Waschbär" in open(Bundesland.BADEN_WUERTTEMBERG, "Raubwild", day(2027, 4, 16)))
    }

    @Test
    fun saxonyAnhaltFollowsTheOrdinanceOfDecember2026() {
        val state = Bundesland.SACHSEN_ANHALT
        assertFalse("Fuchs" in open(state, "Raubwild", day(2027, 7, 31)))
        assertTrue("Jungfuchs" in open(state, "Raubwild", day(2027, 7, 31)))
        assertTrue("Schmalrehe" in open(state, "Rehwild", day(2027, 1, 31)))
        assertTrue("Graugans" in open(state, "Gänse und Schwäne", day(2027, 9, 15)))
        assertTrue("Stockente" in open(state, "Wildenten", day(2027, 9, 1)))
    }

    @Test
    fun temporaryRulesDisappearAfterTheirLastDay() {
        fun wildBoarSows(date: Calendar) = "Bachen ab zwei Jahren" in open(Bundesland.THUERINGEN, "Schwarzwild", date)
        assertTrue(wildBoarSows(day(2027, 3, 31)))
        assertFalse(wildBoarSows(day(2027, 4, 1)))
        assertTrue(wildBoarSows(day(2027, 7, 1)))
    }

    @Test
    fun upcomingSkipsSeasonsThatContinueWithoutAGap() {
        // The temporary rule follows the regular season directly on 1 February.
        val upcoming = HuntingSeasonData.getUpcomingSeasons(Bundesland.THUERINGEN, 30, day(2027, 1, 20))
        assertTrue(upcoming.none { it.first.wildlifeType == "Schwarzwild" })
    }

    @Test
    fun upcomingCountsDays() {
        val upcoming = HuntingSeasonData.getUpcomingSeasons(Bundesland.BAYERN, 30, day(2027, 4, 1))
        val bucks = upcoming.single { it.first.wildlifeType == "Rehwild" && it.first.gender == "Böcke" }
        assertEquals(15, bucks.second)
    }

    @Test
    fun leapDayIsClosedWhereTheSeasonEndsOn28February() {
        val badgerMartens = HuntingSeasonData.getSeasonsInEffect(Bundesland.BAYERN, day(2028, 2, 29))
        assertTrue(badgerMartens.none { it.gender == "Steinmarder" })
    }

    @Test
    fun warnsAfterTheReviewDate() {
        assertFalse(HuntingSeasonData.isReviewOverdue(day(2027, 3, 31)))
        assertTrue(HuntingSeasonData.isReviewOverdue(day(2027, 4, 1)))
    }

    @Test
    fun malformedRowsAreRejected() {
        listOf("Rehwild|Böcke", "Rehwild|Böcke|1.13-31.1", "Rehwild|Böcke|31.4-1.5", "Rehwild|Böcke|!1.5-1.6").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { parseSeasonTable(it) }
        }
    }
}
