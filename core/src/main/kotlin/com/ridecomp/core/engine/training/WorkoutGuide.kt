package com.ridecomp.core.engine.training

import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.engine.recording.LapStatus
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.RideProgress
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.LapTrigger
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.usecase.FlattenWorkoutUseCase

/** What just happened in the workout, for the beep, the vibration and the voice (T23.3a). */
public enum class WorkoutCue {
    /** The running step ends in about [WorkoutConfig.STEP_WARNING_MS]. */
    STEP_SOON,

    /** A new step begins, by itself or because the rider skipped the one before. */
    STEP_STARTED,

    /** The last step is done; the ride goes on as a normal recording. */
    FINISHED,
}

/** The workout of the ride at this second (T23.3a), for the ride screen. */
public data class WorkoutStatus(
    val name: String,
    /** 0-based index of the running step; [stepCount] once every step is done. */
    val stepIndex: Int,
    val stepCount: Int,
    /** The running step; null when the workout is finished. */
    val step: FlatStep? = null,
    /** The step after it; null on the last one. */
    val next: FlatStep? = null,
    /** Left of a time step; null for a distance step. */
    val remainingMs: Long? = null,
    /** Left of a distance step; null for a time step. */
    val remainingM: Double? = null,
    /** The transition warning was given ("10 detik lagi"). */
    val isEndingSoon: Boolean = false,
    /** The warning before this step already named it; false after a start, a skip or a very short step. */
    val isStepAnnounced: Boolean = false,
    /** Left of every time step, the running one included. */
    val totalRemainingMs: Long = 0,
    /** Left of every distance step, the running one included. */
    val totalRemainingM: Double = 0.0,
    /** The rider's value in the target's own SI unit; null without a target or without its sensor. */
    val targetValue: Double? = null,
    val targetState: ZoneState = ZoneState.UNKNOWN,
) {
    val isFinished: Boolean get() = stepIndex >= stepCount
}

/** Where the lap of a finished step ends, and why. */
public data class StepCut(val end: RideProgress, val trigger: LapTrigger)

/**
 * Leads a ride through a workout, one step per lap (T23.3a, D-207): the laps already stored tell which step
 * runs, so a ride recovered after a crash continues where it was. Steps run on moving time and distance, so
 * pauses do not shorten them. Not thread-safe: owned by the recording pipeline.
 */
public class WorkoutGuide(private val workout: Workout, flatten: FlattenWorkoutUseCase = FlattenWorkoutUseCase()) {
    private val steps: List<FlatStep> = flatten(workout)
    private var index = 0
    private var isWarned = false
    private var isStepNew = true
    private var isNextAnnounced = false
    private var isStepAnnounced = false
    private var cue: WorkoutCue? = null

    /** False once every step is done. */
    public val isActive: Boolean get() = index < steps.size

    /** The ride starts: the first step begins. */
    public fun start() {
        begin(0)
        cue = WorkoutCue.STEP_STARTED
    }

    /** Continues a recovered ride of which [lapsDone] laps were stored; nothing is announced again. */
    public fun restore(lapsDone: Int) {
        begin(lapsDone.coerceAtMost(steps.size))
    }

    /** One riding second of the running step ([lap]); returns where to cut the lap when the step is done. */
    public fun onSecond(now: RideProgress, lap: LapStatus?, speedMps: Double?): StepCut? {
        if (!isActive || lap == null) return null
        val cut = cutOf(steps[index].step.end, now, lap)
        if (cut != null) advance() else warnIfDue(lap, speedMps)
        return cut
    }

    /** The rider closed the lap by hand: the step is skipped. */
    public fun onManualLap() {
        if (isActive) advance()
    }

    /** The cue since the last call, once. */
    public fun takeCue(): WorkoutCue? = cue.also { cue = null }

    public fun status(live: LiveRide): WorkoutStatus {
        val flat = steps.getOrNull(index)
        val remainingMs = (flat?.step?.end as? StepEnd.Time)?.let { remainingMs(it, live.lap) }
        val remainingM = (flat?.step?.end as? StepEnd.Distance)?.let { remainingM(it, live.lap) }
        val later = steps.drop(index + 1).map { it.step.end }
        val value = flat?.step?.target?.valueIn(live)
        return WorkoutStatus(
            name = workout.name,
            stepIndex = index,
            stepCount = steps.size,
            step = flat,
            next = steps.getOrNull(index + 1),
            remainingMs = remainingMs,
            remainingM = remainingM,
            isEndingSoon = isActive && isWarned,
            isStepAnnounced = isStepAnnounced,
            totalRemainingMs = (remainingMs ?: 0L) + later.sumOf { (it as? StepEnd.Time)?.durationMs ?: 0L },
            totalRemainingM = (remainingM ?: 0.0) + later.sumOf { (it as? StepEnd.Distance)?.distanceM ?: 0.0 },
            targetValue = value,
            // Standing still is not "below target".
            targetState = value?.takeIf { live.status == RideStatus.RECORDING }
                ?.let { flat.step.target.stateOf(it) } ?: ZoneState.UNKNOWN,
        )
    }

    private fun begin(stepIndex: Int) {
        index = stepIndex
        isWarned = false
        isStepNew = true
        isStepAnnounced = isNextAnnounced
        isNextAnnounced = false
    }

    private fun advance() {
        begin(index + 1)
        cue = if (isActive) WorkoutCue.STEP_STARTED else WorkoutCue.FINISHED
    }

    /** Cut exactly at the planned end; the part of the second after it belongs to the next step. */
    private fun cutOf(end: StepEnd, now: RideProgress, lap: LapStatus): StepCut? = when (end) {
        is StepEnd.Time -> (lap.movingMs - end.durationMs).takeIf { it >= 0 }?.let { overMs ->
            StepCut(now.copy(timeMs = now.timeMs - overMs, movingMs = now.movingMs - overMs), LapTrigger.TIME)
        }
        is StepEnd.Distance -> (lap.distanceM - end.distanceM).takeIf { it >= 0.0 }?.let { overM ->
            StepCut(now.copy(distanceM = now.distanceM - overM), LapTrigger.DISTANCE)
        }
    }

    /** Once per step; a step that is this short from the start gets no warning of its own. */
    private fun warnIfDue(lap: LapStatus, speedMps: Double?) {
        val remainingMs = when (val end = steps[index].step.end) {
            is StepEnd.Time -> remainingMs(end, lap)
            is StepEnd.Distance -> speedMps?.takeIf { it > 0.0 }
                ?.let { (remainingM(end, lap) / it * Units.MS_PER_SECOND).toLong() }
        }
        if (!isWarned && remainingMs != null && remainingMs <= WorkoutConfig.STEP_WARNING_MS) {
            isWarned = true
            if (!isStepNew) {
                isNextAnnounced = true
                cue = WorkoutCue.STEP_SOON
            }
        }
        isStepNew = false
    }

    // Moving time can step back a few seconds when auto-pause starts, hence the upper bound.
    private fun remainingMs(end: StepEnd.Time, lap: LapStatus?): Long =
        (end.durationMs - (lap?.movingMs ?: 0L)).coerceIn(0L, end.durationMs)

    private fun remainingM(end: StepEnd.Distance, lap: LapStatus?): Double =
        (end.distanceM - (lap?.distanceM ?: 0.0)).coerceIn(0.0, end.distanceM)
}

private val StepEnd.Time.durationMs: Long get() = durationS * Units.MS_PER_SECOND

/** Power only from a power meter that sends now, never the estimate (D-191). */
private fun StepTarget.valueIn(live: LiveRide): Double? = when (this) {
    StepTarget.None -> null
    is StepTarget.HeartRate -> live.sensors.heartRateBpm?.toDouble()
    is StepTarget.Power -> live.sensors.power3sW?.takeIf { live.sensors.powerW != null }?.toDouble()
    is StepTarget.Speed -> live.speedMps
    is StepTarget.Cadence -> live.sensors.cadenceRpm?.toDouble()
}

private fun StepTarget.stateOf(value: Double): ZoneState = when (this) {
    StepTarget.None -> ZoneState.UNKNOWN
    is StepTarget.HeartRate -> stateOf(value, minBpm.toDouble(), maxBpm.toDouble())
    is StepTarget.Power -> stateOf(value, minW.toDouble(), maxW.toDouble())
    is StepTarget.Speed -> stateOf(value, minMps, maxMps)
    is StepTarget.Cadence -> stateOf(value, minRpm.toDouble(), maxRpm.toDouble())
}

private fun stateOf(value: Double, low: Double, high: Double): ZoneState = when {
    value < low -> ZoneState.BELOW
    value > high -> ZoneState.ABOVE
    else -> ZoneState.IN
}
