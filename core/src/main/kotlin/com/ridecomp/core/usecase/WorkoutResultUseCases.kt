package com.ridecomp.core.usecase

import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.config.PowerConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.engine.training.ZoneState
import com.ridecomp.core.engine.training.stateOf
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.LapTrigger
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.util.RollingAverage
import kotlin.math.roundToInt

/** How a planned step went (T23.4). */
public enum class WorkoutStepOutcome {
    /** Ridden to its planned end. */
    DONE,

    /** The rider went on to the next step before its end. */
    SKIPPED,

    /** The ride ended during the step. */
    ENDED_EARLY,

    /** The ride ended before the step began. */
    NOT_RIDDEN,
}

/** Seconds of riding below, in and above a target; seconds without a value are in none of them. */
public data class TargetSeconds(val below: Int = 0, val inTarget: Int = 0, val above: Int = 0) {
    public val measured: Int get() = below + inTarget + above

    /** Share of the measured time in the target; null when nothing was measured. */
    public val percent: Int?
        get() = if (measured > 0) (inTarget * Units.PERCENT / measured).roundToInt() else null

    /** In the target from [WorkoutConfig.ON_TARGET_PERCENT]; else the side where most of the rest was. */
    public val state: ZoneState
        get() {
            val share = percent ?: return ZoneState.UNKNOWN
            return when {
                share >= WorkoutConfig.ON_TARGET_PERCENT -> ZoneState.IN
                above > below -> ZoneState.ABOVE
                else -> ZoneState.BELOW
            }
        }

    public operator fun plus(other: TargetSeconds): TargetSeconds =
        TargetSeconds(below + other.below, inTarget + other.inTarget, above + other.above)
}

/** One planned step against what was ridden. */
public data class WorkoutStepResult(
    val flat: FlatStep,
    val outcome: WorkoutStepOutcome,
    /**
     * Average of the target's metric over the measured seconds, in its own SI unit (cadence only while
     * pedaling, as the ride totals); null without a target or a measured value.
     */
    val actual: Double? = null,
    val seconds: TargetSeconds = TargetSeconds(),
)

/** The workout of a ride, plan against actual (T23.4, mockup 8.5). */
public data class WorkoutResult(val name: String, val steps: List<WorkoutStepResult>) {
    /** Every measured second of every step with a target. */
    val seconds: TargetSeconds get() = steps.fold(TargetSeconds()) { sum, step -> sum + step.seconds }

    /** Steps ridden to their end; the share above says nothing about the others. */
    val doneCount: Int get() = steps.count { it.outcome == WorkoutStepOutcome.DONE }
}

/**
 * Compares the workout stored with a ride to its laps (step i = lap i, D-207) and its per-second samples.
 * Standing still is left out, like in the step clock. Null for a ride without a workout. CPU work: the
 * caller runs it on the default dispatcher.
 */
public class LoadWorkoutResultUseCase(
    private val activities: ActivityRepository,
    private val flatten: FlattenWorkoutUseCase = FlattenWorkoutUseCase(),
) {
    public suspend operator fun invoke(activityId: Long): WorkoutResult? {
        val workout = activities.get(activityId)?.workout ?: return null
        val steps = flatten(workout)
        val laps = activities.getLaps(activityId).filter { it.index in steps.indices }.sortedBy { it.index }
        val events = activities.getEvents(activityId).sortedBy { it.timeMs }
        val counter = StepCounter(steps, laps, standingSeconds(events))
        var after = Long.MIN_VALUE
        while (true) {
            val chunk = activities.getSamples(activityId, after, ActivityConfig.TRACK_CHUNK_SIZE)
            if (chunk.isEmpty()) break
            chunk.forEach(counter::add)
            after = chunk.last().timeMs
        }
        val stoppedAtMs = events.lastOrNull { it.type == RideEventType.STOP }?.timeMs
        val lapOfStep = laps.associateBy { it.index }
        val results = steps.mapIndexed { index, flat ->
            WorkoutStepResult(
                flat = flat,
                outcome = lapOfStep[index].outcome(stoppedAtMs),
                actual = counter.averages[index].value,
                seconds = counter.seconds[index],
            )
        }
        return WorkoutResult(workout.name, results)
    }
}

private class MeanValue {
    private var sum = 0.0
    private var count = 0
    val value: Double? get() = if (count > 0) sum / count else null

    fun add(value: Double) {
        sum += value
        count++
    }
}

/** Counts every sample in the step whose lap it belongs to; the samples come in time order. */
private class StepCounter(
    private val steps: List<FlatStep>,
    private val laps: List<Lap>,
    private val standing: List<LongRange>,
) {
    val seconds = MutableList(steps.size) { TargetSeconds() }

    // Not the lap's averages: its speed also has the distance of GPS jumps and of standing still, and would
    // contradict the share in the target.
    val averages = List(steps.size) { MeanValue() }
    private val power = RollingAverage(PowerConfig.SHORT_WINDOW_S)
    private var lapPosition = 0

    fun add(sample: RideSample) {
        // The 3 s power the ride screen steered by; a missing value counts as 0 there too.
        if (sample.powerW != null || power.count > 0) power.add((sample.powerW ?: 0).toDouble())
        val second = sample.timeMs / Units.MS_PER_SECOND
        // The second a lap ends in still belongs to it: the lap is closed after that second is counted.
        while (lapPosition < laps.size && laps[lapPosition].endTimeMs / Units.MS_PER_SECOND < second) lapPosition++
        val step = laps.getOrNull(lapPosition)?.takeIf { it.hasBegunBy(second) }?.index
        if (step != null && standing.none { second in it }) count(step, sample)
    }

    /** False in the hole left by a lap that could not be stored: its seconds are not the next step's. */
    private fun Lap.hasBegunBy(second: Long): Boolean {
        val startSecond = startTimeMs / Units.MS_PER_SECOND
        return second > startSecond || (index == 0 && second == startSecond)
    }

    private fun count(step: Int, sample: RideSample) {
        val target = steps[step].step.target
        val value = target.valueIn(sample) ?: return
        if (target !is StepTarget.Cadence || value > 0.0) averages[step].add(value)
        val counted = seconds[step]
        seconds[step] = when (target.stateOf(value)) {
            ZoneState.BELOW -> counted.copy(below = counted.below + 1)
            ZoneState.IN -> counted.copy(inTarget = counted.inTarget + 1)
            ZoneState.ABOVE -> counted.copy(above = counted.above + 1)
            ZoneState.UNKNOWN -> counted
        }
    }

    private fun StepTarget.valueIn(sample: RideSample): Double? = when (this) {
        StepTarget.None -> null
        is StepTarget.HeartRate -> sample.heartRateBpm?.toDouble()
        is StepTarget.Power -> sample.powerW?.let { power.averageOrNull()?.roundToInt()?.toDouble() }
        is StepTarget.Speed -> sample.speedMps
        is StepTarget.Cadence -> sample.cadenceRpm?.toDouble()
    }
}

/**
 * Seconds recorded before the auto-pause found out that the rider stood still: its event carries the moment
 * they stopped, and the ride clock takes these seconds back.
 */
private fun standingSeconds(events: List<RideEvent>): List<LongRange> = events.mapIndexedNotNull { index, event ->
    if (event.type != RideEventType.AUTO_PAUSE) return@mapIndexedNotNull null
    // Only a riding ride can be paused (again): what comes after belongs to a later stop.
    val later = events.drop(index + 1).takeWhile { it.type !in PAUSED }
    // A ride recovered after a crash goes on without a resume, only with a gap. The gap of a stall within the
    // auto-pause delay is not one: a resume follows it.
    val resumed = later.firstOrNull { it.type in RESUMED } ?: later.firstOrNull { it.type == RideEventType.GAP }
    val first = event.timeMs / Units.MS_PER_SECOND + 1
    first..<(resumed?.timeMs?.div(Units.MS_PER_SECOND) ?: Long.MAX_VALUE)
}

private val PAUSED = setOf(RideEventType.AUTO_PAUSE, RideEventType.PAUSE)
private val RESUMED = setOf(RideEventType.AUTO_RESUME, RideEventType.RESUME)

private fun Lap?.outcome(stoppedAtMs: Long?): WorkoutStepOutcome = when {
    this == null -> WorkoutStepOutcome.NOT_RIDDEN
    trigger != LapTrigger.MANUAL -> WorkoutStepOutcome.DONE
    endTimeMs == stoppedAtMs -> WorkoutStepOutcome.ENDED_EARLY
    else -> WorkoutStepOutcome.SKIPPED
}
