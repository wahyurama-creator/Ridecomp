package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.ghost.GhostPhase
import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeIdGenerator
import com.ridecomp.core.testing.FakeRideNameProvider
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.usecase.GetGhostCandidatesUseCase
import com.ridecomp.core.usecase.LoadGhostUseCase
import com.ridecomp.core.usecase.LoadRouteTimelineUseCase
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** T29.1a: rides recorded, stored and raced through the whole recording pipeline. */
class GhostRideTest {
    private val repository = FakeActivityRepository()
    private val routes = FakeRouteRepository()
    private val loadGhost = LoadGhostUseCase(repository)
    private val points = (0..20).map {
        RoutePoint(-7.0 + it * 100 * RIDE_SIM_METER_IN_LAT_DEG, 110.0, null, it * 100.0)
    }
    private var session = newSession()
    private var second = 0L
    private var northM = 0.0
    private val now: Long get() = RIDE_SIM_START_MS + second * 1_000

    private fun newSession() =
        RecordingSession(repository, FakeIdGenerator(), FakeRideNameProvider(), RecordingLogger())

    private fun setup(routeId: Long, ghostId: Long? = null) = RideSetup(
        RideSettings(drinkIntervalMin = null, eatIntervalMin = null),
        AltitudeSource.GPS,
        routeId = routeId,
        routePoints = points,
        ghostActivityId = ghostId,
    )

    private suspend fun ride(seconds: Int, mps: Double): LiveRide {
        var live: LiveRide? = null
        repeat(seconds) {
            second++
            northM += mps
            session.onLocation(LocationFix(now, -7.0 + northM * RIDE_SIM_METER_IN_LAT_DEG, 110.0, 100.0, 5.0, abs(mps)))
            live = session.tick(now)?.live
        }
        return requireNotNull(live)
    }

    private suspend fun start(setup: RideSetup): Long {
        northM = 0.0
        session.start(setup, now)
        return requireNotNull(session.activityId)
    }

    private suspend fun save() {
        session.perform(RideAction.PAUSE, now)
        session.perform(RideAction.FINISH, now)
        session.perform(RideAction.SAVE, now)
    }

    private fun assertDelta(expectedMs: Long, live: LiveRide, toleranceMs: Long = 1_500) {
        val delta = assertNotNull(live.ghost?.deltaMs)
        assertTrue(abs(delta - expectedMs) <= toleranceMs, "expected $expectedMs but was $delta")
    }

    @Test
    fun `candidates are full rides of the route, fastest first`() = runTest {
        val routeId = routes.save(NewRoute("Loop", null, points, 2_000.0, 0.0, 0))
        val candidates = GetGhostCandidatesUseCase(routes, repository, LoadRouteTimelineUseCase(repository))
        assertEquals(emptyList(), candidates(routeId))

        val slow = start(setup(routeId)).also { ride(250, 8.0) }
        save()
        start(setup(routeId)).also { ride(60, 12.0) }
        save()
        val fast = start(setup(routeId)).also { ride(200, 10.0) }
        save()

        assertEquals(listOf(fast, slow), candidates(routeId).map { it.activity.id })
        assertEquals(setOf(fast, slow), repository.routeTimes.keys)
        assertEquals(listOf(fast, slow), candidates(routeId).map { it.activity.id })
        assertEquals(emptyList(), candidates(99))
    }

    @Test
    fun `the time over the route decides, not the way there, and a ride elsewhere is no ghost`() = runTest {
        val routeId = routes.save(NewRoute("Loop", null, points, 2_000.0, 0.0, 0))
        val steady = start(setup(routeId)).also { ride(250, 8.0) }
        save()
        // 1 km to the start and faster on the route: more moving time in all.
        val fromHome = start(setup(routeId))
        northM = -1_000.0
        ride(200, 5.0)
        ride(200, 10.0)
        save()
        // Turns round after 1 km: long enough, but half the route.
        start(setup(routeId)).also { ride(100, 10.0) }
        ride(110, -10.0)
        save()

        val found = GetGhostCandidatesUseCase(routes, repository, LoadRouteTimelineUseCase(repository))(routeId)

        assertEquals(listOf(fromHome, steady), found.map { it.activity.id })
        assertEquals(200_000.0, found.first().routeMovingMs.toDouble(), 5_000.0)
        assertEquals(3, repository.routeTimes.size)
    }

    @Test
    fun `stops of both rides are left out and a killed ride goes on against its ghost`() = runTest {
        // The ghost stops for a minute halfway.
        val ghostId = start(setup(1)).also { ride(100, 10.0) }
        ride(60, 0.0)
        ride(100, 10.0)
        save()

        val id = start(setup(1, ghostId))
        session.attachGhost(assertNotNull(loadGhost(ghostId, points)), own = null)
        ride(50, 8.0)
        ride(90, 0.0)
        val before = ride(100, 8.0)
        assertDelta(30_000, before)

        // Killed: only what was stored is left.
        session = newSession()
        val stored = assertNotNull(repository.get(id))
        assertEquals(ghostId, stored.ghostActivityId)
        session.resume(stored, setup(1, stored.ghostActivityId), RideStatus.RECORDING, now)
        val own = LoadRouteTimelineUseCase(repository)(stored, points)
        session.attachGhost(assertNotNull(loadGhost(ghostId, points)), own)
        val after = ride(50, 8.0)
        // Up to 5 s were not stored yet when it was killed; the lag gained in them is lost.
        assertDelta(40_000, after, toleranceMs = 2_500)
        assertEquals(GhostPhase.RACING, after.ghost?.phase)
    }
}
