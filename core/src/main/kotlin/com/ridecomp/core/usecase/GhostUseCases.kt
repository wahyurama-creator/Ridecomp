package com.ridecomp.core.usecase

import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.config.GhostConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.Ghost
import com.ridecomp.core.engine.ghost.RouteTimeline
import com.ridecomp.core.engine.ghost.RouteTimelineBuilder
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.Activity
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.repository.RouteRideRepository
import kotlinx.coroutines.flow.first

/** A ride that can be raced and its moving time over the route, without the way there and back. */
public data class GhostCandidate(val activity: Activity, val routeMovingMs: Long) {
    /** Average over the route of [routeM]; null without a time. */
    public fun speedMps(routeM: Double): Double? =
        routeMovingMs.takeIf { it > 0 }?.let { routeM * Units.MS_PER_SECOND / it }
}

/**
 * Rides that can be raced on a route, fastest over the route first; empty for a route never ridden to its end, so a
 * new rider has no ghost to choose (D-225). Each ride is measured once and the result stored (D-228). CPU work: the
 * caller runs it on the default dispatcher.
 */
public class GetGhostCandidatesUseCase(
    private val routes: RouteRepository,
    private val rides: RouteRideRepository,
    private val loadTimeline: LoadRouteTimelineUseCase,
) {
    public suspend operator fun invoke(routeId: Long): List<GhostCandidate> {
        val route = routes.observe(routeId).first() ?: return emptyList()
        val onRoute = rides.finishedOnRoute(routeId, route.distanceM * GhostConfig.MIN_ROUTE_SHARE)
        val points = if (onRoute.any { !it.isMeasured }) routes.getPoints(routeId) else emptyList()
        return onRoute.mapNotNull { ride ->
            val timeMs = if (ride.isMeasured) ride.routeMovingMs else measure(ride.activity, points)
            timeMs?.let { GhostCandidate(ride.activity, it) }
        }.sortedBy { it.routeMovingMs }
    }

    /** Null for a ride that left most of the route out; scaled to the whole route, so a missing end is no gain. */
    private suspend fun measure(activity: Activity, points: List<RoutePoint>): Long? {
        val routeM = points.lastOrNull()?.cumDistanceM ?: 0.0
        val timeMs = loadTimeline(activity, points)
            ?.takeIf { it.lengthM >= routeM * GhostConfig.MIN_ROUTE_SHARE }
            ?.let { (it.durationMs * (routeM / it.lengthM)).toLong() }
        rides.saveRouteTime(activity.id, timeMs)
        return timeMs
    }
}

/** Reads when a stored ride was where on a route. CPU work: the caller runs it on the default dispatcher. */
public class LoadRouteTimelineUseCase(private val activities: ActivityRepository) {
    public suspend operator fun invoke(activity: Activity, route: List<RoutePoint>): RouteTimeline? {
        val builder = RouteTimelineBuilder(route, activity.startedAtMs, activities.getEvents(activity.id))
        var afterMs = Long.MIN_VALUE
        while (true) {
            val page = activities.getSamples(activity.id, afterMs, ActivityConfig.TRACK_CHUNK_SIZE)
            if (page.isEmpty()) break
            page.forEach(builder::add)
            afterMs = page.last().timeMs
        }
        return builder.build(activity.totals.movingS * Units.MS_PER_SECOND)
    }
}

/** The ghost of a ride; null when it was deleted meanwhile or was never on [route]. */
public class LoadGhostUseCase(private val activities: ActivityRepository) {
    private val loadTimeline = LoadRouteTimelineUseCase(activities)

    public suspend operator fun invoke(activityId: Long, route: List<RoutePoint>): Ghost? {
        val activity = activities.get(activityId) ?: return null
        return loadTimeline(activity, route)?.let { Ghost(activity.id, activity.startedAtMs, it) }
    }
}
