package com.ridecomp.core.usecase

import com.ridecomp.core.config.BuiltInWorkoutConfig as C
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import kotlin.math.roundToInt

/**
 * The ready-made templates (D-193), built for the rider's HR max and FTP. A target that needs a missing
 * value becomes [StepTarget.None] rather than a guess. Names are localized in the UI ([Workout.name] empty).
 */
public object BuiltInWorkouts {
    private val zones = ResolveZoneTargetUseCase()
    private val FAST_CADENCE = StepTarget.Cadence(C.CADENCE_FAST_MIN_RPM, C.CADENCE_FAST_MAX_RPM)
    private val EASY_CADENCE = StepTarget.Cadence(C.CADENCE_EASY_MIN_RPM, C.CADENCE_EASY_MAX_RPM)

    public fun workout(template: BuiltInWorkout, hrMaxBpm: Int?, ftpW: Int?): Workout {
        val items = when (template) {
            BuiltInWorkout.VO2_4X4 -> vo2(hrMaxBpm)
            BuiltInWorkout.SWEET_SPOT_3X10 -> sweetSpot(hrMaxBpm, ftpW)
            BuiltInWorkout.CADENCE_6X1 -> cadence(hrMaxBpm)
        }
        return Workout(name = "", items = items)
    }

    private fun vo2(hrMax: Int?): List<WorkoutItem> = listOf(
        single(StepKind.WARMUP, C.WARMUP_MIN, easy(hrMax)),
        WorkoutItem.Repeat(
            C.VO2_REPEATS,
            listOf(
                step(StepKind.WORK, C.VO2_WORK_MIN, hrMax?.let { zones.heartRate(C.VO2_HR_ZONE, it) }),
                step(StepKind.RECOVERY, C.VO2_RECOVERY_MIN, easy(hrMax)),
            ),
        ),
        single(StepKind.COOLDOWN, C.VO2_COOLDOWN_MIN, easy(hrMax)),
    )

    private fun sweetSpot(hrMax: Int?, ftp: Int?): List<WorkoutItem> = listOf(
        single(StepKind.WARMUP, C.WARMUP_MIN, easy(hrMax)),
        WorkoutItem.Repeat(
            C.SWEET_SPOT_REPEATS,
            listOf(
                step(StepKind.WORK, C.SWEET_SPOT_WORK_MIN, ftp?.let(::sweetSpotPower)),
                step(StepKind.RECOVERY, C.SWEET_SPOT_RECOVERY_MIN, easy(hrMax)),
            ),
        ),
        single(StepKind.COOLDOWN, C.SWEET_SPOT_COOLDOWN_MIN, easy(hrMax)),
    )

    private fun cadence(hrMax: Int?): List<WorkoutItem> = listOf(
        single(StepKind.WARMUP, C.CADENCE_WARMUP_MIN, easy(hrMax)),
        WorkoutItem.Repeat(
            C.CADENCE_REPEATS,
            listOf(
                step(StepKind.WORK, C.CADENCE_WORK_MIN, FAST_CADENCE),
                step(StepKind.RECOVERY, C.CADENCE_RECOVERY_MIN, EASY_CADENCE),
            ),
        ),
        single(StepKind.COOLDOWN, C.CADENCE_COOLDOWN_MIN, easy(hrMax)),
    )

    private fun easy(hrMax: Int?): StepTarget? = hrMax?.let { zones.heartRate(C.EASY_HR_ZONE, it) }

    private fun sweetSpotPower(ftpW: Int) = StepTarget.Power(
        (ftpW * C.SWEET_SPOT_LOW_PERCENT_FTP / Units.PERCENT).roundToInt(),
        (ftpW * C.SWEET_SPOT_HIGH_PERCENT_FTP / Units.PERCENT).roundToInt(),
    )

    private fun step(kind: StepKind, minutes: Int, target: StepTarget?) =
        WorkoutStep(kind, StepEnd.Time(minutes * Units.SECONDS_PER_MINUTE), target ?: StepTarget.None)

    private fun single(kind: StepKind, minutes: Int, target: StepTarget?) =
        WorkoutItem.Single(step(kind, minutes, target))
}
