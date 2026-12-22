package com.ridecomp.core.usecase

import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.model.Bike
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeRouteRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class ResolveRideStartUseCaseTest {
    @Test
    fun `the selected bike decides the profile, also when the screen sent none or an old one`() = runTest {
        val bikes = FakeBikeRepository(listOf(Bike(id = 1, profileId = 10), Bike(id = 2, profileId = 20)))
        val resolve = ResolveRideStartUseCase(bikes, FakeRouteRepository())
        assertEquals(10L, resolve(profileId = null, routeId = null).profileId)

        SelectBikeUseCase(bikes)(2)
        assertEquals(20L, resolve(profileId = 10, routeId = null).profileId)

        val noBike = ResolveRideStartUseCase(FakeBikeRepository(emptyList()), FakeRouteRepository())
        assertEquals(10L, noBike(profileId = 10, routeId = null).profileId)
    }

    @Test
    fun `a deleted route is dropped`() = runTest {
        val routes = FakeRouteRepository()
        val resolve = ResolveRideStartUseCase(FakeBikeRepository(), routes)
        val id = routes.save(NewRoute("Loop", null, emptyList(), distanceM = 0.0, ascentM = 0.0, createdAtMs = 0))
        assertEquals(id, resolve(profileId = null, routeId = id).routeId)

        routes.delete(id)
        assertEquals(null, resolve(profileId = null, routeId = id).routeId)
    }
}
