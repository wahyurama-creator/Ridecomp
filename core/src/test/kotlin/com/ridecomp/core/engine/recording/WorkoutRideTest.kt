package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.training.WorkoutCue
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.LapTrigger
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeIdGenerator
import com.ridecomp.core.testing.FakeRideNameProvider
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.util.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** T23.3a: a workout ridden through the whole recording pipeline, one step per lap (D-207). */
class WorkoutRideTest {
    private val repository = FakeActivityRepository()
    private var session = newSession()
    private var second = 0L
    private var northM = 0.0
    private val cues = mutableListOf<Pair<Long, WorkoutCue>>()

    // Auto laps every 100 m must stay quiet while the workout runs.
    private val settings = RideSettings(drinkIntervalMin = null, eatIntervalMin = null, autoLapM = 100.0)
    private val workout = Workout(
        name = "Tempo",
        items = listOf(
            single(StepKind.WARMUP, StepEnd.Time(60)),
            single(StepKind.WORK, StepEnd.Distance(500.0)),
            single(StepKind.COOLDOWN, StepEnd.Time(30)),
        ),
    )
    private val setup = RideSetup(settings, AltitudeSource.GPS, workout = workout)
    private val now: Long get() = RIDE_SIM_START_MS + second * 1_000

    private fun single(kind: StepKind, end: StepEnd) = WorkoutItem.Single(WorkoutStep(kind, end, StepTarget.None))

    private fun newSession() =
        RecordingSession(repository, FakeIdGenerator(), FakeRideNameProvider(), RecordingLogger())

    private suspend fun ride(seconds: Int, mps: Double = 8.0): LiveRide {
        var live: LiveRide? = null
        repeat(seconds) {
            second++
            northM += mps
            session.onLocation(LocationFix(now, -7.0 + northM * RIDE_SIM_METER_IN_LAT_DEG, 110.0, 100.0, 5.0, mps))
            live = session.tick(now)?.also { output -> output.workoutCue?.let { cues += second to it } }?.live
        }
        return requireNotNull(live)
    }

    private suspend fun laps(): List<Lap> = repository.getLaps(requireNotNull(session.activityId))

    @Test
    fun `each step becomes one lap and auto laps return after the workout`() = runTest {
        val start = assertNotNull(session.start(setup, now).getOrNull())
        assertEquals(WorkoutCue.STEP_STARTED, start.workoutCue)

        ride(170)

        val laps = laps()
        assertEquals(listOf(LapTrigger.TIME, LapTrigger.DISTANCE, LapTrigger.TIME), laps.take(3).map { it.trigger })
        assertEquals(60L, laps[0].movingS)
        assertEquals(500.0, laps[1].distanceM, 0.001)
        assertEquals(30L, laps[2].movingS)
        assertEquals(
            listOf(
                WorkoutCue.STEP_SOON,
                WorkoutCue.STEP_STARTED,
                WorkoutCue.STEP_SOON,
                WorkoutCue.STEP_STARTED,
                WorkoutCue.STEP_SOON,
                WorkoutCue.FINISHED,
            ),
            cues.map { it.second },
        )
        assertEquals(10L, cues[1].first - cues[0].first)
        val live = ride(20)
        assertTrue(assertNotNull(live.workout).isFinished)
        assertTrue(laps().size > 3, "auto laps are back")
        assertEquals(100.0, live.lap?.autoLapM)
    }

    @Test
    fun `standing still stops the step clock`() = runTest {
        session.start(setup, now)
        val before = assertNotNull(ride(30).workout?.remainingMs)

        val stopped = ride(120, mps = 0.0)

        assertEquals(RideStatus.AUTO_PAUSED, stopped.status)
        assertEquals(0, stopped.workout?.stepIndex)
        val after = assertNotNull(stopped.workout?.remainingMs)
        // A few seconds pass before the speed reads as standing still; the other ~115 s must not count.
        assertTrue(before - after < 6_000, "$before -> $after")
        assertNull(stopped.lap?.autoLapM)
    }

    @Test
    fun `a step that ends while already standing still keeps laps and ride clock equal`() = runTest {
        session.start(setup, now)
        // Stop so that the 60 s step ends within the auto-pause delay.
        var live = ride(1)
        while (assertNotNull(live.workout?.remainingMs) > 4_000) live = ride(1)
        ride(60, mps = 0.0)
        assertEquals(1, laps().size)
        ride(20)
        session.perform(RideAction.PAUSE, now)
        session.perform(RideAction.FINISH, now)

        val total = assertNotNull(repository.get(requireNotNull(session.activityId))).totals.movingS
        assertEquals(total, laps().sumOf { it.movingS })
    }

    @Test
    fun `the lap action skips the step, also while paused`() = runTest {
        session.start(setup, now)
        ride(20)
        session.perform(RideAction.PAUSE, now)

        val output = assertNotNull(session.perform(RideAction.LAP, now).getOrNull())

        assertEquals(WorkoutCue.STEP_STARTED, output.workoutCue)
        assertEquals(StepKind.WORK, output.live.workout?.step?.step?.kind)
        assertEquals(LapTrigger.MANUAL, laps().single().trigger)
    }

    @Test
    fun `a ride recovered after a crash continues in the same step`() = runTest {
        session.start(setup, now)
        val id = requireNotNull(session.activityId)
        val before = assertNotNull(ride(90).workout)
        assertEquals(1, before.stepIndex)
        cues.clear()

        session = newSession()
        val activity = assertNotNull(repository.get(id))
        assertEquals(workout, activity.workout)
        session.resume(activity, setup.copy(workout = activity.workout), RideStatus.RECORDING, now)
        val after = assertNotNull(ride(1).workout)

        assertEquals(1, after.stepIndex)
        // At most the 5 s since the last checkpoint are lost.
        assertEquals(assertNotNull(before.remainingM), assertNotNull(after.remainingM), 50.0)
        assertTrue(cues.isEmpty())
        ride(100)
        assertTrue(laps().size >= 3)
        assertEquals(500.0, laps()[1].distanceM, 0.001)
    }

    @Test
    fun `a ride recovered from the summary screen stays in the step it was in`() = runTest {
        session.start(setup, now)
        val id = requireNotNull(session.activityId)
        ride(80)
        session.perform(RideAction.PAUSE, now)
        val before = assertNotNull(session.tick(now)?.live?.workout)
        session.perform(RideAction.FINISH, now)
        assertEquals(2, laps().size)
        val topSpeed = laps()[1].maxSpeedMps

        session = newSession()
        session.resume(assertNotNull(repository.get(id)), setup, RideStatus.RECORDING, now)
        val after = assertNotNull(ride(1).workout)

        assertEquals(1, after.stepIndex)
        assertEquals(assertNotNull(before.remainingM), assertNotNull(after.remainingM), 20.0)
        ride(70)
        assertEquals(500.0, laps()[1].distanceM, 0.001)
        assertTrue(laps()[1].maxSpeedMps >= topSpeed)
    }

    @Test
    fun `a crash right after a step change never leaves the new step behind zero`() = runTest {
        session.start(setup, now)
        val id = requireNotNull(session.activityId)
        while (laps().isEmpty()) ride(1)

        session = newSession()
        session.resume(assertNotNull(repository.get(id)), setup, RideStatus.RECORDING, now)
        val live = ride(1)

        assertEquals(1, live.workout?.stepIndex)
        assertTrue(assertNotNull(live.lap).distanceM >= 0.0)
        assertTrue(live.lap.movingMs >= 0)
    }

    @Test
    fun `a ride without a workout has no guidance`() = runTest {
        val start = session.start(setup.copy(workout = null), now).getOrNull()

        assertNull(start?.workoutCue)
        assertNull(ride(30).workout)
        assertTrue(laps().isNotEmpty())
        assertTrue(cues.isEmpty())
    }
}
