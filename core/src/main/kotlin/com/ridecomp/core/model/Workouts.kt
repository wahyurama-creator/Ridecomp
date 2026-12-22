package com.ridecomp.core.model

/** What a step is for; the label shown in the editor and on the ride screen (T23.1). */
public enum class StepKind { WARMUP, WORK, RECOVERY, COOLDOWN }

/** When a step ends: after a time or a distance (D-192). */
public sealed interface StepEnd {
    public data class Time(val durationS: Long) : StepEnd

    public data class Distance(val distanceM: Double) : StepEnd
}

/** The range a step aims for (D-191); power only from a power meter, never the estimate. */
public sealed interface StepTarget {
    public data object None : StepTarget

    public data class HeartRate(val minBpm: Int, val maxBpm: Int) : StepTarget

    public data class Power(val minW: Int, val maxW: Int) : StepTarget

    public data class Speed(val minMps: Double, val maxMps: Double) : StepTarget

    public data class Cadence(val minRpm: Int, val maxRpm: Int) : StepTarget
}

public data class WorkoutStep(val kind: StepKind, val end: StepEnd, val target: StepTarget)

/** One entry of a workout: a step, or a block of steps repeated [count] times (one level, no nesting). */
public sealed interface WorkoutItem {
    public data class Single(val step: WorkoutStep) : WorkoutItem

    public data class Repeat(val count: Int, val steps: List<WorkoutStep>) : WorkoutItem
}

public data class Workout(val id: Long = 0, val name: String, val items: List<WorkoutItem>)

/** A step in execution order; [round]/[rounds] are set inside a repeat block ("Tempo 1/2"). */
public data class FlatStep(val step: WorkoutStep, val round: Int? = null, val rounds: Int? = null)

public data class WorkoutTotals(val durationS: Long, val distanceM: Double, val stepCount: Int)

/** Why a workout can't be saved. */
public enum class WorkoutIssue { EMPTY, BLANK_NAME, NAME_TOO_LONG, BAD_END, BAD_TARGET, BAD_REPEAT, TOO_MANY_STEPS }

/** The ready-made templates (D-193); names are localized in the UI. */
public enum class BuiltInWorkout { VO2_4X4, SWEET_SPOT_3X10, CADENCE_6X1 }
