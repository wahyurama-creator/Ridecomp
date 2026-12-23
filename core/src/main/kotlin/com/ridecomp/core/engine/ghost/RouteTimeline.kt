package com.ridecomp.core.engine.ghost

import com.ridecomp.core.config.GhostConfig
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.recording.standingSeconds
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.engine.route.RouteTracker
import com.ridecomp.core.engine.route.RouteTrackerConfig
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideSample
import kotlin.math.roundToInt

/**
 * When a ride was where on a route: moving time (stops left out, D-221) at each distance along it. Distances
 * strictly increase; between two entries both are linear. For the record of a personal segment the time is elapsed
 * (T29.3).
 */
public class RouteTimeline internal constructor(
    private val alongM: DoubleArray,
    private val movingMs: LongArray,
    private val heart: Array<HeartSum> = Array(alongM.size) { HeartSum(beats = 0, seconds = 0) },
) {
    /** Heart rate added up since the ride began, over the [seconds] that had one. */
    internal class HeartSum(val beats: Long, val seconds: Int)

    init {
        require(alongM.size >= 2 && alongM.size == movingMs.size && alongM.size == heart.size)
    }

    public val startM: Double get() = alongM.first()
    public val endM: Double get() = alongM.last()
    public val lengthM: Double get() = endM - startM

    /** Moving time from [startM] to [endM]. */
    public val durationMs: Long get() = movingMs.last() - movingMs.first()

    /** Moving time at [distanceM] along the route, held at the ends. */
    public fun movingMsAt(distanceM: Double): Long {
        val heldM = distanceM.coerceIn(startM, endM)
        // The last index at the end itself; the entry before it is then the start of the segment.
        val next = firstIndex { alongM[it] > heldM }.coerceAtLeast(1)
        val fraction = (heldM - alongM[next - 1]) / (alongM[next] - alongM[next - 1])
        return movingMs[next - 1] + (fraction * (movingMs[next] - movingMs[next - 1])).toLong()
    }

    /** Distance along the route at [timeMs] of moving time, held at the ends. */
    public fun alongMAt(timeMs: Long): Double {
        if (timeMs >= movingMs.last()) return endM
        val heldMs = timeMs.coerceAtLeast(movingMs.first())
        // The entry before is at or before heldMs, so the two times differ.
        val next = firstIndex { movingMs[it] > heldMs }
        val fraction = (heldMs - movingMs[next - 1]).toDouble() / (movingMs[next] - movingMs[next - 1])
        return alongM[next - 1] + fraction * (alongM[next] - alongM[next - 1])
    }

    /** Average heart rate while riding from [fromM] to [toM], to the nearest stored points; null without a sensor. */
    public fun heartRateBpm(fromM: Double, toM: Double): Int? {
        val from = heart[firstIndex { alongM[it] >= fromM }]
        val to = heart[firstIndex { alongM[it] >= toM }]
        val seconds = to.seconds - from.seconds
        return if (seconds > 0) ((to.beats - from.beats).toDouble() / seconds).roundToInt() else null
    }

    /** First index for which the monotone [isAfter] holds. */
    private inline fun firstIndex(isAfter: (Int) -> Boolean): Int {
        var low = 0
        var high = alongM.lastIndex
        while (low < high) {
            val mid = (low + high) / 2
            if (isAfter(mid)) high = mid else low = mid + 1
        }
        return low
    }
}

/**
 * Builds a [RouteTimeline] from the stored seconds of a ride, page by page. Only the longest pass over the route
 * counts: not the stretch used on the way to the start, nor a second lap of a loop.
 */
public class RouteTimelineBuilder(route: List<RoutePoint>, startedAtMs: Long, events: List<RideEvent>) {
    private class Entry(val alongM: Double, val movingMs: Long, val stops: Int, val heart: RouteTimeline.HeartSum)

    /** One way over the route, thinned to [GhostConfig.TIMELINE_STEP_M]. */
    private class Pass(val first: Entry) {
        private val entries = arrayListOf(first)
        var furthest = first
            private set
        val lengthM: Double get() = furthest.alongM - first.alongM

        fun add(entry: Entry) {
            if (entry.alongM <= furthest.alongM) return
            furthest = entry
            if (entry.alongM - entries.last().alongM >= GhostConfig.TIMELINE_STEP_M) entries += entry
        }

        fun all(): List<Entry> = if (entries.last() === furthest) entries else entries + furthest
    }

    private val tracker = RouteTracker(route)
    private val standing = standingSeconds(events.sortedBy { it.timeMs })
    private var longest: Pass? = null
    private var current: Pass? = null
    private var previousAlongM = 0.0
    private var previousMs: Long? = startedAtMs
    private var movingMs = 0L
    private var stops = 0
    private var heart = RouteTimeline.HeartSum(beats = 0, seconds = 0)

    /** Next stored second, in time order. */
    public fun add(sample: RideSample) {
        val second = sample.timeMs / Units.MS_PER_SECOND
        if (standing.any { second in it }) {
            if (previousMs != null) stops++
            previousMs = null
            return
        }
        previousMs?.let { previous ->
            val interval = sample.timeMs - previous
            if (interval in 1..RecordingConfig.MAX_TICK_INTERVAL_MS) movingMs += interval
        }
        previousMs = sample.timeMs
        sample.heartRateBpm?.let { heart = RouteTimeline.HeartSum(heart.beats + it, heart.seconds + 1) }
        val lat = sample.latDeg
        val lon = sample.lonDeg
        if (lat != null && lon != null) {
            val progress = tracker.update(lat, lon, sample.gpsAccuracyM, sample.timeMs, avgSpeedMps = 0.0)
            if (progress.isNearRoute) addPosition(Entry(progress.distanceAlongM, movingMs, stops, heart))
        }
    }

    private fun addPosition(entry: Entry) {
        val pass = current
        val isNew = pass == null ||
            isLookingForStart(entry.alongM, pass.first.alongM, pass.furthest.alongM) ||
            isJumpBeforeStart(entry.alongM, pass.first.alongM, previousAlongM)
        if (pass == null || isNew) {
            longest = longerPass()
            current = Pass(entry)
        } else {
            pass.add(entry)
        }
        previousAlongM = entry.alongM
    }

    /** A second lap is about as long as the first, which then stays. */
    private fun longerPass(): Pass? {
        val best = longest
        val last = current
        return if (best == null || (last != null && last.lengthM > best.lengthM + GhostConfig.RESTART_WITHIN_M)) {
            last
        } else {
            best
        }
    }

    /**
     * The timeline, or null when the ride was never on the route. [totalMovingMs] is the ride's own moving time:
     * the seconds an auto-resume needs to be sure are in it but have no samples, so they are shared over the stops.
     */
    public fun build(totalMovingMs: Long): RouteTimeline? {
        val all = longerPass()?.all().orEmpty()
        if (all.size < 2) return null
        val perStop = if (stops == 0) 0L else (totalMovingMs - movingMs) / stops
        val correction = perStop.coerceIn(0L, GhostConfig.MAX_RESUME_CORRECTION_MS)
        return RouteTimeline(
            alongM = DoubleArray(all.size) { all[it].alongM },
            movingMs = LongArray(all.size) { all[it].movingMs + all[it].stops * correction },
            heart = Array(all.size) { all[it].heart },
        )
    }
}

/** On the route line now: neither declared off route nor drifting away from it. */
internal val RouteProgress.isNearRoute: Boolean
    get() = !isOffRoute && distanceFromRouteM <= RouteTrackerConfig.OFF_ROUTE_DISTANCE_M

/** True when a rider who had barely begun went back before their start: the comparison begins again there. */
internal fun isLookingForStart(alongM: Double, startM: Double, furthestM: Double): Boolean =
    alongM < startM && furthestM - startM <= GhostConfig.RESTART_WITHIN_M

/** True when the rider is suddenly well before their start: over the end of a loop, or after using a later part. */
internal fun isJumpBeforeStart(alongM: Double, startM: Double, previousM: Double): Boolean =
    alongM < startM && previousM - alongM > GhostConfig.RESTART_WITHIN_M
