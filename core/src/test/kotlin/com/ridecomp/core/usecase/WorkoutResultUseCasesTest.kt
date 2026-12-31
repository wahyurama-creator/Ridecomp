package com.ridecomp.core.usecase

import com.ridecomp.core.engine.training.ZoneState
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.LapTrigger
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class WorkoutResultUseCasesTest {
    private val repository = FakeActivityRepository()
    private val load = LoadWorkoutResultUseCase(repository)

    private suspend fun ride(vararg targets: StepTarget): Long {
        val steps = targets.map { WorkoutItem.Single(WorkoutStep(StepKind.WORK, StepEnd.Time(10), it)) }
        return repository.create(NewActivity("u", "Ride", 0, workout = Workout(name = "Tempo", items = steps)))
    }

    private fun lap(index: Int, fromS: Int, toS: Int, trigger: LapTrigger = LapTrigger.TIME) = Lap(
        index = index,
        startTimeMs = fromS * 1_000L + OFFSET_MS,
        endTimeMs = toS * 1_000L + OFFSET_MS,
        distanceM = 100.0,
        movingS = (toS - fromS).toLong(),
        avgSpeedMps = 8.0,
        maxSpeedMps = 9.0,
        ascentM = 0.0,
        trigger = trigger,
    )

    private suspend fun samples(id: Long, seconds: IntRange, make: (Int) -> RideSample) =
        repository.appendSamples(id, seconds.map { make(it).copy(timeMs = it * 1_000L) })

    private fun heartRate(bpm: Int?) = RideSample(0, heartRateBpm = bpm)

    private suspend fun result(id: Long): WorkoutResult = assertNotNull(load(id))

    @Test
    fun `a ride without a workout or an unknown ride has no result`() = runTest {
        assertNull(load(repository.create(NewActivity("u", "Ride", 0))))
        assertNull(load(99))
    }

    @Test
    fun `every second counts in the step of its lap, the closing second included`() = runTest {
        val id = ride(HR, HR)
        repository.saveLap(id, lap(0, 0, 10))
        repository.saveLap(id, lap(1, 10, 20))
        // A normal lap after the workout.
        repository.saveLap(id, lap(2, 20, 30))
        samples(id, 1..10) { heartRate(150) }
        samples(id, 11..20) { heartRate(if (it <= 14) 170 else 150) }
        samples(id, 21..30) { heartRate(90) }

        val result = result(id)

        assertEquals("Tempo", result.name)
        assertEquals(listOf(TargetSeconds(inTarget = 10), TargetSeconds(0, 6, 4)), result.steps.map { it.seconds })
        assertEquals(listOf<Int?>(100, 60), result.steps.map { it.seconds.percent })
        assertEquals(listOf(ZoneState.IN, ZoneState.ABOVE), result.steps.map { it.seconds.state })
        assertEquals(80, result.seconds.percent)
        assertEquals(listOf<Double?>(150.0, 158.0), result.steps.map { it.actual })
    }

    @Test
    fun `skipped, ended early and not ridden steps are told apart`() = runTest {
        val id = ride(HR, HR, HR, HR)
        repository.saveLap(id, lap(0, 0, 10))
        repository.saveLap(id, lap(1, 10, 13, LapTrigger.MANUAL))
        repository.saveLap(id, lap(2, 13, 16, LapTrigger.MANUAL))
        repository.appendEvents(id, listOf(RideEvent(16_000L + OFFSET_MS, RideEventType.STOP)))
        samples(id, 1..16) { heartRate(150) }

        val steps = result(id).steps

        assertEquals(
            listOf(
                WorkoutStepOutcome.DONE,
                WorkoutStepOutcome.SKIPPED,
                WorkoutStepOutcome.ENDED_EARLY,
                WorkoutStepOutcome.NOT_RIDDEN,
            ),
            steps.map { it.outcome },
        )
        // Only the ridden part of a skipped step counts.
        assertEquals(listOf(10, 3, 3, 0), steps.map { it.seconds.measured })
        assertNull(steps[3].actual)
    }

    @Test
    fun `standing still before the auto pause is left out`() = runTest {
        val id = ride(SPEED)
        repository.saveLap(id, lap(0, 0, 40))
        repository.appendEvents(
            id,
            listOf(
                RideEvent(5_000L + OFFSET_MS, RideEventType.AUTO_PAUSE),
                RideEvent(20_000L + OFFSET_MS, RideEventType.AUTO_RESUME),
            ),
        )
        samples(id, 1..5) { RideSample(0, speedMps = 8.0) }
        samples(id, 6..9) { RideSample(0, speedMps = 0.0) }
        samples(id, 20..24) { RideSample(0, speedMps = 8.0) }

        assertEquals(TargetSeconds(inTarget = 10), result(id).seconds)
    }

    @Test
    fun `riding on after a crash during an auto pause counts again`() = runTest {
        val id = ride(SPEED)
        repository.saveLap(id, lap(0, 0, 40))
        val events = listOf(
            RideEvent(2_000, RideEventType.AUTO_PAUSE),
            RideEvent(10_000, RideEventType.GAP),
            RideEvent(14_000, RideEventType.PAUSE),
            RideEvent(20_000, RideEventType.RESUME),
        )
        repository.appendEvents(id, events)
        samples(id, 1..4) { RideSample(0, speedMps = 8.0) }
        samples(id, 11..13) { RideSample(0, speedMps = 8.0) }

        assertEquals(5, result(id).seconds.inTarget)
    }

    @Test
    fun `a stall within the auto pause delay does not end the standing still`() = runTest {
        val id = ride(SPEED)
        repository.saveLap(id, lap(0, 0, 40))
        val events = listOf(
            RideEvent(2_000, RideEventType.AUTO_PAUSE),
            RideEvent(9_000, RideEventType.GAP),
            RideEvent(20_000, RideEventType.AUTO_RESUME),
        )
        repository.appendEvents(id, events)
        samples(id, 1..2) { RideSample(0, speedMps = 8.0) }
        samples(id, 9..12) { RideSample(0, speedMps = 0.0) }
        samples(id, 20..22) { RideSample(0, speedMps = 8.0) }

        assertEquals(TargetSeconds(inTarget = 5), result(id).seconds)
    }

    @Test
    fun `seconds of a lap that was not stored are not the next step's`() = runTest {
        val id = ride(HR, HR, HR)
        repository.saveLap(id, lap(0, 0, 10))
        repository.saveLap(id, lap(2, 20, 30))
        samples(id, 1..10) { heartRate(150) }
        samples(id, 11..20) { heartRate(200) }
        samples(id, 21..30) { heartRate(150) }

        val result = result(id)

        assertEquals(listOf(10, 0, 10), result.steps.map { it.seconds.measured })
        assertEquals(100, result.seconds.percent)
        assertEquals(2, result.doneCount)
    }

    @Test
    fun `seconds without the sensor are not measured`() = runTest {
        val id = ride(HR, StepTarget.Power(190, 210), StepTarget.None)
        listOf(lap(0, 0, 10), lap(1, 10, 20), lap(2, 20, 30)).forEach { repository.saveLap(id, it) }
        samples(id, 1..30) { heartRate(150.takeIf { _ -> it <= 4 }) }

        val result = result(id)

        assertEquals(TargetSeconds(inTarget = 4), result.steps[0].seconds)
        // Estimated power never stands in for a power meter (D-191).
        assertEquals(listOf(null, null), result.steps.drop(1).map { it.seconds.percent })
        assertEquals(listOf(null, null), result.steps.drop(1).map { it.actual })
        assertEquals(ZoneState.UNKNOWN, result.steps[1].seconds.state)
        assertEquals(100, result.seconds.percent)
    }

    @Test
    fun `power is judged by its 3 s average as on the ride screen`() = runTest {
        val id = ride(StepTarget.Power(190, 210))
        repository.saveLap(id, lap(0, 0, 9))
        // 200 W on average with single seconds far off; only the second one averages 250 W.
        samples(id, 1..9) { RideSample(0, powerW = listOf(100, 200, 300)[it % 3]) }

        val step = result(id).steps.single()

        assertEquals(TargetSeconds(inTarget = 8, above = 1), step.seconds)
        // (8 × 200 + 250) / 9: the values the seconds were judged by.
        assertEquals(205.6, assertNotNull(step.actual), 0.1)
    }

    @Test
    fun `a power dropout does not pull the 3 s average down`() = runTest {
        val id = ride(StepTarget.Power(190, 210))
        repository.saveLap(id, lap(0, 0, 20))
        samples(id, 1..20) { RideSample(0, powerW = if (it in 8..14) null else 200) }

        val step = result(id).steps.single()

        assertEquals(TargetSeconds(inTarget = 13), step.seconds)
        assertEquals(200.0, step.actual)
    }

    @Test
    fun `the power before a dropout is not in the 3 s average after it`() = runTest {
        val id = ride(StepTarget.Power(190, 210))
        repository.saveLap(id, lap(0, 0, 20))
        samples(id, 1..7) { RideSample(0, powerW = 300) }
        samples(id, 8..14) { RideSample(0) }
        samples(id, 15..20) { RideSample(0, powerW = 200) }

        assertEquals(TargetSeconds(inTarget = 6, above = 7), result(id).steps.single().seconds)
    }

    @Test
    fun `cadence below the target is told as below`() = runTest {
        val id = ride(StepTarget.Cadence(85, 95))
        repository.saveLap(id, lap(0, 0, 10))
        samples(id, 1..10) { RideSample(0, cadenceRpm = if (it <= 5) 0 else 80) }

        val seconds = result(id).seconds

        assertEquals(0, seconds.percent)
        assertEquals(ZoneState.BELOW, seconds.state)
        // Coasting is below the target but not in the average, as in the ride totals.
        assertEquals(80.0, result(id).steps.single().actual)
    }

    private companion object {
        val HR = StepTarget.HeartRate(140, 160)
        val SPEED = StepTarget.Speed(7.0, 9.0)

        /** Ticks are not on whole seconds; samples are. */
        const val OFFSET_MS = 300L
    }
}
