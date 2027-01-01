package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.StreakReminder
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.RecordingLogger
import java.time.YearMonth
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class StreakReminderUseCasesTest : BadgeTestBase() {
    private val rides = FakeRideController()
    private val set = SetStreakReminderUseCase(badges, rearm)
    private val onAlarm = HandleStreakAlarmUseCase(badges, weekStreak, rides, calendar, rearm, scheduler)

    /** A Wednesday; the Saturday of this week is the 20th. */
    @BeforeTest
    fun setUp() = setNow("2027-02-17T12:00")

    @Test
    fun `a week without a ride gets the reminder on its Saturday at four`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")

        rearm()

        assertEquals(at("2027-02-20T16:00"), scheduler.scheduledAtMs)
    }

    @Test
    fun `a week with a ride leaves the phone asleep until the next Saturday`() = runTest(dispatcher) {
        rideOn("2027-02-10", "2027-02-16")

        rearm()

        assertEquals(at("2027-02-27T16:00"), scheduler.scheduledAtMs)
    }

    @Test
    fun `once the time has come the next reminder is a week later`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")
        setNow("2027-02-20T16:00")

        rearm()

        assertEquals(at("2027-02-27T16:00"), scheduler.scheduledAtMs)
    }

    @Test
    fun `there is no alarm for a streak of one week or a broken one`() = runTest(dispatcher) {
        scheduler.scheduledAtMs = 1
        rideOn("2027-02-10")
        rearm()
        assertNull(scheduler.scheduledAtMs)

        scheduler.scheduledAtMs = 1
        rideOn("2027-01-06", "2027-01-13")
        setNow("2027-03-03T12:00")
        rearm()
        assertNull(scheduler.scheduledAtMs)
    }

    @Test
    fun `the switch sets and cancels the alarm`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")

        set(isOn = false)
        assertNull(scheduler.scheduledAtMs)

        rearm()
        assertNull(scheduler.scheduledAtMs)

        set(isOn = true)
        assertEquals(at("2027-02-20T16:00"), scheduler.scheduledAtMs)

        set(isOn = false)
        setNow(SATURDAY)
        assertNull(onAlarm())
    }

    @Test
    fun `with the free week left the reminder names its month`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")
        setNow(SATURDAY)

        assertEquals(StreakReminder(weeks = 2, monthOff = YearMonth.of(2027, 2), weekLeftMs = 32 * HOUR_MS), onAlarm())
        assertEquals(at("2027-02-27T16:00"), scheduler.scheduledAtMs)
    }

    @Test
    fun `with the free week used an empty week ends the streak`() = runTest(dispatcher) {
        setNow(SATURDAY)
        // The week of the 8th was empty.
        rideOn("2027-01-27", "2027-02-03")
        assertEquals(StreakReminder(weeks = 2, monthOff = null, weekLeftMs = 32 * HOUR_MS), onAlarm())

        // The week of the 1st was empty, and that of the 8th had a ride.
        activities.delete(2)
        ride(3, "2027-02-10T07:00")
        assertEquals(StreakReminder(weeks = 2, monthOff = null, weekLeftMs = 32 * HOUR_MS), onAlarm())
    }

    @Test
    fun `nothing to say with a ride this week or a streak of one week`() = runTest(dispatcher) {
        setNow(SATURDAY)
        rideOn("2027-02-10")
        assertNull(onAlarm())

        rideOn("2027-02-03", "2027-02-10", "2027-02-16")
        assertNull(onAlarm())
    }

    @Test
    fun `a ride holds the reminder back, for it may be thrown away`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")
        setNow(SATURDAY)
        rides.live.value = LiveRide(status = RideStatus.RECORDING)

        assertNull(onAlarm())
        assertEquals(at("2027-02-20T17:00"), scheduler.scheduledAtMs)

        setNow("2027-02-20T17:00")
        rides.live.value = LiveRide()
        assertEquals(31 * HOUR_MS, onAlarm()?.weekLeftMs)
        assertEquals(at("2027-02-27T16:00"), scheduler.scheduledAtMs)
    }

    @Test
    fun `an alarm the phone held back into the next week says nothing`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")
        setNow("2027-02-21T23:00")
        assertEquals(HOUR_MS, onAlarm()?.weekLeftMs)

        setNow("2027-02-22T08:00")
        assertNull(onAlarm())
        assertEquals(at("2027-02-27T16:00"), scheduler.scheduledAtMs)
    }

    @Test
    fun `a ride too short for the streak does not stop the reminder`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")
        ride(9, "2027-02-16T07:00", km = 0.3)

        rearm()

        assertEquals(at("2027-02-20T16:00"), scheduler.scheduledAtMs)
        setNow(SATURDAY)
        assertEquals(2, onAlarm()?.weeks)
    }

    @Test
    fun `a saved ride moves the alarm, and an alarm that fails does not stop the rest`() = runTest(dispatcher) {
        rideOn("2027-02-03", "2027-02-10")
        process()
        assertEquals(at("2027-02-20T16:00"), scheduler.scheduledAtMs)

        ride(9, "2027-02-16T07:00")
        scheduler.beforeChange = { error("no alarms") }
        process()
        assertEquals(1, logger.entries.count { it.level == RecordingLogger.Level.ERROR })

        scheduler.beforeChange = {}
        process()
        assertEquals(at("2027-02-27T16:00"), scheduler.scheduledAtMs)
    }

    private fun rideOn(vararg dates: String) {
        dates.forEachIndexed { index, date -> ride(index + 1L, "${date}T07:00") }
    }

    private fun setNow(time: String) = clock.advanceBy(at(time) - clock.nowMs())

    private companion object {
        const val SATURDAY = "2027-02-20T16:00"
        const val HOUR_MS = 3_600_000L
    }
}
