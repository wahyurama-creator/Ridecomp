package com.ridecomp.core.usecase

import app.cash.turbine.test
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.engine.wayback.RoadTiles
import com.ridecomp.core.engine.wayback.TestRoad
import com.ridecomp.core.engine.wayback.Town
import com.ridecomp.core.model.BatteryMode
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRoadTileSource
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveWayBackUseCaseTest {
    private val controller = FakeRideController()
    private val routes = FakeRouteRepository()

    /** The route runs along x = 1000; roads lead to it at 700 and 1300 m. */
    private val roads = FakeRoadTileSource(
        Town.tiles(
            TestRoad(1000 to 200, 1000 to 1800),
            TestRoad(700 to 200, 700 to 1800),
            TestRoad(700 to 700, 1000 to 700),
            TestRoad(700 to 1300, 1000 to 1300),
        ),
    )
    private val logger = RecordingLogger()
    private val observe =
        ObserveWayBackUseCase(controller, routes, roads, TestDispatcherProvider(UnconfinedTestDispatcher()), logger)

    private suspend fun saveRoute(): Long = routes.save(
        NewRoute(
            name = "Route",
            sourceLabel = null,
            distanceM = 1600.0,
            ascentM = 0.0,
            createdAtMs = 0,
            points = (0..16).map {
                val place = Town.at(1000.0, 200.0 + it * 100)
                RoutePoint(place.latDeg, place.lonDeg, null, it * 100.0)
            },
        ),
    )

    private fun ride(
        routeId: Long,
        east: Double,
        south: Double,
        nowMs: Long,
        isOffRoute: Boolean = true,
        batteryMode: BatteryMode = BatteryMode.NORMAL,
    ): LiveRide {
        val place = Town.at(east, south)
        return LiveRide(
            status = RideStatus.RECORDING,
            nowMs = nowMs,
            batteryMode = batteryMode,
            latDeg = place.latDeg,
            lonDeg = place.lonDeg,
            routeId = routeId,
            route = RouteProgress(500.0, 1_100.0, 300.0, isOffRoute, etaMs = null, remainingAscentM = null),
        )
    }

    @Test
    fun `the way shows off the route, shortens and disappears back on it`() = runTest {
        val id = saveRoute()
        observe().test {
            assertNull(awaitItem())
            controller.live.value = ride(id, 700.0, 1000.0, nowMs = 0)
            assertEquals(600.0, assertNotNull(expectMostRecentItem()).distanceM, 5.0)
            controller.live.value = ride(id, 700.0, 1200.0, nowMs = 1_000)
            assertEquals(400.0, assertNotNull(expectMostRecentItem()).distanceM, 5.0)
            controller.live.value = ride(id, 1000.0, 1300.0, nowMs = 2_000, isOffRoute = false)
            assertNull(expectMostRecentItem())
        }
        assertEquals(1, roads.reads)
    }

    @Test
    fun `leaving the way looks for a new one, not more often than every three seconds`() = runTest {
        val id = saveRoute()
        observe().test {
            controller.live.value = ride(id, 700.0, 1000.0, nowMs = 0)
            assertNotNull(expectMostRecentItem())
            // Past the turn at 1300 m: the old way stays until the next search.
            controller.live.value = ride(id, 700.0, 1370.0, nowMs = 2_000)
            expectNoEvents()
            controller.live.value = ride(id, 700.0, 1380.0, nowMs = 3_000)
            assertEquals(380.0, assertNotNull(expectMostRecentItem()).distanceM, 5.0)
        }
        // The roads read first are used again.
        assertEquals(1, roads.reads)
    }

    @Test
    fun `no way without an offline map or in the battery saver`() = runTest {
        val id = saveRoute()
        observe().test {
            assertNull(awaitItem())
            controller.live.value = ride(id, 700.0, 1000.0, nowMs = 0, batteryMode = BatteryMode.SAVER)
            assertEquals(0, roads.reads)
            roads.tiles = null
            controller.live.value = ride(id, 700.0, 1000.0, nowMs = 1_000)
            controller.live.value = ride(id, 700.0, 1010.0, nowMs = 2_000)
            expectNoEvents()
        }
        assertEquals(1, roads.reads)
    }

    @Test
    fun `a failure while reading the roads ends the way, not the ride`() = runTest {
        val id = saveRoute()
        roads.tiles = RoadTiles { _, _ -> error("Damaged") }
        observe().test {
            assertNull(awaitItem())
            controller.live.value = ride(id, 700.0, 1000.0, nowMs = 0)
            awaitComplete()
        }
        assertEquals(1, logger.entries.size)
    }

    @Test
    fun `a route without points has no way back`() = runTest {
        observe().test {
            assertNull(awaitItem())
            controller.live.value = ride(routeId = 99, 700.0, 1000.0, nowMs = 0)
            expectNoEvents()
        }
        assertEquals(1, roads.reads)
    }
}
