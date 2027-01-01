package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.testEvent
import com.ridecomp.core.testing.testImage
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

/** The badge of an event whose challenge is done: two rides from 8 February to 9 March 2027. */
@OptIn(ExperimentalCoroutinesApi::class)
class EventBadgesTest : BadgeTestBase() {
    private val ramadan = testEvent("ramadan", "2027-02-08", "2027-03-09", EventChallenge(ChallengeKind.RIDES, 2))
    private val check = CheckEventsUseCase(events.book, book, FakeRideController(), dispatchers, logger)
    private val picture = GetEventPictureUseCase(badges, events.book)

    @BeforeTest
    fun setUp() {
        clock.setWallClock(at("2027-02-10T12:00"))
        badges.isMarked = true
    }

    private fun twoRides() {
        ride(1, "2027-02-08T07:00")
        ride(2, "2027-02-09T07:00")
    }

    @Test
    fun `the ride that completes the challenge brings the badge with its name and picture`() = runTest(dispatcher) {
        events.put(ramadan)
        ride(1, "2027-02-08T07:00")
        process()
        assertNull(badges.stored[BADGE])

        ride(2, "2027-02-09T07:00")
        process()

        assertEquals(
            EarnedBadge(
                BADGE,
                at("2027-02-09T07:00"),
                rideId = 2,
                openedAtMs = null,
                title = EventText("5 ride Ramadan", "5 Ramadan rides"),
            ),
            badges.stored[BADGE],
        )
        assertContentEquals(testImage("ramadan", EventImageKind.BADGE), badges.pictures[BADGE])
        assertEquals(listOf(BADGE), rewards(2).badges.flatMap { it.ids })
    }

    @Test
    fun `the badge stays without its ride and without its event`() = runTest(dispatcher) {
        events.put(ramadan)
        twoRides()
        process()

        assertEquals(emptyList(), book.lostWith(2).badges.filter { it.ids == setOf(BADGE) })
        book.deleteRide(2) { activities.delete(2) }
        events.files.content.clear()
        process()

        assertEquals(2, badges.stored[BADGE]?.rideId)
        assertContentEquals(testImage("ramadan", EventImageKind.BADGE), picture("ramadan", EventImageKind.BADGE))
        assertNull(picture("ramadan", EventImageKind.BANNER))
    }

    @Test
    fun `a ride saved after the event still counts while the event is on the phone`() = runTest(dispatcher) {
        events.put(ramadan)
        ride(1, "2027-02-08T07:00")
        ride(2, "2027-03-09T23:30")
        clock.setWallClock(at("2027-03-12T08:00"))

        process()

        assertEquals(2, badges.stored[BADGE]?.rideId)
    }

    @Test
    fun `switched off an event brings nothing, and its badge comes once it is on again`() = runTest(dispatcher) {
        events.put(ramadan)
        events.settings.isOn.value = false
        twoRides()
        process()
        assertNull(badges.stored[BADGE])

        events.settings.isOn.value = true
        process()

        assertEquals(2, badges.stored[BADGE]?.rideId)
    }

    @Test
    fun `an event that comes after its rides brings the badge at once`() = runTest(dispatcher) {
        twoRides()
        process()
        events.publish(ramadan)

        check()

        assertEquals(2, badges.stored[BADGE]?.rideId)
        assertNull(badges.stored[BADGE]?.openedAtMs)
    }

    @Test
    fun `before the first look at the old rides an event brings nothing`() = runTest(dispatcher) {
        badges.isMarked = false
        twoRides()
        activities.analyzedVersions.putAll(mapOf(1L to 1, 2L to 1))
        events.publish(ramadan)

        check()
        assertEquals(emptyMap(), badges.stored)

        process()
        assertEquals(at("2027-02-09T07:00"), badges.stored[BADGE]?.openedAtMs)
    }

    @Test
    fun `a picture that cannot be read puts the badge off`() = runTest(dispatcher) {
        events.put(ramadan)
        twoRides()
        val sha = ramadan.images.getValue(EventImageKind.BADGE).sha256
        val image = requireNotNull(events.files.content[sha])
        events.files.unreadable = setOf(sha)
        process()
        assertNull(badges.stored[BADGE])

        events.files.unreadable = emptySet()
        process()
        assertContentEquals(image, badges.pictures[BADGE])
    }

    private companion object {
        const val BADGE = "event:ramadan"
    }
}
