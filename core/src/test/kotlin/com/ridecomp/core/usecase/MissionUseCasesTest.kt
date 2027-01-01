package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeShelf
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.engine.badges.PickedMission
import com.ridecomp.core.engine.badges.WeekMission
import com.ridecomp.core.model.RideSample
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Picking a weekly mission and completing it (T39.7). Today is Friday 2027-01-01, in the week of 28 December. */
@OptIn(ExperimentalCoroutinesApi::class)
class MissionUseCasesTest : BadgeTestBase() {
    private val monday = LocalDate.parse("2026-12-28")
    private val pick = PickMissionUseCase(book)
    private val markShown = MarkRewardsShownUseCase(badges, book)
    private val fifteenKm = Mission(MissionKind.WEEK_KM, 15)

    private suspend fun log(): MissionLog = badges.observeMissions().first()

    private suspend fun week(): WeekMission = observeBadges().first().mission

    private suspend fun shelf(): BadgeShelf = observeBadges().first().shelves.single { it.group == BadgeGroup.MISSION }

    private fun missionBadges(): List<String> = badges.stored.keys.filter { it.startsWith("mission:") }

    @Test
    fun `the week offers missions until one is picked, and then shows how it goes`() = runTest(dispatcher) {
        process()
        assertEquals(3, week().offers.size)
        assertNull(week().picked)
        assertEquals(2, week().daysToGo)

        pick(monday, fifteenKm)
        ride(1, "2027-01-01T07:00", km = 9.0)
        process()

        assertEquals(PickedMission(monday, fifteenKm), week().picked)
        assertEquals(9.0, week().value)
        assertEquals(emptyList(), week().offers)
        assertEquals(0.0, shelf().value)
        assertNull(rewards(1).mission)
    }

    @Test
    fun `the ride that completes the mission brings it to the shelf and after the ride`() = runTest(dispatcher) {
        process()
        pick(monday, fifteenKm)
        ride(1, "2026-12-31T07:00", km = 9.0)
        ride(2, "2027-01-01T07:00", km = 8.5)
        process()

        val reward = assertNotNull(rewards(2).mission)
        assertEquals(MissionReward(fifteenKm, 17.5, done = 1, next = 5), reward)
        assertNull(rewards(1).mission)
        assertNull(rewards(null).mission)
        assertEquals(1.0, shelf().value)
        assertEquals(2, badges.stored.getValue("mission:1").rideId)
        assertNull(badges.stored.getValue("mission:1").openedAtMs)
        assertEquals(17.5, week().value)

        ride(3, "2027-01-01T09:00", km = 20.0)
        process()
        assertEquals(1, log().done)
        assertNull(rewards(3).mission)
    }

    @Test
    fun `a completed mission is told of once`() = runTest(dispatcher) {
        process()
        pick(monday, fifteenKm)
        ride(1, "2026-12-31T07:00", km = 16.0)
        process()
        val got = rewards(1)

        markShown(got)

        assertNull(rewards(1).mission)
        assertNull(rewards(1).streak)
        assertEquals(1, log().done)
        assertNotNull(week().picked?.done)
    }

    @Test
    fun `rides from before the pick count, and the mission is done at once`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-28T07:00", km = 16.0)
        process()

        pick(monday, fifteenKm)

        assertEquals(1, log().done)
        assertEquals(listOf("mission:1"), missionBadges())
        // The rider sees it on the card under their finger.
        assertNull(rewards(1).mission)
    }

    @Test
    fun `a pick stands until the next Monday`() = runTest(dispatcher) {
        process()
        pick(monday, fifteenKm)
        pick(monday, Mission(MissionKind.RIDES, 2))
        assertEquals(fifteenKm, week().picked?.mission)

        clock.advanceBy(3 * DAY_MS)

        assertNull(week().picked)
        assertEquals(3, week().offers.size)
        pick(monday.plusWeeks(1), Mission(MissionKind.RIDES, 2))
        assertEquals(MissionKind.RIDES, week().picked?.mission?.kind)
    }

    @Test
    fun `a ride of Sunday night that is saved on Monday still completes the mission`() = runTest(dispatcher) {
        process()
        pick(monday, fifteenKm)
        clock.advanceBy(3 * DAY_MS)
        ride(1, "2027-01-03T23:00", km = 16.0)
        process()

        assertEquals(fifteenKm, rewards(1).mission?.mission)
        assertEquals(1, log().done)
        assertNull(week().picked)
    }

    @Test
    fun `a mission once done stays done without its ride`() = runTest(dispatcher) {
        process()
        pick(monday, fifteenKm)
        ride(1, "2026-12-31T07:00", km = 16.0)
        process()
        assertTrue(book.lostWith(1).badges.none { it.group == BadgeGroup.MISSION })

        book.deleteRide(1) { activities.delete(1) }
        process()

        assertEquals(1, log().done)
        assertEquals(listOf("mission:1"), missionBadges())
        assertEquals(16.0, week().value)
    }

    @Test
    fun `only some numbers of missions bring a badge`() = runTest(dispatcher) {
        process()
        (0L..9L).forEach { week ->
            pick(monday.plusWeeks(week), Mission(MissionKind.RIDES, 1))
            ride(week + 1, "${monday.plusWeeks(week)}T07:00")
            process()
        }

        assertEquals(10, log().done)
        assertEquals(listOf("mission:1", "mission:5", "mission:10"), missionBadges())
        assertEquals("25", shelf().next?.key)
        assertEquals(listOf("1", "5", "10", "25", "50"), shelf().slots.map { it.key })
    }

    @Test
    fun `a badge that could not be stored is tried again with its mission`() = runTest(dispatcher) {
        process()
        pick(monday, fifteenKm)
        ride(1, "2026-12-31T07:00", km = 16.0)
        badges.beforeAdd = { if (badges.stored.containsKey("rides:1")) error("no room") }
        process()
        assertEquals(0, log().done)

        badges.beforeAdd = {}
        process()

        assertEquals(1, log().done)
        assertEquals(listOf("mission:1"), missionBadges())
    }

    @Test
    fun `a dawn mission finds the start of the ride`() = runTest(dispatcher) {
        process()
        pick(monday, Mission(MissionKind.DAWN, 1))
        // The sun rises at about 05:50 there.
        activities.samples[1] = mutableListOf(RideSample(timeMs = 0, latDeg = -7.0, lonDeg = 0.0))
        ride(1, "2026-12-29T05:00", km = 6.0)
        process()

        assertEquals(1, log().done)
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1_000L
    }
}
