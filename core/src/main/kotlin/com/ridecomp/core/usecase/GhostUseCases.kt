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

/**
 * Rides that can be raced on a route, fastest (moving time) first; empty for a route never ridden to its end, so
 * a new rider has no ghost to choose (D-225).
 */
public class GetGhostCandidatesUseCase(private val routes: RouteRepository, private val rides: RouteRideRepository) {
    public suspend operator fun invoke(routeId: Long): List<Activity> {
        val route = routes.observe(routeId).first() ?: return emptyList()
        return rides.finishedOnRoute(routeId, route.distanceM * GhostConfig.MIN_ROUTE_SHARE)
            .sortedBy { it.totals.movingS }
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
