package com.ridecomp.feature.ride.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.training.WorkoutStatus
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.model.WorkoutTotals
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import kotlin.math.roundToInt

private const val SEPARATOR = " · "

/** Share of the target scale taken by the target range, in its middle (mockup 8.4). */
const val TARGET_RANGE_FRACTION = 0.2f
private const val TARGET_RANGE_START = (1f - TARGET_RANGE_FRACTION) / 2f
private const val TARGET_MIDDLE = 0.5f

@StringRes
private fun StepKind.labelRes(): Int = when (this) {
    StepKind.WARMUP -> R.string.ride_workout_kind_warmup
    StepKind.WORK -> R.string.ride_workout_kind_work
    StepKind.RECOVERY -> R.string.ride_workout_kind_recovery
    StepKind.COOLDOWN -> R.string.ride_workout_kind_cooldown
}

/** "Step 3/6 · Work (round 1/2)"; the finished workout has its own text. */
@Composable
fun WorkoutStatus.stepTitle(): String {
    val flat = step ?: return stringResource(R.string.ride_workout_done)
    val kind = stringResource(flat.step.kind.labelRes())
    val round = flat.round
    val rounds = flat.rounds
    return if (round != null && rounds != null) {
        stringResource(R.string.ride_workout_step_round, stepIndex + 1, stepCount, kind, round, rounds)
    } else {
        stringResource(R.string.ride_workout_step, stepIndex + 1, stepCount, kind)
    }
}

/** "Recovery · 1 km · 85–95 rpm"; the target only when the ride can measure it ([hasTarget]). */
@Composable
fun WorkoutStep.summary(formatter: UnitFormatter, labels: MetricUnitLabels, hasTarget: Boolean): String = listOfNotNull(
    stringResource(kind.labelRes()),
    when (val stepEnd = end) {
        is StepEnd.Time -> formatter.duration(stepEnd.durationS * Units.MS_PER_SECOND)
        is StepEnd.Distance -> formatter.planned(stepEnd.distanceM)
    },
    if (hasTarget) target.range(formatter, labels) else null,
).joinToString(SEPARATOR)

/** "55:00 · 10 steps", with the distance of distance steps when there are any. */
@Composable
fun WorkoutTotals.summary(formatter: UnitFormatter): String = listOfNotNull(
    formatter.duration(durationS * Units.MS_PER_SECOND).takeIf { durationS > 0 },
    formatter.planned(distanceM).takeIf { distanceM > 0.0 },
    pluralStringResource(R.plurals.ride_workout_steps, stepCount, stepCount),
).joinToString(SEPARATOR)

private fun UnitFormatter.planned(distanceM: Double): String = "${plannedDistance(distanceM)} $distanceUnit"

/** "230–250 W", or null without a target. */
@Composable
fun StepTarget.range(formatter: UnitFormatter, labels: MetricUnitLabels): String? {
    val (low, high) = bounds() ?: return null
    return stringResource(
        R.string.ride_workout_range,
        format(low, formatter),
        format(high, formatter),
        metric()?.unit(formatter, labels).orEmpty(),
    )
}

/** A value of this target's kind as shown to the rider. */
fun StepTarget.format(value: Double?, formatter: UnitFormatter): String =
    if (this is StepTarget.Speed) formatter.speed(value) else formatter.integer(value?.roundToInt())

/** The live metric this target steers. */
fun StepTarget.metric(): RideMetric? = when (this) {
    StepTarget.None -> null
    is StepTarget.HeartRate -> RideMetric.HEART_RATE
    is StepTarget.Power -> RideMetric.POWER_3S
    is StepTarget.Speed -> RideMetric.SPEED
    is StepTarget.Cadence -> RideMetric.CADENCE
}

/** Lowest and highest value in SI units; null without a target. */
fun StepTarget.bounds(): Pair<Double, Double>? = when (this) {
    StepTarget.None -> null
    is StepTarget.HeartRate -> minBpm.toDouble() to maxBpm.toDouble()
    is StepTarget.Power -> minW.toDouble() to maxW.toDouble()
    is StepTarget.Speed -> minMps to maxMps
    is StepTarget.Cadence -> minRpm.toDouble() to maxRpm.toDouble()
}

/**
 * The running step's target when this ride can measure it (D-191). A sensor that lost its signal keeps the
 * target in place with "--", so the page does not jump; one that was never there hides it.
 */
fun LiveRide.shownTarget(): StepTarget? {
    val status = workout ?: return null
    return status.step?.step?.target?.takeIf { target ->
        target != StepTarget.None && (status.targetValue != null || canMeasure(target))
    }
}

/** This ride has a source for [target]'s value: its sensor, or for speed the GPS or a speed sensor. */
fun LiveRide.canMeasure(target: StepTarget): Boolean {
    val sensorsInUse = sensors.snapshot.states.keys
    return when (target) {
        StepTarget.None -> false
        is StepTarget.Speed -> isGpsEnabled || SensorKind.SPEED_CADENCE in sensorsInUse
        is StepTarget.HeartRate, is StepTarget.Power, is StepTarget.Cadence ->
            target.metric()?.isAvailable(sensorsInUse) == true
    }
}

/** Where [value] sits on the target scale, 0..1; the range [low]..[high] is its middle part. */
fun targetPosition(value: Double, low: Double, high: Double): Float = when {
    high > low -> (TARGET_RANGE_START + TARGET_RANGE_FRACTION * ((value - low) / (high - low)).toFloat()).coerceIn(
        0f,
        1f,
    )
    value < low -> 0f
    value > high -> 1f
    else -> TARGET_MIDDLE
}

/** How much of the running step is done, 0..1. */
fun WorkoutStatus.stepFraction(): Float {
    val left = when (val end = step?.step?.end) {
        is StepEnd.Time -> (remainingMs ?: 0L).toDouble() / (end.durationS * Units.MS_PER_SECOND)
        is StepEnd.Distance -> (remainingM ?: 0.0) / end.distanceM
        null -> 0.0
    }
    return (1.0 - left).toFloat().coerceIn(0f, 1f)
}

/** Lap [number] is a step of the workout. */
fun LiveRide.isLapOfWorkout(number: Int): Boolean = workout?.let { number <= it.stepCount } == true
