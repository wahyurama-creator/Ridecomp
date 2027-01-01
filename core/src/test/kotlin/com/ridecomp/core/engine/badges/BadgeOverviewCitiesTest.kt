package com.ridecomp.core.engine.badges

import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.testing.testClimb
import com.ridecomp.core.testing.testPlace
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The badges of places and cities on the badge page (T39.10b). */
class BadgeOverviewCitiesTest {
    private val earned = mutableListOf<EarnedBadge>()
    private var cities = emptyList<City>()

    private fun at(time: String): Long = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

    private fun overview(): BadgeOverview = BadgeOverview.of(
        emptyList(),
        StoredBadges(earned),
        emptyMap(),
        LocalDate.parse("2026-12-10"),
        ::dateOf,
        FromSite(cities = cities),
    )

    private fun shelf(group: BadgeGroup): BadgeShelf = overview().shelves.single { it.group == group }

    private fun city(id: String, vararg spots: String) =
        City(id, id.uppercase(), spots.map { testPlace("$id.$it", 0.0, 0.0) })

    private fun spotBadge(id: String, day: String, openedAtMs: Long? = 1) {
        earned += EarnedBadge(id, at("${day}T07:00"), 1, openedAtMs, title = EventText(id, id))
    }

    @Test
    fun `the city with the most badges leads, each with its spots in the order of the list`() {
        cities = listOf(city("solo", "manahan"), city("semarang", "gombel", "tugu", "kreo"), city("bandung", "dago"))
        spotBadge("spot:semarang.kreo", "2026-12-01")
        spotBadge("spot:semarang.tugu", "2026-12-02")
        spotBadge("spot:bandung.dago", "2026-12-03")
        spotBadge("city:bandung", "2026-12-03")

        val shelves = overview().cities

        assertEquals(listOf("semarang", "bandung", "solo"), shelves.map { it.city.id })
        assertEquals(listOf(2, 1, 0), shelves.map { it.earned })
        val semarang = shelves.first()
        assertEquals(listOf("semarang.gombel", "semarang.tugu", "semarang.kreo"), semarang.spots.map { it.key })
        assertEquals(listOf(false, true, true), semarang.spots.map { it.isEarned })
        assertEquals(listOf(false, true, false), shelves.map { it.whole.isEarned })
        assertEquals(1, semarang.toGo)
    }

    @Test
    fun `a badge of a city knows its place, and how many of that city the rider has`() {
        val spots = listOf(testClimb("semarang.gombel", 0.0, 0.0), testPlace("semarang.tugu", 0.0, 0.0))
        cities = listOf(City("semarang", "Semarang", spots))
        spotBadge("spot:semarang.gombel", "2026-12-01")

        val overview = overview()
        val gombel = overview.earned.single { it.group == BadgeGroup.SPOT }

        assertEquals("semarang.gombel", gombel.place?.spot?.id)
        assertEquals(1 to 2, gombel.place?.let { it.earned to it.total })
        assertEquals("semarang.tugu", overview.cities.single().spots.last().place?.spot?.id)
        assertNull(overview.cities.single().whole.place?.spot)
        assertEquals(1, overview.cities.single().whole.place?.earned)
    }

    @Test
    fun `the shelf of the cities is that of the first one, with what the rider has in front`() {
        cities = listOf(city("semarang", "gombel", "tugu", "kreo"))
        spotBadge("spot:semarang.kreo", "2026-12-01")

        assertEquals(
            listOf("semarang.kreo", "semarang.gombel", "semarang.tugu"),
            shelf(BadgeGroup.SPOT).slots.map { it.key },
        )
    }

    @Test
    fun `without the list the badges of a city stay, without a place`() {
        spotBadge("spot:semarang.gombel", "2026-12-01")
        spotBadge("city:solo", "2026-12-02")

        val overview = overview()

        assertEquals(listOf("solo", "semarang.gombel"), overview.earned.map { it.key })
        assertEquals(listOf("solo", "semarang.gombel"), overview.unlisted.map { it.key })
        assertTrue(overview.cities.isEmpty() && overview.unlisted.all { it.place == null })
        assertEquals(listOf("solo", "semarang.gombel"), shelf(BadgeGroup.SPOT).slots.map { it.key })
    }

    @Test
    fun `a spot that left the list stays a badge of the rider`() {
        cities = listOf(city("semarang", "gombel"))
        spotBadge("spot:semarang.gombel", "2026-12-01")
        spotBadge("spot:semarang.tugu", "2026-12-02")

        assertEquals(listOf("semarang.tugu"), overview().unlisted.map { it.key })
        assertEquals(1, overview().cities.single().earned)
    }

    @Test
    fun `without a city there is no shelf for them, and a badge that lost its title is left out`() {
        listOf("spot:semarang.gombel", "city:semarang").forEach { earned += EarnedBadge(it, 0, 1, 1) }

        assertEquals(emptyList(), overview().earned)
        assertTrue(overview().shelves.none { it.group == BadgeGroup.SPOT })
    }

    @Test
    fun `the badge of the whole city is opened after that of its last spot`() {
        spotBadge("city:semarang", "2026-12-01", openedAtMs = null)
        spotBadge("spot:semarang.gombel", "2026-12-01", openedAtMs = null)

        assertEquals(listOf("semarang.gombel", "semarang"), overview().unopened.map { it.key })
    }
}
