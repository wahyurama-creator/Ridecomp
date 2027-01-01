package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.testEvent
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** What Home suggests to ride for. 13 and 14 February 2027 are Saturday and Sunday. */
@OptIn(ExperimentalCoroutinesApi::class)
class RideNudgeUseCasesTest : BadgeTestBase() {
    private val rides = FakeRideController()
    private val observe =
        ObserveRideNudgesUseCase(badges, observeEvents, events.settings, rides, calendar, dispatchers)
    private val closeStreak = CloseStreakNudgeUseCase(badges)
    private val closeEvent = CloseEventNudgeUseCase(events.settings)
    private val ramadan = testEvent("ramadan", "2027-02-08", "2027-03-09")
    private val valentine = testEvent("valentine", "2027-02-12", "2027-02-14", EventChallenge(ChallengeKind.RIDES, 1))

    private suspend fun nudges(now: String = SATURDAY): RideNudges {
        clock.setWallClock(at(now))
        return observe().first()
    }

    private fun rideOn(vararg days: String) = days.forEachIndexed { index, day ->
        ride(index + 1L, "${day}T07:00")
        activities.analyzedVersions[index + 1L] = 1
    }

    @Test
    fun `at the weekend an empty week asks to keep the streak`() = runTest(dispatcher) {
        rideOn("2027-01-27", "2027-02-03")
        val monday = LocalDate.parse("2027-02-08")

        assertNull(nudges("2027-02-12T23:59").streak)
        assertEquals(StreakNudge(weeks = 2, daysLeft = 2, monday), nudges("2027-02-13T00:00").streak)
        assertEquals(StreakNudge(weeks = 2, daysLeft = 1, monday), nudges("2027-02-14T23:59").streak)
        assertNull(nudges("2027-02-15T00:00").streak)
    }

    @Test
    fun `a week with a ride or a streak of none needs no reminder`() = runTest(dispatcher) {
        assertNull(nudges().streak)

        rideOn("2027-01-20")
        assertNull(nudges().streak)

        rideOn("2027-02-03", "2027-02-09")
        assertNull(nudges().streak)
    }

    @Test
    fun `a ride too short to count leaves the week empty`() = runTest(dispatcher) {
        rideOn("2027-02-03")
        ride(9, "2027-02-10T07:00", km = 0.4)
        activities.analyzedVersions[9] = 1

        assertEquals(1, nudges().streak?.weeks)
    }

    @Test
    fun `a closed reminder comes back the next week`() = runTest(dispatcher) {
        rideOn("2027-01-27", "2027-02-03")
        closeStreak(assertNotNull(nudges().streak))

        assertNull(nudges().streak)
        assertNull(nudges("2027-02-14T12:00").streak)

        rideOn("2027-02-03", "2027-02-14")
        assertEquals(2, nudges("2027-02-20T12:00").streak?.weeks)
    }

    @Test
    fun `an event shows how far the rider is and how long it goes on`() = runTest(dispatcher) {
        events.put(ramadan)
        rideOn("2027-02-07", "2027-02-09")

        val event = assertNotNull(nudges().event)

        assertEquals("ramadan", event.progress.event.id)
        assertEquals(1.0, event.progress.value)
        assertEquals(24, event.daysToGo)
        assertEquals(0, nudges("2027-03-09T23:59").event?.daysToGo)
        assertNull(nudges("2027-03-10T00:00").event)
        assertNull(nudges("2027-02-07T23:59").event)
    }

    @Test
    fun `the event that ends first is shown, and the next one once it is done`() = runTest(dispatcher) {
        events.put(ramadan, valentine)
        assertEquals("valentine", nudges().event?.progress?.event?.id)

        rideOn("2027-02-13")
        assertEquals("ramadan", nudges().event?.progress?.event?.id)
    }

    @Test
    fun `an event whose badge the rider has stays away, also without the ride`() = runTest(dispatcher) {
        events.put(ramadan)
        badges.stored["event:ramadan"] = EarnedBadge("event:ramadan", 0, 1, null)

        assertNull(nudges().event)
    }

    @Test
    fun `a closed event stays away and leaves room for the other`() = runTest(dispatcher) {
        events.put(ramadan, valentine)

        closeEvent("valentine")
        assertEquals("ramadan", nudges().event?.progress?.event?.id)

        closeEvent("ramadan")
        assertNull(nudges("2027-03-01T12:00").event)
    }

    @Test
    fun `only the last closed events are kept`() = runTest(dispatcher) {
        repeat(30) { closeEvent("event-$it") }
        closeEvent("event-29")

        assertEquals((10..29).map { "event-$it" }, events.settings.closed.value)
    }

    @Test
    fun `during a ride nothing is read or shown`() = runTest(dispatcher) {
        events.put(ramadan)
        rideOn("2027-01-27", "2027-02-03")
        rides.live.value = LiveRide(status = RideStatus.PAUSED)
        var reads = 0
        badges.beforeRead = { reads++ }

        assertEquals(RideNudges(), nudges())
        assertEquals(0, reads)
    }

    private companion object {
        const val SATURDAY = "2027-02-13T12:00"
    }
}
