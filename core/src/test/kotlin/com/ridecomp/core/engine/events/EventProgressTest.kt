package com.ridecomp.core.engine.events

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.testing.testEvent
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The challenges of an event from 8 to 10 February 2027, in Jakarta. */
class EventProgressTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val rides = mutableListOf<BadgeRide>()

    private fun ride(time: String, km: Double = 12.0, movingS: Long = 1_800) {
        val at = LocalDateTime.parse("2027-02-$time").atZone(zone).toInstant().toEpochMilli()
        rides += BadgeRide(rides.size + 1L, at, km * 1_000, 0.0, movingS, null, null, null)
    }

    private fun progress(kind: ChallengeKind, target: Int): EventProgress =
        testEvent("e-1", "2027-02-08", "2027-02-10", EventChallenge(kind, target))
            .progress(rides) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

    @Test
    fun `a ride counts when it started on a day of the event`() {
        ride("07T23:59")
        ride("08T00:00")
        ride("10T23:59")
        ride("11T00:00")

        assertEquals(2.0, progress(ChallengeKind.RIDES, 5).value)
    }

    @Test
    fun `the ride that reaches the number completes the challenge, whatever their order`() {
        ride("10T07:00")
        ride("08T07:00")
        ride("09T07:00")

        assertEquals(3L, progress(ChallengeKind.RIDES, 2).doneBy?.id)
        assertNull(progress(ChallengeKind.RIDES, 4).doneBy)
    }

    @Test
    fun `a ride too short for the streak is none here either`() {
        ride("08T07:00", km = 0.4, movingS = 60)

        assertEquals(0.0, progress(ChallengeKind.RIDES, 1).value)
        assertNull(progress(ChallengeKind.RIDES, 1).doneBy)
    }

    @Test
    fun `the total takes every ride, as the totals on screen do`() {
        ride("08T07:00", km = 0.4, movingS = 60)
        ride("09T07:00", km = 70.0)
        assertEquals(70.4, progress(ChallengeKind.TOTAL_KM, 78).value, 1e-9)
        assertNull(progress(ChallengeKind.TOTAL_KM, 78).doneBy)

        ride("10T07:00", km = 7.6)

        assertEquals(3L, progress(ChallengeKind.TOTAL_KM, 78).doneBy?.id)
    }

    @Test
    fun `one long ride is judged by the distance on screen`() {
        ride("08T07:00", km = 9.99)
        ride("09T07:00", km = 5.0)
        assertEquals(9.99, progress(ChallengeKind.LONGEST_KM, 10).value)
        assertNull(progress(ChallengeKind.LONGEST_KM, 10).doneBy)

        ride("10T07:00", km = 9.996)

        assertEquals(10.0, progress(ChallengeKind.LONGEST_KM, 10).value)
        assertEquals(3L, progress(ChallengeKind.LONGEST_KM, 10).doneBy?.id)
    }

    @Test
    fun `a text follows the language of the phone, also where Indonesian is still called in`() {
        val text = EventText("Ramadan", "Ramadan month")

        assertEquals(listOf("Ramadan", "Ramadan"), listOf("id", "in").map(text::inLanguage))
        assertEquals("Ramadan month", text.inLanguage("de"))
    }

    @Test
    fun `without rides nothing is done`() {
        ChallengeKind.entries.forEach { kind ->
            assertEquals(EventProgress(progress(kind, 1).event, 0.0, null), progress(kind, 1))
        }
    }
}
