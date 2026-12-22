package com.ridecomp.feature.training.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.model.WorkoutTotals
import com.ridecomp.core.usecase.zone
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.ZoneReference
import com.ridecomp.ui.theme.RideCompColors

@StringRes
fun BuiltInWorkout.titleRes(): Int = when (this) {
    BuiltInWorkout.VO2_4X4 -> R.string.workout_template_vo2
    BuiltInWorkout.SWEET_SPOT_3X10 -> R.string.workout_template_sweet_spot
    BuiltInWorkout.CADENCE_6X1 -> R.string.workout_template_cadence
}

@StringRes
fun StepKind.titleRes(): Int = when (this) {
    StepKind.WARMUP -> R.string.workout_kind_warmup
    StepKind.WORK -> R.string.workout_kind_work
    StepKind.RECOVERY -> R.string.workout_kind_recovery
    StepKind.COOLDOWN -> R.string.workout_kind_cooldown
}

@StringRes
fun TargetType.titleRes(): Int = when (this) {
    TargetType.NONE -> R.string.workout_target_none_chip
    TargetType.HEART_RATE -> R.string.workout_target_hr
    TargetType.POWER -> R.string.workout_target_power
    TargetType.SPEED -> R.string.workout_target_speed
    TargetType.CADENCE -> R.string.workout_target_cadence
}

/** Message for an issue of the whole workout, its name included; all show under the top bar. */
@StringRes
fun WorkoutIssue.messageRes(): Int = when (this) {
    WorkoutIssue.EMPTY -> R.string.workout_issue_empty
    WorkoutIssue.BLANK_NAME -> R.string.workout_issue_name
    WorkoutIssue.NAME_TOO_LONG -> R.string.workout_issue_name_long
    WorkoutIssue.TOO_MANY_STEPS -> R.string.workout_issue_too_many
    WorkoutIssue.BAD_END, WorkoutIssue.BAD_TARGET, WorkoutIssue.BAD_REPEAT -> R.string.workout_issue_step
}

/** "15:00 · HR 120–139 bpm". */
@Composable
fun WorkoutStep.summary(formatter: UnitFormatter): String = stringResource(
    R.string.workout_step_summary,
    when (val stepEnd = end) {
        is StepEnd.Time -> formatter.duration(stepEnd.durationS * Units.MS_PER_SECOND)
        is StepEnd.Distance -> formatter.distanceWithUnit(stepEnd.distanceM)
    },
    target.summary(formatter),
)

@Composable
private fun StepTarget.summary(formatter: UnitFormatter): String = when (this) {
    StepTarget.None -> stringResource(R.string.workout_target_none)
    is StepTarget.HeartRate -> range(TargetType.HEART_RATE, minBpm, maxBpm, stringResource(R.string.workout_unit_bpm))
    is StepTarget.Power -> range(TargetType.POWER, minW, maxW, stringResource(R.string.workout_unit_watt))
    is StepTarget.Cadence -> range(TargetType.CADENCE, minRpm, maxRpm, stringResource(R.string.workout_unit_rpm))
    is StepTarget.Speed ->
        range(TargetType.SPEED, formatter.speed(minMps), formatter.speed(maxMps), formatter.speedUnit)
}

@Composable
private fun range(type: TargetType, min: Any, max: Any, unit: String): String =
    stringResource(R.string.workout_target_range, stringResource(type.titleRes()), min.toString(), max.toString(), unit)

fun UnitFormatter.distanceWithUnit(distanceM: Double): String = "${plannedDistance(distanceM)} $distanceUnit"

/** "55:00 · 10 step", with the distance of distance steps when there are any. */
@Composable
fun WorkoutTotals.summary(formatter: UnitFormatter): String = listOfNotNull(
    formatter.duration(durationS * Units.MS_PER_SECOND).takeIf { durationS > 0 },
    formatter.distanceWithUnit(distanceM).takeIf { distanceM > 0.0 },
    pluralStringResource(R.plurals.workout_steps, stepCount, stepCount),
).joinToString(TOTALS_SEPARATOR)

private const val TOTALS_SEPARATOR = " · "

/** Work steps carry the app's zone color of their target; everything else stays grey (mockup 8.1). */
fun WorkoutStep.color(colors: RideCompColors, zones: ZoneReference): Color = if (kind == StepKind.WORK) {
    target.zone(zones.hrMaxBpm, zones.ftpW)?.let { colors.zones.getOrNull(it - 1) }
        ?: if (target is StepTarget.Cadence) colors.ok else colors.accent
} else {
    colors.indicatorInactive
}
