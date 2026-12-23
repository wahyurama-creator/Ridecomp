package com.ridecomp.core.engine.ghost

import com.ridecomp.core.engine.route.RouteProgress

/** An earlier ride to race on the same route (D-220). */
public class Ghost(public val activityId: Long, public val startedAtMs: Long, public val timeline: RouteTimeline)

/** Where the race against the ghost stands. */
public enum class GhostPhase {
    /** Not yet on the part of the route the ghost rode. */
    WAITING,
    RACING,

    /** Off the route: the values are the last ones on it, until the rider is back. */
    OFF_ROUTE,

    /** The end of the ghost's ride was reached: the values are final. */
    FINISHED,
}

/** The live comparison with the ghost. Distances are null while [GhostPhase.WAITING]. */
public data class GhostStatus(
    val activityId: Long,
    val startedAtMs: Long,
    val phase: GhostPhase = GhostPhase.WAITING,
    /** Moving time against the ghost at the same place: negative = ahead of it. */
    val deltaMs: Long? = null,
    /** Where the ghost is on the route now, for the map (D-224). */
    val ghostAlongM: Double? = null,
    /** Meters from the rider to the ghost along the route: negative = the ghost is behind. */
    val gapM: Double? = null,
)

/**
 * Races a [Ghost] over the followed route. Both clocks begin where the rider joined the route, so a ride to the
 * start does not count. The ghost may arrive after the ride started ([attach]): reading it takes a moment.
 * Confined to one coroutine (CONC-01).
 */
public class GhostFollower {
    private class Mark(val alongM: Double, val movingMs: Long)

    private var ghost: Ghost? = null
    private var start: Mark? = null
    private var furthestM = 0.0

    /** Lead or lag at [start]: zero, or what a recovered ride had before. */
    private var carriedMs = 0L
    private var isRecovered = false

    /** Null without a ghost. */
    public var status: GhostStatus? = null
        private set

    /**
     * Sets the opponent. [own] is what this ride did before it was recovered after a crash; null for a new ride. The
     * time ridden while the app was dead is unknown, so the lead before it is kept until the next position.
     */
    public fun attach(ghost: Ghost, own: RouteTimeline? = null) {
        this.ghost = ghost
        status = GhostStatus(ghost.activityId, ghost.startedAtMs)
        if (own == null) return
        val from = maxOf(own.startM, ghost.timeline.startM)
        start = Mark(from, own.movingMsAt(from))
        furthestM = own.endM
        if (own.endM > from) compare(ghost, own.endM, own.movingMsAt(minOf(own.endM, ghost.timeline.endM)))
        isRecovered = true
    }

    /** [progress] is where the rider is on the route from a fresh fix, null without one: the values then stay. */
    public fun onSecond(isRiding: Boolean, progress: RouteProgress?, movingMs: Long) {
        if (!isRiding || progress == null || status?.phase == GhostPhase.FINISHED) return
        if (progress.isNearRoute) {
            updateStart(progress.distanceAlongM, movingMs)
            ghost?.let { compare(it, progress.distanceAlongM, movingMs) }
        } else if (progress.isOffRoute && status?.phase == GhostPhase.RACING) {
            status = status?.copy(phase = GhostPhase.OFF_ROUTE)
        }
    }

    private fun updateStart(alongM: Double, movingMs: Long) {
        if (isRecovered) {
            isRecovered = false
            status?.deltaMs?.let {
                carriedMs = it
                start = Mark(alongM, movingMs)
                furthestM = alongM
            }
        }
        val current = start
        val isBeforeGhost = current != null && ghost?.let { current.alongM < it.timeline.startM } == true
        if (current == null || isBeforeGhost || isNewStart(alongM, current.alongM, furthestM)) {
            start = Mark(alongM, movingMs)
            furthestM = alongM
        }
        furthestM = maxOf(furthestM, alongM)
    }

    private fun compare(ghost: Ghost, alongM: Double, movingMs: Long) {
        val from = start ?: return
        val timeline = ghost.timeline
        // Joining past the ghost's end is no race, unless a recovered ride crossed the end while the app was dead.
        val isPastEnd = from.alongM >= timeline.endM && status?.deltaMs == null
        if (from.alongM < timeline.startM || isPastEnd) return
        val ghostHereMs = timeline.movingMsAt(alongM)
        val ghostNeededMs = ghostHereMs - timeline.movingMsAt(from.alongM)
        val deltaMs = carriedMs + (movingMs - from.movingMs) - ghostNeededMs
        val ghostAlongM = timeline.alongMAt(ghostHereMs + deltaMs)
        status = status?.copy(
            phase = if (alongM >= timeline.endM) GhostPhase.FINISHED else GhostPhase.RACING,
            deltaMs = deltaMs,
            ghostAlongM = ghostAlongM,
            gapM = ghostAlongM - alongM,
        )
    }
}
