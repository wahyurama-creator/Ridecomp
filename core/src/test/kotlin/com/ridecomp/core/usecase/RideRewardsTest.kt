package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeRideController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
/** What is shown of the badges: after a ride, and once after the update (T39.4). */
@OptIn(ExperimentalCoroutinesApi::class)
class RideRewardsTest : BadgeTestBase() {
    @Test
    fun `what a saved ride brings is known once its badges are`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-30T07:00", km = 7.0)
        val found = async { rewards(1) }
        runCurrent()
        assertEquals(false, found.isCompleted)

        process()

        val got = found.await()
        assertEquals(listOf("rides:1"), got.badges.map { it.group.id(it.key) })
        assertEquals(1, got.streak?.streak?.weeks)
        assertEquals("10", got.almostThere?.slot?.key)
        assertEquals(false, got.isEmpty)
    }

    @Test
    fun `a ride the rider goes on with is waited for again`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-30T07:00", km = 7.0)
        process()
        val saved = requireNotNull(activities.get(1))
        activities.put(saved.copy(status = ActivityStatus.PAUSED))
        activities.analyzedVersions[1] = 0
        process()
        ride(1, "2026-12-30T07:00", km = 12.0)
        val found = async { rewards(1) }
        runCurrent()
        assertEquals(false, found.isCompleted)

        process()

        assertEquals(listOf("rides:1", "longest:10"), found.await().badges.map { it.group.id(it.key) })
    }

    @Test
    fun `the streak comes once a week, with the first ride that counts`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-29T07:00", km = 0.5)
        ride(2, "2026-12-30T07:00")
        ride(3, "2026-12-31T07:00")
        process()

        assertNull(rewards(1).streak)
        assertNull(rewards(3).streak)
        val streak = requireNotNull(rewards(2).streak)

        MarkStreakShownUseCase(badges)(streak.monday)
        assertNull(rewards(2).streak)
        clock.advanceBy(4 * 24 * 60 * 60 * 1_000L)
        ride(4, "2027-01-05T07:00")
        process()
        assertEquals(2, rewards(4).streak?.streak?.weeks)
    }

    @Test
    fun `an opened badge does not come back, one left closed waits`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-30T07:00", km = 12.0)
        process()
        val open = OpenBadgesUseCase(badges, clock)

        open(rewards(1).badges.filter { it.group == BadgeGroup.RIDES })

        assertEquals(mapOf("rides:1" to clock.nowMs(), "longest:10" to null), opened())
        assertEquals(listOf("longest:10"), rewards(null).badges.map { it.group.id(it.key) })
        assertNull(rewards(null).streak)
        clock.advanceBy(1)
        open(rewards(null).badges + BadgeSlot(BadgeGroup.RIDES, "1"))
        assertEquals(clock.nowMs() - 1, opened()["rides:1"])
        assertEquals(emptyList(), rewards(1).badges)
    }

    @Test
    fun `badges from before the update are told of once`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00")
        assertEquals(false, badges.observeIsSummaryDue().first())
        process()
        assertEquals(true, badges.observeIsSummaryDue().first())
        process()
        assertEquals(true, badges.observeIsSummaryDue().first())

        MarkBadgeSummaryShownUseCase(badges)()
        ride(2, "2026-12-03T07:00", km = 30.0)
        process()

        assertEquals(false, badges.observeIsSummaryDue().first())
    }

    @Test
    fun `badges from before wait until the ride is over`() = runTest(dispatcher) {
        val rides = FakeRideController()
        val isDue = ObserveBadgeSummaryDueUseCase(badges, rides)
        ride(1, "2026-12-02T07:00")
        process()
        assertEquals(true, isDue().first())

        rides.live.value = LiveRide(status = RideStatus.RECORDING)

        assertEquals(false, isDue().first())
    }

    @Test
    fun `a new rider is told of no badges from before`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-02T07:00")
        process()

        assertEquals(false, badges.observeIsSummaryDue().first())
    }
}
