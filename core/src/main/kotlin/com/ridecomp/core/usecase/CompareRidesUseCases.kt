package com.ridecomp.core.usecase

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.ComparedSegment
import com.ridecomp.core.engine.ghost.RideComparison
import com.ridecomp.core.engine.ghost.RidePart
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.engine.segments.SegmentMatch
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.RankedSegmentEffort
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
            ?.copy(segments = compareSegments(activityId, otherId))
    }

    /** In the order of this ride; the fastest pass of each ride counts when it passed more than once. */
    private suspend fun compareSegments(activityId: Long, otherId: Long): List<ComparedSegment> {
        val otherBest = bestPasses(otherId)
        return bestPasses(activityId).mapNotNull { (id, own) ->
            otherBest[id]?.let { ComparedSegment(id, own.segmentName, own.match.toPart(), it.match.toPart()) }
        }
    }

    private suspend fun bestPasses(activityId: Long): Map<Long, RankedSegmentEffort> =
        segments.observeRanked(activityId).first().groupBy { it.segmentId }
            .mapValues { (_, passes) -> passes.minBy { it.match.elapsedS } }

    private fun SegmentMatch.toPart() = RidePart(
        timeMs = (elapsedS * Units.MS_PER_SECOND).toLong(),
        speedMps = avgSpeedMps,
        heartRateBpm = avgHeartRateBpm,
    )
}
