package com.ridecomp.core.usecase

import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.ShareEvent
import com.ridecomp.core.testing.testEvent
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** The events whose cards a ride can have (T39.6b): Ramadan to 9 March, Lebaran from that day to the 16th. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShareEventsTest : BadgeTestBase() {
    private val ramadan = testEvent("ramadan", "2027-02-08", "2027-03-09", EventChallenge(ChallengeKind.RIDES, 2))
    private val lebaran = testEvent("lebaran", "2027-03-09", "2027-03-16", EventChallenge(ChallengeKind.TOTAL_KM, 50))
    private val observe = ObserveShareEventsUseCase(activities, events.book, badges, calendar, dispatchers)

    private suspend fun of(rideId: Long): List<ShareEvent> = observe(rideId).first()

    @BeforeTest
    fun setUp() {
        badges.isMarked = true
        events.put(lebaran, ramadan)
    }

    @Test
    fun `a ride has the cards of the events it started in until seven days after them`() = runTest(dispatcher) {
        ride(1, "2027-02-07T23:59")
        ride(2, "2027-02-08T00:00")
        ride(3, "2027-03-09T23:59")
        process()

        clock.setWallClock(at("2027-02-20T12:00"))
        assertEquals(emptyList(), of(1))
        assertEquals(listOf("ramadan"), of(2).map { it.event.id })

        clock.setWallClock(at("2027-03-09T23:59"))
        assertEquals(listOf("ramadan", "lebaran"), of(3).map { it.event.id })
        assertEquals(listOf("ramadan"), of(2).map { it.event.id })

        clock.setWallClock(at("2027-03-16T23:59"))
        assertEquals(listOf("ramadan", "lebaran"), of(3).map { it.event.id })
        assertEquals(listOf(true, false), of(3).map { it.isOver })

        clock.setWallClock(at("2027-03-17T00:00"))
        assertEquals(listOf("lebaran"), of(3).map { it.event.id })
        assertEquals(emptyList(), of(2))
        assertEquals(emptyList(), of(99))
    }

    @Test
    fun `no cards while the events are off`() = runTest(dispatcher) {
        ride(1, "2027-02-08T07:00")
        process()
        clock.setWallClock(at("2027-02-08T12:00"))
        events.settings.isOn.value = false

        assertEquals(emptyList(), of(1))
    }

    @Test
    fun `the result adds up the rides until the challenge was done`() = runTest(dispatcher) {
        clock.setWallClock(at("2027-02-20T12:00"))
        ride(1, "2027-02-07T07:00", km = 100.0)
        ride(2, "2027-02-08T07:00", km = 10.0, ascentM = 100.0)
        process()
        val open = of(2).single()
        assertNull(open.doneAtMs)
        assertEquals(1, open.left)
        assertEquals(10_000.0, open.totals.distanceM)

        ride(3, "2027-02-09T07:00", km = 20.0, ascentM = 50.0)
        ride(4, "2027-02-10T07:00", km = 40.0)
        process()
        val done = of(4).single()

        assertEquals(at("2027-02-09T07:00"), done.doneAtMs)
        assertEquals(0, done.left)
        assertEquals(30_000.0, done.totals.distanceM)
        assertEquals(150.0, done.totals.ascentM)
    }

    @Test
    fun `the card stays open when a ride of the done challenge is deleted`() = runTest(dispatcher) {
        clock.setWallClock(at("2027-02-20T12:00"))
        ride(1, "2027-02-08T07:00")
        ride(2, "2027-02-09T07:00")
        process()
        book.deleteRide(1) { activities.delete(1) }

        assertEquals(at("2027-02-09T07:00"), of(2).single().doneAtMs)
    }

    @Test
    fun `what is left of a distance is never rounded down`() = runTest(dispatcher) {
        clock.setWallClock(at("2027-03-10T12:00"))
        ride(1, "2027-03-10T07:00", km = 19.7)
        process()

        assertEquals(31, of(1).single().left)
    }

    @Test
    fun `the page follows when the ride that completes the challenge is analyzed`() = runTest(dispatcher) {
        clock.setWallClock(at("2027-02-20T12:00"))
        ride(1, "2027-02-08T07:00")
        process()
        ride(2, "2027-02-09T07:00")
        val seen = mutableListOf<List<ShareEvent>>()
        val job = launch { observe(2).toList(seen) }
        runCurrent()
        assertNull(seen.last().single().doneAtMs)

        process()
        runCurrent()

        assertEquals(at("2027-02-09T07:00"), seen.last().single().doneAtMs)
        job.cancel()
    }
}
