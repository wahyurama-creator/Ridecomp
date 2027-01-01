package com.ridecomp.core.engine.badges

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the Badge page shows for the rides and the badges that are stored. Thursday 2026-12-10 is today. */
class BadgeOverviewTest {
    private val rides = mutableListOf<BadgeRide>()
    private val earned = mutableListOf<EarnedBadge>()
    private var bikes = emptyMap<Long, String>()

    private fun at(time: String): Long = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

    private fun ride(day: String, km: Double = 2.0, ascentM: Double = 0.0, bikeId: Long? = null) {
        rides += BadgeRide(rides.size + 1L, at("${day}T07:00"), km * 1_000, ascentM, 0, bikeId, null, null)
    }

    private fun badge(id: String, day: String) {
        earned += EarnedBadge(id, at("${day}T07:00"), 1, 1)
    }

    private fun overview(): BadgeOverview =
        BadgeOverview.of(rides, earned, bikes, LocalDate.parse("2026-12-10"), ::dateOf)

    private fun shelf(group: BadgeGroup): BadgeShelf = overview().shelves.single { it.group == group }

    private fun BadgeShelf.keys(isEarned: Boolean): List<String> = slots.filter {
        it.isEarned == isEarned
    }.map { it.key }

    @Test
    fun `a stored id gives its group and key back`() {
        assertEquals(BadgeGroup.LONGEST_RIDE to "10", BadgeGroup.split("longest:10"))
        assertEquals(BadgeGroup.MONTH to "2026-12:1", BadgeGroup.split("month:2026-12:1"))
        assertNull(BadgeGroup.split("region:gombel"))
        assertNull(BadgeGroup.split("longest"))
    }

    @Test
    fun `a badge of a kind this version does not know is left out`() {
        badge("region:gombel", "2026-12-01")

        assertEquals(emptyList(), overview().earned)
    }

    @Test
    fun `a month that cannot be read is left out`() {
        listOf("month:garbage", "month:2026-13:1", "month:2026-12", "month:2026-12:x", "month:2026-12:4")
            .forEach { badge(it, "2026-12-01") }

        assertEquals(emptyList(), overview().earned)
    }

    @Test
    fun `without rides every badge is still to get`() {
        val page = overview()

        assertEquals(emptyList(), page.earned)
        assertTrue(page.shelves.all { shelf -> shelf.slots.none { it.isEarned } })
        assertEquals(
            listOf(
                BadgeGroup.LONGEST_RIDE,
                BadgeGroup.ASCENT,
                BadgeGroup.RIDES,
                BadgeGroup.STREAK,
                BadgeGroup.MONTH,
                BadgeGroup.MOMENT,
                BadgeGroup.SECRET,
            ),
            page.shelves.map { it.group },
        )
    }

    @Test
    fun `a shelf knows how far the next badge is`() {
        ride("2026-12-01", km = 52.4, ascentM = 300.0)
        ride("2026-12-02", km = 12.0, ascentM = 100.0)
        badge("longest:10", "2026-12-01")
        badge("longest:25", "2026-12-01")
        badge("longest:50", "2026-12-01")
        badge("ascent:132", "2026-12-01")

        val longest = shelf(BadgeGroup.LONGEST_RIDE)
        assertEquals(listOf("10", "25", "50"), longest.keys(isEarned = true))
        assertEquals(listOf("100", "150", "200"), longest.keys(isEarned = false))
        assertEquals(52.4, longest.value ?: 0.0, 0.001)
        assertEquals(100, longest.next?.target)
        assertEquals(400.0, shelf(BadgeGroup.ASCENT).value)
        assertEquals(2_329, shelf(BadgeGroup.ASCENT).next?.target)
        assertEquals(2.0, shelf(BadgeGroup.RIDES).value)
    }

    @Test
    fun `a ride too short to count is not in the number of rides`() {
        ride("2026-12-01", km = 0.4, ascentM = 30.0)

        assertEquals(0.0, shelf(BadgeGroup.RIDES).value)
        assertEquals(30.0, shelf(BadgeGroup.ASCENT).value)
        assertEquals(emptySet(), overview().streak.rideDays)
    }

    @Test
    fun `a full shelf has no next badge`() {
        listOf(132, 2_329, 3_676, 4_884, 8_849).forEach { badge("ascent:$it", "2026-12-01") }

        assertNull(shelf(BadgeGroup.ASCENT).next)
    }

    @Test
    fun `tiers go from bronze to gold`() {
        fun tiers(group: BadgeGroup) = shelf(group).slots.map { it.tier?.name?.first() }.joinToString("")

        assertEquals("BBSSGG", tiers(BadgeGroup.LONGEST_RIDE))
        assertEquals("BBSSG", tiers(BadgeGroup.ASCENT))
        assertEquals("BBSSGG", tiers(BadgeGroup.RIDES))
        assertEquals("BSSG", tiers(BadgeGroup.STREAK))
        assertEquals(BadgeTier.GOLD, BadgeSlot(BadgeGroup.PASSPORT, "merauke").tier)
        assertNull(BadgeSlot(BadgeGroup.MOMENT, "dawn").tier)
    }

    @Test
    fun `a month is one badge with the most it reached`() {
        badge("month:2026-11:1", "2026-11-05")
        badge("month:2026-11:2", "2026-11-20")

        val months = shelf(BadgeGroup.MONTH)
        assertEquals(listOf("2026-11:2"), months.keys(isEarned = true))
        assertEquals(BadgeTier.SILVER, months.slots.first().tier)
        assertEquals(YearMonth.of(2026, 11), months.slots.first().month)
        assertEquals(1, overview().earned.size)
        assertEquals(at("2026-11-20T07:00"), overview().earned.single().earned?.earnedAtMs)
    }

    @Test
    fun `the running month is there before its first challenge`() {
        badge("month:2026-11:2", "2026-11-20")
        ride("2026-11-20", km = 300.0)
        ride("2026-12-02", km = 5.0)

        val months = shelf(BadgeGroup.MONTH)
        assertEquals(listOf("2026-11:2", "2026-12:0"), months.slots.map { it.key })
        assertFalse(months.slots.last().isEarned)
        assertNull(months.slots.last().tier)
        assertEquals(0.0, months.value)
    }

    @Test
    fun `the running month counts its challenges`() {
        badge("month:2026-12:1", "2026-12-02")
        // Enough for the distance, not for the climbing and the number of rides.
        ride("2026-12-02", km = 1_000.0)

        assertEquals(listOf("2026-12:1"), shelf(BadgeGroup.MONTH).slots.map { it.key })
        assertEquals(1.0, shelf(BadgeGroup.MONTH).value)
    }

    @Test
    fun `the shelf of bikes shows the nearest one`() {
        bikes = mapOf(1L to "Strattos", 2L to "", 3L to "MTB")
        ride("2026-12-01", km = 400.0, bikeId = 1)
        ride("2026-12-02", km = 700.0, bikeId = 2)
        ride("2026-12-03", km = 1_200.0, bikeId = 3)
        ride("2026-12-04", km = 900.0, bikeId = 9)
        badge("bike:3", "2026-12-03")

        val shelf = shelf(BadgeGroup.BIKE)
        assertEquals(listOf("3", "2"), shelf.slots.map { it.key })
        assertEquals(700.0, shelf.value)
        assertEquals(1_000, shelf.next?.target)
        assertEquals("", overview().bikeNames["2"])
    }

    @Test
    fun `a badge of a deleted bike stays`() {
        badge("bike:3", "2026-12-03")

        assertEquals(listOf("3"), shelf(BadgeGroup.BIKE).keys(isEarned = true))
        assertNull(shelf(BadgeGroup.BIKE).value)
        assertNull(overview().bikeNames["3"])
    }

    @Test
    fun `stamps are not in the list of badges, the end of the passport is`() {
        badge("stamp:banda_aceh", "2026-12-01")
        badge("rides:1", "2026-12-01")
        badge("passport:merauke", "2026-12-03")

        assertEquals(listOf("passport:merauke", "rides:1"), overview().earned.map { it.group.id(it.key) })
        assertEquals(setOf("banda_aceh"), overview().stamps)
        assertTrue(overview().shelves.none { it.group == BadgeGroup.PASSPORT || it.group == BadgeGroup.STAMP })
    }

    @Test
    fun `the passport follows the distance of every ride`() {
        ride("2026-12-01", km = 500.0)
        ride("2026-12-02", km = 0.5)

        val passport = overview().passport
        assertEquals(500_500.0, passport.totalM)
        assertEquals("medan", passport.last.id)
        assertEquals("pematangsiantar", passport.next?.id)
    }

    @Test
    fun `the streak comes with its days, weeks and next badge`() {
        ride("2026-11-24")
        ride("2026-12-08")
        ride("2026-12-10")
        badge("streak:4", "2026-06-01")

        val streak = overview().streak
        assertEquals(2, streak.streak.weeks)
        assertEquals(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), streak.rideDays)
        assertEquals(12, streak.nextTarget)
        assertEquals(2.0, shelf(BadgeGroup.STREAK).value)
        assertEquals(LocalDate.parse("2026-12-10"), streak.today)
        assertEquals(
            listOf(WeekMark.RIDDEN, WeekMark.OFF, WeekMark.RIDDEN),
            streak.recentWeeks.takeLast(3).map { it.mark },
        )
        assertEquals(7, streak.recentWeeks.size)
    }

    @Test
    fun `no streak badge is left after the last one`() {
        listOf(4, 12, 26, 52).forEach { badge("streak:$it", "2026-06-01") }

        assertNull(overview().streak.nextTarget)
    }
}
