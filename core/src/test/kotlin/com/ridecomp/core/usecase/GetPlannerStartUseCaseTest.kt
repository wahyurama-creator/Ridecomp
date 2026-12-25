package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeRouteRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Case 41 of Fase 31: last ride, then newest route, then newest map. */
class GetPlannerStartUseCaseTest {
    private val activities = FakeActivityRepository()
    private val routes = FakeRouteRepository()
    private val maps = FakeOfflineMapRepository()
    private val start = GetPlannerStartUseCase(activities, routes, maps)

    private suspend fun ride(startedAtMs: Long, vararg samples: RideSample) {
        val id = activities.create(NewActivity("u$startedAtMs", "Ride", startedAtMs))
        activities.appendSamples(id, samples.toList())
        activities.finish(id, "Ride", RideTotals(), startedAtMs + 1)
    }

    @Test
    fun `the first known place is used, indoor rides are passed over`() = runTest {
        assertNull(start())

        maps.add("here", sizeBytes = 1)
        assertIs<PlannerStart.Area>(start())

        routes.save(NewRoute("Loop", null, listOf(RoutePoint(1.0, 2.0, null, 0.0)), 0.0, 0.0, 0))
        assertEquals(PlannerStart.Place(TrailPoint(1.0, 2.0)), start())

        // No position in the first second.
        ride(10, RideSample(0), RideSample(1_000, latDeg = 3.0, lonDeg = 4.0))
        ride(20, RideSample(0))
        assertEquals(PlannerStart.Place(TrailPoint(3.0, 4.0)), start())
    }
}
