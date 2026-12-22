package com.ridecomp.core.engine.training

import com.ridecomp.core.engine.recording.LapStatus
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.LiveSensors
import com.ridecomp.core.engine.recording.RideProgress
import com.ridecomp.core.model.LapTrigger
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** T23.3a: steps, warnings, skips and target state of the live workout. */
class WorkoutGuideTest {
    private fun step(end: StepEnd, target: StepTarget = StepTarget.None) =
        WorkoutItem.Single(WorkoutStep(StepKind.WORK, end, target))

    private fun guide(vararg items: WorkoutItem) = WorkoutGuide(Workout(name = "Tempo", items = items.toList()))

    private fun lap(movingMs: Long = 0, distanceM: Double = 0.0) = LapStatus(1, movingMs, distanceM, movingMs, 0.0)

    private fun live(lap: LapStatus = lap(), sensors: LiveSensors = LiveSensors(), speedMps: Double? = null) =
        LiveRide(status = RideStatus.RECORDING, lap = lap, sensors = sensors, speedMps = speedMps)

    private val now = RideProgress(timeMs = 1_000_000, distanceM = 5_000.0, movingMs = 900_000, ascentM = 10.0)

    @Test
    fun `a time step warns once ten seconds before its end and is cut exactly at its duration`() {
        val guide = guide(step(StepEnd.Time(60)), step(StepEnd.Time(30)))
        guide.start()
        assertEquals(WorkoutCue.STEP_STARTED, guide.takeCue())
        assertNull(guide.takeCue())

        assertNull(guide.onSecond(now, lap(movingMs = 1_000), null))
        assertNull(guide.onSecond(now, lap(movingMs = 49_999), null))
        assertNull(guide.takeCue())
        assertNull(guide.onSecond(now, lap(movingMs = 50_000), null))
        assertEquals(WorkoutCue.STEP_SOON, guide.takeCue())
        assertTrue(guide.status(live()).isEndingSoon)
        assertNull(guide.onSecond(now, lap(movingMs = 51_000), null))
        assertNull(guide.takeCue())

        val cut = assertNotNull(guide.onSecond(now, lap(movingMs = 60_400), null))
        assertEquals(StepCut(now.copy(timeMs = 999_600, movingMs = 899_600), LapTrigger.TIME), cut)
        assertEquals(WorkoutCue.STEP_STARTED, guide.takeCue())
        assertFalse(guide.status(live()).isEndingSoon)
        assertTrue(guide.status(live()).isStepAnnounced)
    }

    @Test
    fun `a distance step warns by the current speed and is cut exactly at its distance`() {
        val guide = guide(step(StepEnd.Distance(1_000.0)))
        guide.start()
        guide.takeCue()

        guide.onSecond(now, lap(distanceM = 10.0), 10.0)
        guide.onSecond(now, lap(distanceM = 950.0), null)
        guide.onSecond(now, lap(distanceM = 950.0), 0.0)
        assertNull(guide.takeCue())
        guide.onSecond(now, lap(distanceM = 950.0), 5.0)
        assertEquals(WorkoutCue.STEP_SOON, guide.takeCue())

        val cut = assertNotNull(guide.onSecond(now, lap(distanceM = 1_004.0), 5.0))
        assertEquals(StepCut(now.copy(distanceM = 4_996.0), LapTrigger.DISTANCE), cut)
        assertEquals(WorkoutCue.FINISHED, guide.takeCue())
        assertFalse(guide.isActive)
        assertNull(guide.onSecond(now, lap(distanceM = 5_000.0), 5.0))
    }

    @Test
    fun `a step of ten seconds or less gives no warning of its own`() {
        val guide = guide(step(StepEnd.Time(10)), step(StepEnd.Time(60)))
        guide.start()
        guide.takeCue()

        (0..9).forEach { guide.onSecond(now, lap(movingMs = it * 1_000L), null) }

        assertNull(guide.takeCue())
        // So the step after it was not named yet: the voice says it when it begins.
        guide.onSecond(now, lap(movingMs = 10_000), null)
        assertEquals(WorkoutCue.STEP_STARTED, guide.takeCue())
        assertFalse(guide.status(live()).isStepAnnounced)
    }

    @Test
    fun `skipping moves to the next step and after the last one the workout is over`() {
        val guide = guide(step(StepEnd.Time(60)), step(StepEnd.Time(30)))
        guide.start()

        guide.onManualLap()
        assertEquals(WorkoutCue.STEP_STARTED, guide.takeCue())
        assertEquals(1, guide.status(live()).stepIndex)
        guide.onManualLap()
        assertEquals(WorkoutCue.FINISHED, guide.takeCue())
        guide.onManualLap()
        assertNull(guide.takeCue())

        val status = guide.status(live())
        assertTrue(status.isFinished)
        assertNull(status.step)
        assertEquals(0L, status.totalRemainingMs)
    }

    @Test
    fun `status tells the step, its round, the next one and what is left`() {
        val fast = WorkoutStep(StepKind.WORK, StepEnd.Time(60), StepTarget.None)
        val easy = WorkoutStep(StepKind.RECOVERY, StepEnd.Distance(500.0), StepTarget.None)
        val guide = guide(WorkoutItem.Repeat(2, listOf(fast, easy)))
        guide.restore(lapsDone = 1)
        assertNull(guide.takeCue())

        val status = guide.status(live(lap(movingMs = 20_000, distanceM = 100.0)))

        assertEquals("Tempo", status.name)
        assertEquals(1 to 4, status.stepIndex to status.stepCount)
        assertEquals(easy, status.step?.step)
        assertEquals(1 to 2, status.step?.round to status.step?.rounds)
        assertEquals(2, status.next?.round)
        assertNull(status.remainingMs)
        assertEquals(400.0, status.remainingM)
        assertEquals(60_000L, status.totalRemainingMs)
        assertEquals(900.0, status.totalRemainingM)
    }

    @Test
    fun `moving time taken back by auto pause never shows more than the step`() {
        val guide = guide(step(StepEnd.Time(60)))
        guide.start()

        assertEquals(60_000L, guide.status(live(lap(movingMs = -8_000))).remainingMs)
    }

    @Test
    fun `a ride recovered with more laps than steps is a finished workout`() {
        val guide = guide(step(StepEnd.Time(60)))

        guide.restore(lapsDone = 5)

        assertTrue(guide.status(live()).isFinished)
        assertEquals(1, guide.status(live()).stepIndex)
    }

    @Test
    fun `target state compares the matching sensor with the range`() {
        fun state(target: StepTarget, live: LiveRide): Pair<Double?, ZoneState> {
            val guide = guide(step(StepEnd.Time(60), target))
            guide.start()
            return guide.status(live).let { it.targetValue to it.targetState }
        }
        val sensors = LiveSensors(heartRateBpm = 156, cadenceRpm = 80, powerW = 300, power3sW = 260)

        assertEquals(156.0 to ZoneState.IN, state(StepTarget.HeartRate(150, 160), live(sensors = sensors)))
        assertEquals(80.0 to ZoneState.BELOW, state(StepTarget.Cadence(85, 95), live(sensors = sensors)))
        assertEquals(260.0 to ZoneState.ABOVE, state(StepTarget.Power(230, 250), live(sensors = sensors)))
        assertEquals(8.0 to ZoneState.IN, state(StepTarget.Speed(8.0, 9.0), live(speedMps = 8.0)))
        assertEquals(null to ZoneState.UNKNOWN, state(StepTarget.None, live(sensors = sensors)))
        assertEquals(null to ZoneState.UNKNOWN, state(StepTarget.HeartRate(150, 160), live()))
        // The power meter stopped sending: the last 3 s average is old.
        assertEquals(
            null to ZoneState.UNKNOWN,
            state(StepTarget.Power(230, 250), live(sensors = sensors.copy(powerW = null))),
        )
        val paused = live(sensors = sensors).copy(status = RideStatus.AUTO_PAUSED)
        assertEquals(80.0 to ZoneState.UNKNOWN, state(StepTarget.Cadence(85, 95), paused))
    }
}
