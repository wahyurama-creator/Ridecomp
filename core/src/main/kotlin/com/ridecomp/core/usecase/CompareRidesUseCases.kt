package com.ridecomp.core.usecase

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.ComparedSegment
import com.ridecomp.core.engine.ghost.RideComparison
import com.ridecomp.core.engine.ghost.RidePart
import com.ridecomp.core.engine.recording.RideStops
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.engine.segments.SegmentMatch
import com.ridecomp.core.model.Activity
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.repository.SegmentRepository
import kotlinx.coroutines.flow.first

/** The rides [ride] can be compared with: [others] on the same [route], fastest first. */
public data class ComparableRides(val route: Route, val ride: GhostCandidate, val others: List<GhostCandidate>) {
    /** The fastest of all, [ride] included. */
    public val fastestId: Long
        get() = (others + ride).minBy { it.routeMovingMs }.activity.id
}

/**
 * What a ride can be compared with (T29.2); null for a ride without a route, not over the whole route, or whose
 * route was deleted. CPU work: the caller runs it on the default dispatcher.
 */
public class GetComparableRidesUseCase(
    private val activities: ActivityRepository,
    private val routes: RouteRepository,
    private val getCandidates: GetGhostCandidatesUseCase,
) {
    public suspend operator fun invoke(activityId: Long): ComparableRides? {
        val route = activities.get(activityId)?.routeId?.let { routes.observe(it).first() } ?: return null
        val (own, others) = getCandidates(route.id).partition { it.activity.id == activityId }
        return own.firstOrNull()?.let { ComparableRides(route, it, others) }
    }
}

/**
 * Two rides over the same route: in all, along the route, per split and on the personal segments both passed
 * (D-222). Null when one was deleted or they share no route. CPU work: the caller runs it on the default dispatcher.
 */
public class CompareRidesUseCase(
    private val activities: ActivityRepository,
    private val routes: RouteRepository,
    private val segments: SegmentRepository,
    private val loadTimeline: LoadRouteTimelineUseCase,
) {
    public suspend operator fun invoke(activityId: Long, otherId: Long, splitM: Double): RideComparison? {
        val own = activities.get(activityId)
        val other = activities.get(otherId)
        val routeId = own?.routeId?.takeIf { it == other?.routeId }
        if (own == null || other == null || routeId == null) return null
        val points = routes.getPoints(routeId)
        val ownTimeline = if (points.size >= 2) loadTimeline(own, points) else null
        val otherTimeline = ownTimeline?.let { loadTimeline(other, points) }
        return otherTimeline?.let { RideComparison.of(ownTimeline, it, splitM) }
            ?.copy(segments = compareSegments(own, other))
    }

    /** In the order of this ride; the fastest pass of each ride counts when it passed more than once. */
    private suspend fun compareSegments(own: Activity, other: Activity): List<ComparedSegment> {
        val otherBest = bestPasses(other).associateBy { it.segmentId }
        return bestPasses(own).mapNotNull { pass ->
            otherBest[pass.segmentId]?.let { ComparedSegment(pass.segmentId, pass.name, pass.part, it.part) }
        }
    }

    private class Pass(val segmentId: Long, val name: String, val part: RidePart)

    private suspend fun bestPasses(activity: Activity): List<Pass> {
        val stops = RideStops(activity, activities.getEvents(activity.id))
        return segments.observeRanked(activity.id).first()
            .map { Pass(it.segmentId, it.segmentName, it.match.toPart(stops)) }
            .groupBy { it.segmentId }
            .map { (_, passes) -> passes.minBy { it.part.timeMs } }
    }

    /** Stops left out, as in the rest of the comparison (D-221); the segment's own page shows elapsed time. */
    private fun SegmentMatch.toPart(stops: RideStops): RidePart {
        val elapsedMs = elapsedS * Units.MS_PER_SECOND
        val movingMs = (elapsedMs - stops.stoppedMs(startMs, endMs)).toLong()
        return RidePart(
            timeMs = movingMs.coerceAtLeast(0),
            speedMps = if (movingMs > 0) avgSpeedMps * elapsedMs / movingMs else null,
            heartRateBpm = avgHeartRateBpm,
        )
    }
}
