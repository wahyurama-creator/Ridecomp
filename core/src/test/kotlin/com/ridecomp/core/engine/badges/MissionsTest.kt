package com.ridecomp.core.engine.badges

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** The weekly missions (T39.7), in the time zone of Semarang. The week of Monday 2027-02-08 is running. */
class MissionsTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val rides = mutableListOf<BadgeRide>()
    private val monday = LocalDate.parse("2027-02-08")

    private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun ride(day: String, km: Double = 10.0, ascentM: Double = 0.0, movingS: Long = 3_600): BadgeRide {
        val at = LocalDateTime.parse(if ('T' in day) day else "${day}T07:00").atZone(zone).toInstant().toEpochMilli()
        return BadgeRide(rides.size + 1L, at, km * 1_000, ascentM, movingS, null, null, null).also { rides += it }
    }

    /** Of every kind for this rider, also those not shown this week. */
    private fun targets(): Map<MissionKind, Int> =
        possibleMissions(rides, monday, ::dateOf).associate { it.kind to it.target }

    private fun progress(kind: MissionKind, target: Int): MissionProgress =
        Mission(kind, target).progress(monday, rides, ::dateOf)

    @Test
    fun `a new rider gets light missions`() {
        val light = listOf(
            Mission(MissionKind.WEEK_KM, 15),
            Mission(MissionKind.LONGEST_KM, 10),
            Mission(MissionKind.RIDES, 2),
        )
        assertEquals(light, missionOffers(rides, monday, ::dateOf))

        // One week is no habit yet.
        ride("2027-02-02", km = 200.0)
        assertEquals(light, missionOffers(rides, monday, ::dateOf))
    }

    @Test
    fun `targets are about a tenth above the habit`() {
        listOf("2027-01-18", "2027-01-25", "2027-02-01").forEach { week ->
            ride(week, km = 27.0, ascentM = 250.0)
            ride(LocalDate.parse(week).plusDays(5).toString(), km = 14.0, ascentM = 100.0)
        }

        assertEquals(
            mapOf(
                MissionKind.WEEK_KM to 45,
                MissionKind.LONGEST_KM to 30,
                MissionKind.RIDES to 3,
                MissionKind.ASCENT_M to 400,
                MissionKind.DAWN to 1,
            ),
            targets(),
        )
    }

    @Test
    fun `one big week does not move the targets, also with only two weeks`() {
        ride("2027-01-25", km = 20.0)
        ride("2027-02-01", km = 200.0)
        assertEquals(25, targets()[MissionKind.WEEK_KM])

        ride("2027-01-18", km = 20.0)
        assertEquals(25, targets()[MissionKind.WEEK_KM])
    }

    @Test
    fun `a target is above the habit also where rounding would bring it below`() {
        // 11 km and a tenth is 12.1, which rounds to 10.
        ride("2027-01-25", km = 5.5)
        ride("2027-01-26", km = 5.5)
        ride("2027-02-01", km = 5.5)
        ride("2027-02-02", km = 5.5)

        assertEquals(15, targets()[MissionKind.WEEK_KM])
    }

    @Test
    fun `targets stay within their limits`() {
        listOf("2027-01-25", "2027-02-01").forEach { week ->
            (0L..5L).forEach { ride(LocalDate.parse(week).plusDays(it).toString(), km = 160.0, ascentM = 900.0) }
        }
        assertEquals(
            mapOf(
                MissionKind.WEEK_KM to 300,
                MissionKind.LONGEST_KM to 150,
                MissionKind.RIDES to 5,
                MissionKind.ASCENT_M to 3_000,
                MissionKind.DAWN to 1,
            ),
            targets(),
        )

        rides.clear()
        listOf("2027-01-25", "2027-02-01").forEach { ride(it, km = 1.0, ascentM = 60.0) }
        assertEquals(10, targets()[MissionKind.WEEK_KM])
        assertEquals(100, targets()[MissionKind.ASCENT_M])
        assertEquals(2, targets()[MissionKind.RIDES])
    }

    @Test
    fun `a rider on flat roads gets no climbing mission`() {
        listOf("2027-01-25", "2027-02-01").forEach { ride(it, km = 30.0, ascentM = 49.0) }

        assertNull(targets()[MissionKind.ASCENT_M])
    }

    @Test
    fun `one ride as far as the whole week is left out`() {
        listOf("2027-01-25", "2027-02-01").forEach { ride(it, km = 41.0, ascentM = 300.0) }

        assertEquals(45, targets()[MissionKind.WEEK_KM])
        assertNull(targets()[MissionKind.LONGEST_KM])
    }

    @Test
    fun `only the eight weeks before this one make the habit`() {
        ride("2026-12-13", km = 100.0) // the ninth week back
        ride("2026-12-14", km = 30.0) // the eighth
        ride("2027-02-07T23:59", km = 40.0) // a third week would make this one the middle
        ride("2027-02-08", km = 100.0)
        ride("2027-02-09", km = 100.0)

        assertEquals(35, targets()[MissionKind.WEEK_KM])
    }

    @Test
    fun `a week with only a ride that does not count is no habit`() {
        ride("2027-01-25", km = 0.5, movingS = 60)
        ride("2027-02-01", km = 30.0)

        assertEquals(15, targets()[MissionKind.WEEK_KM])
    }

    @Test
    fun `a week shows three kinds, in turn, and the same ones all week`() {
        listOf("2027-01-25", "2027-02-01").forEach { week ->
            ride(week, km = 20.0, ascentM = 200.0)
            ride(LocalDate.parse(week).plusDays(1).toString(), km = 15.0, ascentM = 200.0)
        }
        val weeks = (0L..4L).map { week -> missionOffers(rides, monday.plusWeeks(week), ::dateOf).map { it.kind } }

        weeks.forEach { kinds ->
            assertEquals(3, kinds.toSet().size)
            assertEquals(kinds.sorted(), kinds)
        }
        assertEquals(MissionKind.entries.toSet(), weeks.flatten().toSet())
        weeks.zipWithNext { a, b -> assertNotEquals(a, b) }

        val before = missionOffers(rides, monday, ::dateOf)
        ride("2027-02-09", km = 90.0, ascentM = 900.0)
        assertEquals(before, missionOffers(rides, monday, ::dateOf))
    }

    @Test
    fun `distance and climb of the week add up, and the ride that reaches them completes the mission`() {
        ride("2027-02-07T23:59", km = 100.0, ascentM = 900.0)
        ride("2027-02-08T00:00", km = 20.0, ascentM = 150.0)
        val second = ride("2027-02-10", km = 25.0, ascentM = 250.0)
        ride("2027-02-14T23:59", km = 2.0, ascentM = 5.0)
        ride("2027-02-15T00:00", km = 100.0, ascentM = 900.0)

        assertEquals(MissionProgress(47.0, second), progress(MissionKind.WEEK_KM, 45))
        assertEquals(MissionProgress(405.0, second), progress(MissionKind.ASCENT_M, 400))
        assertEquals(MissionProgress(47.0, null), progress(MissionKind.WEEK_KM, 50))
    }

    @Test
    fun `one ride must reach the distance alone, as the app shows it`() {
        ride("2027-02-08", km = 20.0)
        ride("2027-02-09", km = 29.994)
        assertEquals(MissionProgress(29.99, null), progress(MissionKind.LONGEST_KM, 30))

        val enough = ride("2027-02-10", km = 29.995)
        assertEquals(MissionProgress(30.0, enough), progress(MissionKind.LONGEST_KM, 30))
    }

    @Test
    fun `rides that do not count are left out of their number`() {
        ride("2027-02-08")
        ride("2027-02-09", km = 0.4, movingS = 60)
        assertEquals(MissionProgress(1.0, null), progress(MissionKind.RIDES, 2))

        val second = ride("2027-02-10", km = 0.0, movingS = 600)
        assertEquals(MissionProgress(2.0, second), progress(MissionKind.RIDES, 2))
    }

    /** Sunrise in Semarang on that day is at 05:44. */
    @Test
    fun `a dawn mission takes the same start as the dawn badge`() {
        fun outside(time: String, km: Double = 6.0) =
            ride(time, km).copy(startLatDeg = -6.99, startLonDeg = 110.42).also { rides[rides.lastIndex] = it }
        ride("2027-02-10T05:30", km = 6.0)
        outside("2027-02-10T06:30")
        outside("2027-02-10T05:30", km = 4.9)
        assertEquals(MissionProgress(0.0, null), progress(MissionKind.DAWN, 1))

        val dawn = outside("2027-02-11T05:00")
        assertEquals(MissionProgress(1.0, dawn), progress(MissionKind.DAWN, 1))
    }
}
