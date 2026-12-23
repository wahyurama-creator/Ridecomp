package com.ridecomp.core.engine.segments

import com.ridecomp.core.config.GhostConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.RouteTimeline
import com.ridecomp.core.model.RideSample
import kotlin.math.abs
import kotlin.math.min

/**
 * Builds when an effort was where on its segment (T29.3), so a live effort meets the pace really ridden there and
 * not the average. Time is elapsed, stops included, like every segment time (§9.2). The place comes from the ridden
 * distance, stretched to the segment's length, and not from the position: where a loop closes or a leg returns, one
 * position fits two places.
 */
internal class SegmentPaceBuilder(private val lengthM: Double, private val effort: SegmentMatch) {
    private val elapsedMs = (effort.elapsedS * Units.MS_PER_SECOND).toLong()
    private var startM: Double? = null
    private var endM = 0.0

    // From the start of the segment at once, as the live effort is timed.
    private val riddenM = arrayListOf(0.0)
    private val timesMs = arrayListOf(0L)

    /** Next stored second of the ride, in time order; those outside the effort are ignored. */
    fun add(sample: RideSample) {
        if (sample.timeMs !in effort.startMs..effort.endMs) return
        val ridden = sample.distanceM - (startM ?: sample.distanceM.also { startM = it })
        endM = ridden
        if (ridden - riddenM.last() >= GhostConfig.TIMELINE_STEP_M) {
            riddenM += ridden
            timesMs += (sample.timeMs - effort.startMs).coerceAtMost(elapsedMs)
        }
    }

    /** Null after a detour or a gap, or without a distance in between: the average is the better guess then. */
    fun build(): RouteTimeline? {
        // The end itself closes the timeline.
        val inside = riddenM.indices.filter { riddenM[it] < endM }
        val maxErrorM = min(
            lengthM * LiveSegmentConfig.MAX_PACE_LENGTH_ERROR_RATIO,
            LiveSegmentConfig.MAX_PACE_LENGTH_ERROR_M,
        )
        if (inside.size < 2 || abs(endM - lengthM) > maxErrorM) return null
        val scale = lengthM / endM
        return RouteTimeline(
            alongM = DoubleArray(inside.size + 1) { inside.getOrNull(it)?.let { i -> riddenM[i] * scale } ?: lengthM },
            movingMs = LongArray(inside.size + 1) { inside.getOrNull(it)?.let(timesMs::get) ?: elapsedMs },
        )
    }
}
