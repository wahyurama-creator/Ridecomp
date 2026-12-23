package com.ridecomp.core.engine.segments

import com.ridecomp.core.config.GhostConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.RouteTimeline
import com.ridecomp.core.engine.ghost.isNearRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteTracker
import com.ridecomp.core.model.RideSample

/** The line of a segment as a route, to follow the progress along it. */
internal fun Segment.tracker() = RouteTracker(points.map { RoutePoint(it.latDeg, it.lonDeg, null, it.cumDistanceM) })

/**
 * Builds when an effort was where on its segment (T29.3), so a live effort meets the pace really ridden there and
 * not the average. Time is elapsed, stops included, like every segment time (§9.2).
 */
internal class SegmentPaceBuilder(private val segment: Segment, private val effort: SegmentMatch) {
    private val tracker = segment.tracker()
    private val elapsedMs = (effort.elapsedS * Units.MS_PER_SECOND).toLong()

    // From the start of the segment at once, as the live effort is timed.
    private val alongM = arrayListOf(0.0)
    private val timesMs = arrayListOf(0L)

    /** Next stored second of the ride, in time order; those outside the effort are ignored. */
    fun add(sample: RideSample) {
        val lat = sample.latDeg
        val lon = sample.lonDeg
        if (sample.timeMs !in effort.startMs..effort.endMs || lat == null || lon == null) return
        val progress = tracker.update(lat, lon, sample.gpsAccuracyM, sample.timeMs, avgSpeedMps = 0.0)
        val isFurther = progress.distanceAlongM - alongM.last() >= GhostConfig.TIMELINE_STEP_M
        val isBeforeEnd = progress.distanceAlongM < segment.lengthM
        if (progress.isNearRoute && isFurther && isBeforeEnd) {
            alongM += progress.distanceAlongM
            timesMs += (sample.timeMs - effort.startMs).coerceAtMost(elapsedMs)
        }
    }

    /** Null without positions in between: there is nothing better than the average then. */
    fun build(): RouteTimeline? = if (alongM.size < 2) {
        null
    } else {
        RouteTimeline((alongM + segment.lengthM).toDoubleArray(), (timesMs + elapsedMs).toLongArray())
    }
}
