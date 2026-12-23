package com.ridecomp.core.engine.ghost

import com.ridecomp.core.config.GhostConfig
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
    private var previousM = 0.0

    /** Last known place of a ride recovered after a crash, until the next position. */
    private var recoveredAt: Mark? = null

    /** Riding time that went by unmeasured while the app was dead (D-227). */
    private var unmeasuredMs = 0L

    /** Null without a ghost. */
    public var status: GhostStatus? = null
        private set

    /** Sets the opponent. [own] is what this ride did before it was recovered after a crash; null for a new ride. */
    public fun attach(ghost: Ghost, own: RouteTimeline? = null) {
        this.ghost = ghost
        status = waiting(ghost)
        if (own == null) return
        val from = maxOf(own.startM, ghost.timeline.startM)
        start = Mark(from, own.movingMsAt(from))
        furthestM = own.endM
        previousM = own.endM
        recoveredAt = Mark(own.endM, own.movingMsAt(own.endM))
        compare(ghost, own.endM, own.movingMsAt(minOf(own.endM, ghost.timeline.endM)))
    }

    /** [progress] is where the rider is on the route from a fresh fix, null without one: the values then stay. */
    public fun onSecond(isRiding: Boolean, progress: RouteProgress?, movingMs: Long) {
        if (!isRiding || progress == null) return
        if (progress.isNearRoute) {
            onPosition(progress.distanceAlongM, movingMs)
        } else if (progress.isOffRoute && status?.phase == GhostPhase.RACING) {
            status = status?.copy(phase = GhostPhase.OFF_ROUTE)
        }
    }

    private fun onPosition(alongM: Double, movingMs: Long) {
        val from = start
        if (from == null || isNewStart(from, alongM)) {
            start = Mark(alongM, movingMs)
            furthestM = alongM
            recoveredAt = null
            unmeasuredMs = 0L
            status = ghost?.let(::waiting)
        }
        furthestM = maxOf(furthestM, alongM)
        previousM = alongM
        val opponent = ghost
        if (opponent != null && status?.phase != GhostPhase.FINISHED) {
            recoveredAt?.let { unmeasuredMs = unmeasuredSince(it, opponent, alongM, movingMs) }
            recoveredAt = null
            compare(opponent, alongM, movingMs)
        }
    }

    private fun isNewStart(from: Mark, alongM: Double): Boolean {
        val timeline = ghost?.timeline
        val isBeforeGhost = timeline != null && from.alongM < timeline.startM
        val hasResult = timeline != null &&
            furthestM - from.alongM >= timeline.lengthM * GhostConfig.KEEP_RESULT_SHARE
        return isBeforeGhost ||
            isLookingForStart(alongM, from.alongM, furthestM) ||
            (!hasResult && isJumpBeforeStart(alongM, from.alongM, previousM))
    }

    /**
     * How long the app was dead is unknown. The rider is taken to have kept the ghost's pace since [last], unless the
     * time measured since then is already longer (a detour).
     */
    private fun unmeasuredSince(last: Mark, ghost: Ghost, alongM: Double, movingMs: Long): Long {
        val ghostMs = ghost.timeline.movingMsAt(alongM) - ghost.timeline.movingMsAt(last.alongM)
        return (ghostMs - (movingMs - last.movingMs)).coerceAtLeast(0L)
    }

    private fun compare(ghost: Ghost, alongM: Double, movingMs: Long) {
        val from = start ?: return
        val timeline = ghost.timeline
        // Too close to the ghost's end there is nothing to race: often the way to the start of a loop.
        val canRace = from.alongM >= timeline.startM && timeline.endM - from.alongM > GhostConfig.RESTART_WITHIN_M
        if (!canRace || alongM < from.alongM) return
        val ghostHereMs = timeline.movingMsAt(alongM)
        val ghostNeededMs = ghostHereMs - timeline.movingMsAt(from.alongM)
        val deltaMs = movingMs - from.movingMs + unmeasuredMs - ghostNeededMs
        val ghostAlongM = timeline.alongMAt(ghostHereMs + deltaMs)
        status = status?.copy(
            phase = if (alongM >= timeline.endM) GhostPhase.FINISHED else GhostPhase.RACING,
            deltaMs = deltaMs,
            ghostAlongM = ghostAlongM,
            gapM = ghostAlongM - alongM,
        )
    }

    private fun waiting(ghost: Ghost) = GhostStatus(ghost.activityId, ghost.startedAtMs)
}
