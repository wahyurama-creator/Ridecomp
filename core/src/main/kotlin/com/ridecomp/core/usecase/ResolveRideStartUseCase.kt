package com.ridecomp.core.usecase

import com.ridecomp.core.repository.BikeRepository
import com.ridecomp.core.repository.RouteRepository
import kotlinx.coroutines.flow.first

/** What a new ride really starts with. */
public data class RideStart(val profileId: Long?, val routeId: Long?)

/**
 * Checks what the pre-ride screen asked for against the stored data: the rider may press start before the screen
 * has read it. The selected bike decides the profile (D-89), and a deleted route is dropped.
 */
public class ResolveRideStartUseCase(private val bikes: BikeRepository, private val routes: RouteRepository) {
    public suspend operator fun invoke(profileId: Long?, routeId: Long?): RideStart = RideStart(
        profileId = ObserveBikeChoiceUseCase(bikes)().first().selected?.profileId ?: profileId,
        routeId = routeId?.takeIf { routes.observe(it).first() != null },
    )
}
