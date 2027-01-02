package com.ridecomp.core.usecase

import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T23.1: structured workout model — flatten, validate, zone targets, built-in templates. */
class WorkoutUseCasesTest {
    private val flatten = FlattenWorkoutUseCase()
    private val validate = ValidateWorkoutUseCase()
    private val zoneTarget = ResolveZoneTargetUseCase()

    private fun minutes(m: Int) = StepEnd.Time(m * Units.SECONDS_PER_MINUTE)

    private val warmup = WorkoutStep(StepKind.WARMUP, minutes(15), StepTarget.None)
    private val work = WorkoutStep(StepKind.WORK, minutes(20), StepTarget.Power(230, 250))
    private val recovery = WorkoutStep(StepKind.RECOVERY, StepEnd.Distance(1_000.0), StepTarget.Cadence(85, 95))

    private val tempo = Workout(
        name = "Tempo",
        items = listOf(
            WorkoutItem.Single(warmup),
            WorkoutItem.Repeat(2, listOf(work, recovery)),
            WorkoutItem.Single(warmup.copy(kind = StepKind.COOLDOWN)),
        ),
    )

    @Test
    fun `flatten expands repeat blocks in order with round labels`() {
        val flat = flatten(tempo)

        assertEquals(6, flat.size)
        assertEquals(listOf(null, 1, 1, 2, 2, null), flat.map { it.round })
        assertEquals(listOf(null, 2, 2, 2, 2, null), flat.map { it.rounds })
        assertEquals(StepKind.RECOVERY, flat[4].step.kind)
        assertEquals(StepKind.COOLDOWN, flat.last().step.kind)
    }

    @Test
    fun `totals sum time and distance separately`() {
        val totals = workoutTotals(flatten(tempo))

        assertEquals((15 + 20 + 20 + 15) * Units.SECONDS_PER_MINUTE, totals.durationS)
        assertEquals(2_000.0, totals.distanceM)
        assertEquals(6, totals.stepCount)
    }

    @Test
    fun `valid workout has no issues`() {
        assertTrue(validate(tempo).isEmpty())
    }

    @Test
    fun `validation catches every invalid case`() {
        assertEquals(
            setOf(WorkoutIssue.EMPTY, WorkoutIssue.BLANK_NAME),
            validate(Workout(name = " ", items = emptyList())),
        )
        assertEquals(
            setOf(WorkoutIssue.BAD_END),
            validate(tempo.copy(items = listOf(WorkoutItem.Single(warmup.copy(end = StepEnd.Time(0)))))),
        )
        assertEquals(
            setOf(WorkoutIssue.BAD_END),
            validate(tempo.copy(items = listOf(WorkoutItem.Single(warmup.copy(end = StepEnd.Distance(-1.0)))))),
        )
        assertEquals(
            setOf(WorkoutIssue.BAD_TARGET),
            validate(tempo.copy(items = listOf(WorkoutItem.Single(work.copy(target = StepTarget.Power(300, 200)))))),
        )
        assertEquals(
            setOf(WorkoutIssue.BAD_REPEAT),
            validate(tempo.copy(items = listOf(WorkoutItem.Repeat(0, listOf(work))))),
        )
        assertEquals(
            setOf(WorkoutIssue.BAD_REPEAT),
            validate(tempo.copy(items = listOf(WorkoutItem.Repeat(2, emptyList())))),
        )
        assertEquals(
            setOf(WorkoutIssue.NAME_TOO_LONG),
            validate(tempo.copy(name = "x".repeat(WorkoutConfig.MAX_NAME_LENGTH + 1))),
        )
    }

    @Test
    fun `too many steps after flattening is rejected`() {
        val huge = tempo.copy(
            items = listOf(WorkoutItem.Repeat(WorkoutConfig.MAX_REPEAT, listOf(work, recovery, work))),
        )

        assertTrue(WorkoutIssue.TOO_MANY_STEPS in validate(huge))
    }

    @Test
    fun `heart rate zone uses hr max percent bounds`() {
        assertEquals(StepTarget.HeartRate(160, 179), zoneTarget.heartRate(zone = 4, hrMaxBpm = 200))
        assertEquals(StepTarget.HeartRate(0, 119), zoneTarget.heartRate(zone = 1, hrMaxBpm = 200))
        assertEquals(StepTarget.HeartRate(180, 200), zoneTarget.heartRate(zone = 5, hrMaxBpm = 200))
        // 70 % of 185 is 129.5: 129 bpm is still zone 2 on the ride screen and in the summary.
        assertEquals(StepTarget.HeartRate(111, 129), zoneTarget.heartRate(zone = 2, hrMaxBpm = 185))
        assertEquals(StepTarget.HeartRate(130, 147), zoneTarget.heartRate(zone = 3, hrMaxBpm = 185))
    }

    @Test
    fun `power zone matches power zone bounds`() {
        assertEquals(StepTarget.Power(151, 180), zoneTarget.power(zone = 3, ftpW = 200))
        assertEquals(StepTarget.Power(241, 300), zoneTarget.power(zone = 6, ftpW = 200))
    }

    @Test
    fun `built-in templates match the mockup totals`() {
        val expected = mapOf(
            BuiltInWorkout.VO2_4X4 to (55L to 10),
            BuiltInWorkout.SWEET_SPOT_3X10 to (65L to 8),
            BuiltInWorkout.CADENCE_6X1 to (40L to 14),
        )
        expected.forEach { (template, minutesAndSteps) ->
            val workout = BuiltInWorkouts.workout(template, hrMaxBpm = 190, ftpW = 220)
            val totals = workoutTotals(flatten(workout))
            assertEquals(minutesAndSteps.first * Units.SECONDS_PER_MINUTE, totals.durationS, "$template")
            assertEquals(minutesAndSteps.second, totals.stepCount, "$template")
            assertEquals(setOf(WorkoutIssue.BLANK_NAME), validate(workout), "$template")
        }
    }

    @Test
    fun `hr template without hr max has no target instead of a wrong one`() {
        val workout = BuiltInWorkouts.workout(BuiltInWorkout.VO2_4X4, hrMaxBpm = null, ftpW = 220)

        assertTrue(flatten(workout).all { it.step.target == StepTarget.None })
    }
}
