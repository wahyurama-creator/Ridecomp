package com.ridecomp.core.usecase

import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.BikeRepository
import com.ridecomp.core.repository.RouteRepository
import kotlinx.coroutines.flow.first

/** What a new ride really starts with. */
public data class RideStart(val profileId: Long?, val routeId: Long?, val ghostActivityId: Long? = null)

/**
 * Checks what the pre-ride screen asked for against the stored data: the rider may press start before the screen
 * has read it. The selected bike decides the profile (D-89), a deleted route is dropped, and a ghost must be a saved
 * ride of that same route (D-220).
 */
public class ResolveRideStartUseCase(
    private val bikes: BikeRepository,
    private val routes: RouteRepository,
    private val activities: ActivityRepository,
) {
    public suspend operator fun invoke(profileId: Long?, routeId: Long?, ghostActivityId: Long? = null): RideStart {
        val existingRouteId = routeId?.takeIf { routes.observe(it).first() != null }
        return RideStart(
            profileId = ObserveBikeChoiceUseCase(bikes)().first().selected?.profileId ?: profileId,
            routeId = existingRouteId,
            ghostActivityId = ghostActivityId?.takeIf { existingRouteId != null && isRideOf(it, existingRouteId) },
        )
    }

    private suspend fun isRideOf(activityId: Long, routeId: Long): Boolean = activities.get(activityId)
        ?.let { it.status == ActivityStatus.FINISHED && it.routeId == routeId } == true
}
