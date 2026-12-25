package com.ridecomp.core.usecase

import com.ridecomp.core.config.HeartRateConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.engine.metrics.Zones
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.model.WorkoutTotals
import kotlin.math.floor

/** Expands repeat blocks into the steps in execution order (T23.1). */
public class FlattenWorkoutUseCase {
    public operator fun invoke(workout: Workout): List<FlatStep> = workout.items.flatMap { item ->
        when (item) {
            is WorkoutItem.Single -> listOf(FlatStep(item.step))
            is WorkoutItem.Repeat -> (1..item.count).flatMap { round ->
                item.steps.map { FlatStep(it, round, item.count) }
            }
        }
    }
}

/** Total time of the time steps, total distance of the distance steps, and the step count. */
public fun workoutTotals(steps: List<FlatStep>): WorkoutTotals = WorkoutTotals(
    durationS = steps.sumOf { (it.step.end as? StepEnd.Time)?.durationS ?: 0L },
    distanceM = steps.sumOf { (it.step.end as? StepEnd.Distance)?.distanceM ?: 0.0 },
    stepCount = steps.size,
)

/** Everything that keeps a workout from being saved; empty = valid (T23.1). */
public class ValidateWorkoutUseCase(private val flatten: FlattenWorkoutUseCase = FlattenWorkoutUseCase()) {
    public operator fun invoke(workout: Workout): Set<WorkoutIssue> = buildSet {
        if (workout.items.isEmpty()) add(WorkoutIssue.EMPTY)
        if (workout.name.isBlank()) add(WorkoutIssue.BLANK_NAME)
        if (workout.name.length > WorkoutConfig.MAX_NAME_LENGTH) add(WorkoutIssue.NAME_TOO_LONG)
        workout.items.forEach { item ->
            if (item is WorkoutItem.Repeat &&
                (item.count !in 1..WorkoutConfig.MAX_REPEAT || item.steps.isEmpty())
            ) {
                add(WorkoutIssue.BAD_REPEAT)
            }
        }
        val steps = workout.items.flatMap { item ->
            when (item) {
                is WorkoutItem.Single -> listOf(item.step)
                is WorkoutItem.Repeat -> item.steps
            }
        }
        if (steps.any { !it.hasValidEnd() }) add(WorkoutIssue.BAD_END)
        if (steps.any { !it.target.isValid() }) add(WorkoutIssue.BAD_TARGET)
        if (WorkoutIssue.BAD_REPEAT !in this && flatten(workout).size > WorkoutConfig.MAX_STEPS) {
            add(WorkoutIssue.TOO_MANY_STEPS)
        }
    }

    private fun WorkoutStep.hasValidEnd(): Boolean = when (val e = end) {
        is StepEnd.Time -> e.durationS > 0
        is StepEnd.Distance -> e.distanceM > 0.0 && e.distanceM.isFinite()
    }

    private fun StepTarget.isValid(): Boolean = when (this) {
        StepTarget.None -> true
        is StepTarget.HeartRate -> minBpm in 0..maxBpm
        is StepTarget.Power -> minW in 0..maxW
        is StepTarget.Cadence -> minRpm in 0..maxRpm
        is StepTarget.Speed -> minMps.isFinite() && maxMps.isFinite() && minMps >= 0.0 && minMps <= maxMps
    }
}

/** A zone chip in the step editor turned into an absolute range (T23.1), using the app's zone bounds. */
public class ResolveZoneTargetUseCase {
    /** HR zone [zone] (1..5) of [hrMaxBpm]; a zone's upper bound starts the next zone, as `Zones.heartRate`. */
    public fun heartRate(zone: Int, hrMaxBpm: Int): StepTarget.HeartRate {
        require(zone in 1..WorkoutConfig.MAX_HEART_RATE_ZONE && hrMaxBpm > 0)
        val bounds = HeartRateConfig.ZONE_UPPER_PERCENT_HR_MAX.map { floor(hrMaxBpm * it / Units.PERCENT).toInt() }
        val low = if (zone == 1) 0 else bounds[zone - 2]
        val high = bounds.getOrNull(zone - 1)?.minus(1) ?: hrMaxBpm
        return StepTarget.HeartRate(low, high)
    }

    /** Power zone [zone] (1..6) of [ftpW], as `PowerZoneBounds`. */
    public fun power(zone: Int, ftpW: Int): StepTarget.Power {
        require(zone in 1..WorkoutConfig.MAX_POWER_TARGET_ZONE && ftpW > 0)
        val slice = PowerZoneBounds.of(ftpW)[zone - 1]
        return StepTarget.Power(slice.low, checkNotNull(slice.high))
    }
}

/** Zone of the middle of an HR or power target, to color the step; null when it has none or can't be told. */
public fun StepTarget.zone(hrMaxBpm: Int?, ftpW: Int?): Int? = when (this) {
    is StepTarget.HeartRate -> Zones.heartRate((minBpm + maxBpm) / 2, hrMaxBpm)
    is StepTarget.Power -> Zones.power((minW + maxW) / 2, ftpW)
    is StepTarget.Speed, is StepTarget.Cadence, StepTarget.None -> null
}
