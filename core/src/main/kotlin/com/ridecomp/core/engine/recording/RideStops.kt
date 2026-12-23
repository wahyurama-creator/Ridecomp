package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.GhostConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType

/** When a stored ride stood still, to take the stops out of a stretch between two moments of it (D-221). */
internal class RideStops(activity: Activity, events: List<RideEvent>) {
    private class Stop(val fromMs: Long, val toMs: Long, val isAutoResumed: Boolean) {
        fun within(startMs: Long, endMs: Long): Long = (minOf(toMs, endMs) - maxOf(fromMs, startMs)).coerceAtLeast(0)
    }

    private val rideEndMs =
        activity.endedAtMs ?: (activity.startedAtMs + activity.totals.elapsedS * Units.MS_PER_SECOND)
    private val stops: List<Stop> = events.sortedBy { it.timeMs }.let { sorted ->
        sorted.mapIndexedNotNull { index, event -> if (event.isPause) stop(event, sorted.drop(index + 1)) else null }
    }

    /**
     * An auto-resume comes some seconds after the rider set off; the ride's own moving time has them. Shared over
     * the stops, as in the route timeline.
     */
    private val perResumeMs: Long = run {
        val count = stops.count { it.isAutoResumed }
        val ridingMs = rideEndMs - activity.startedAtMs - stops.sumOf { it.within(activity.startedAtMs, rideEndMs) }
        val missingMs = activity.totals.movingS * Units.MS_PER_SECOND - ridingMs
        if (count == 0) 0L else (missingMs / count).coerceIn(0L, GhostConfig.MAX_RESUME_CORRECTION_MS)
    }

    /** Time spent standing between two moments of the ride. */
    fun stoppedMs(startMs: Long, endMs: Long): Long = stops.sumOf { stop ->
        val standingMs = stop.within(startMs, endMs)
        val hasResumed = stop.isAutoResumed && stop.toMs in startMs..endMs
        if (hasResumed) (standingMs - perResumeMs).coerceAtLeast(0) else standingMs
    }

    /** Until the resume; without one (recovered after a crash) until the gap, the next pause or the end. */
    private fun stop(pause: RideEvent, after: List<RideEvent>): Stop {
        val later = after.takeWhile { !it.isPause }
        val end = later.firstOrNull { it.type == RideEventType.AUTO_RESUME || it.type == RideEventType.RESUME }
            ?: later.firstOrNull { it.type == RideEventType.GAP }
            ?: after.getOrNull(later.size)
        return Stop(pause.timeMs, end?.timeMs ?: rideEndMs, end?.type == RideEventType.AUTO_RESUME)
    }

    private val RideEvent.isPause: Boolean
        get() = type == RideEventType.AUTO_PAUSE || type == RideEventType.PAUSE
}
