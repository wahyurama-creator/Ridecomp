package com.ridecomp.core.engine.ghost

import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val METER_IN_LAT_DEG = 1.0 / 111_320.0
private const val START_MS = 1_767_225_600_000L

/** T29.1a: the timeline of a stored ride and the race against it. */
class GhostTest {
    /** Straight north, 1,000 m, a point every 100 m. */
    private val route = (0..10).map { RoutePoint(-7.0 + it * 100 * METER_IN_LAT_DEG, 110.0, null, it * 100.0) }

    private fun sample(second: Int, northM: Double?) = RideSample(
        timeMs = START_MS + second * 1_000L,
        latDeg = northM?.let { -7.0 + it * METER_IN_LAT_DEG },
        lonDeg = northM?.let { 110.0 },
        gpsAccuracyM = 5.0,
        distanceM = 0.0,
    )

    private fun event(second: Int, type: RideEventType) = RideEvent(START_MS + second * 1_000L, type)

    private fun timeline(
        samples: List<RideSample>,
        events: List<RideEvent> = emptyList(),
        totalMovingMs: Long = 0,
    ): RouteTimeline? = RouteTimelineBuilder(route, START_MS, events).apply {
        samples.forEach(::add)
    }.build(totalMovingMs)

    /** 10 m/s from the start to the end of the route. */
    private fun steady(mps: Double = 10.0) =
        assertNotNull(timeline((0..(1_000 / mps).toInt()).map { sample(it, it * mps) }))

    private fun progress(alongM: Double, isOffRoute: Boolean = false, fromRouteM: Double = 0.0) =
        RouteProgress(alongM, 1_000 - alongM, fromRouteM, isOffRoute, etaMs = null, remainingAscentM = null)

    private fun follower(own: RouteTimeline? = null) =
        GhostFollower().apply { attach(Ghost(activityId = 4, startedAtMs = 9, timeline = steady()), own) }

    @Test
    fun `time and place on a steady ride`() {
        val ride = steady()

        assertEquals(0.0, ride.startM, 0.5)
        assertEquals(1_000.0, ride.endM, 0.5)
        assertEquals(50_500.0, ride.movingMsAt(505.0).toDouble(), 60.0)
        assertEquals(505.0, ride.alongMAt(50_500), 0.6)
        assertEquals(ride.endM, ride.alongMAt(999_000))
        assertEquals(0L, ride.movingMsAt(-5.0))
    }

    @Test
    fun `stops do not count and the unrecorded resume seconds are given back`() {
        // 50 s ridden, stands from second 50 (5 s recorded before the pause), resumes at 200: 3 s have no sample.
        val samples = (0..50).map { sample(it, it * 10.0) } + (51..55).map { sample(it, 500.0) } +
            (200..247).map { sample(it, 530.0 + (it - 200) * 10.0) }
        val events = listOf(event(50, RideEventType.AUTO_PAUSE), event(200, RideEventType.AUTO_RESUME))

        val ride = assertNotNull(timeline(samples, events, totalMovingMs = 100_000))

        assertEquals(50_000.0, ride.movingMsAt(500.0).toDouble(), 100.0)
        assertEquals(53_000.0, ride.movingMsAt(530.0).toDouble(), 100.0)
        assertEquals(100_000.0, ride.movingMsAt(1_000.0).toDouble(), 100.0)
    }

    @Test
    fun `a manual pause does not count`() {
        val samples = (0..50).map { sample(it, it * 10.0) } + (600..650).map { sample(it, 500.0 + (it - 600) * 10.0) }

        assertEquals(100_000.0, assertNotNull(timeline(samples)).movingMsAt(1_000.0).toDouble(), 100.0)
    }

    @Test
    fun `a second lap does not replace the first`() {
        val lap = (0..100).map { sample(it, it * 10.0) }
        val again = (101..300).map { sample(it, (it - 101) * 5.0) }

        assertEquals(100_000.0, assertNotNull(timeline(lap + again)).movingMsAt(1_000.0).toDouble(), 100.0)
    }

    @Test
    fun `the way to the start over the end of a loop does not hide the lap`() {
        val approach = (0..30).map { sample(it, 700.0 + it * 10.0) }
        val lap = (31..131).map { sample(it, (it - 31) * 10.0) }

        val ride = assertNotNull(timeline(approach + lap))

        assertEquals(0.0, ride.startM, 0.5)
        assertEquals(1_000.0, ride.endM, 0.5)
        assertEquals(100_000.0, ride.durationMs.toDouble(), 100.0)
    }

    @Test
    fun `a ride without position or never on the route has no timeline`() {
        assertNull(timeline((0..100).map { sample(it, null) }))
        assertNull(timeline((0..100).map { sample(it, 5_000.0 + it) }))
        assertNull(timeline(emptyList()))
    }

    @Test
    fun `faster is ahead and slower is behind`() {
        val follower = follower()
        assertEquals(GhostPhase.WAITING, follower.status?.phase)
        follower.onSecond(true, progress(0.0), movingMs = 60_000)

        // 300 m in 20 s: the ghost needed 30 s and is at 200 m.
        follower.onSecond(true, progress(300.0), movingMs = 80_000)
        val ahead = assertNotNull(follower.status)
        assertEquals(GhostPhase.RACING, ahead.phase)
        assertEquals(-10_000.0, assertNotNull(ahead.deltaMs).toDouble(), 100.0)
        assertEquals(200.0, assertNotNull(ahead.ghostAlongM), 1.0)
        assertEquals(-100.0, assertNotNull(ahead.gapM), 1.0)

        follower.onSecond(true, progress(400.0), movingMs = 120_000)
        assertEquals(20_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
        assertEquals(200.0, assertNotNull(follower.status?.gapM), 1.0)
    }

    @Test
    fun `leaving the route holds the values until the rider is back`() {
        val follower = follower()
        follower.onSecond(true, progress(0.0), 0)
        follower.onSecond(true, progress(300.0), 20_000)
        val before = assertNotNull(follower.status)

        follower.onSecond(true, progress(300.0, fromRouteM = 70.0), 25_000)
        assertEquals(before, follower.status)
        follower.onSecond(true, progress(300.0, isOffRoute = true, fromRouteM = 120.0), 40_000)
        assertEquals(before.copy(phase = GhostPhase.OFF_ROUTE), follower.status)
        follower.onSecond(true, null, 45_000)
        assertEquals(GhostPhase.OFF_ROUTE, follower.status?.phase)

        follower.onSecond(true, progress(310.0), 60_000)
        assertEquals(GhostPhase.RACING, follower.status?.phase)
        assertEquals(29_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
    }

    @Test
    fun `the result stays at the end, also on a second lap`() {
        val follower = follower()
        follower.onSecond(true, progress(0.0), 0)
        follower.onSecond(true, progress(1_000.0), 90_000)
        val result = assertNotNull(follower.status)
        assertEquals(GhostPhase.FINISHED, result.phase)
        assertEquals(-10_000.0, assertNotNull(result.deltaMs).toDouble(), 100.0)

        follower.onSecond(true, progress(20.0), 100_000)
        assertEquals(result, follower.status)
    }

    @Test
    fun `looking for the start begins the race again`() {
        val follower = follower()
        follower.onSecond(true, progress(80.0), 0)
        follower.onSecond(true, progress(0.0), 30_000)
        follower.onSecond(true, progress(100.0), 40_000)

        assertEquals(0.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
    }

    @Test
    fun `reaching the start over the end of a loop is no result`() {
        listOf(900.0, 700.0).forEach { joinedAt ->
            val follower = follower()
            follower.onSecond(true, progress(joinedAt), 0)
            follower.onSecond(true, progress(1_000.0), 30_000)
            follower.onSecond(true, progress(0.0), 31_000)
            assertEquals(0L, follower.status?.deltaMs)
            follower.onSecond(true, progress(100.0), 46_000)

            assertEquals(GhostPhase.RACING, follower.status?.phase)
            assertEquals(5_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
        }
    }

    @Test
    fun `going back for something keeps the time it took`() {
        val follower = follower()
        follower.onSecond(true, progress(100.0), 0)
        (110..500 step 10).forEach { follower.onSecond(true, progress(it.toDouble()), (it - 100) * 100L) }
        (490 downTo 50 step 10).forEach { follower.onSecond(true, progress(it.toDouble()), 40_000 + (500 - it) * 100L) }
        follower.onSecond(true, progress(200.0), 100_000)

        assertEquals(90_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
    }

    @Test
    fun `a ghost read after the start counts from where the rider began`() {
        val follower = GhostFollower()
        follower.onSecond(true, progress(0.0), 0)
        assertNull(follower.status)
        follower.attach(Ghost(4, 9, steady()))
        follower.onSecond(true, progress(100.0), 15_000)

        assertEquals(5_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
    }

    @Test
    fun `the race waits for the part the ghost rode`() {
        val late = assertNotNull(timeline((0..80).map { sample(it, 200.0 + it * 10.0) }))
        val follower = GhostFollower().apply { attach(Ghost(4, 9, late)) }
        follower.onSecond(true, progress(0.0), 0)
        follower.onSecond(true, progress(100.0), 50_000)
        assertEquals(GhostPhase.WAITING, follower.status?.phase)

        follower.onSecond(true, progress(200.5), 60_000)
        follower.onSecond(true, progress(300.5), 65_000)
        assertEquals(-5_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 100.0)
    }

    @Test
    fun `a recovered ride goes on from its own start`() {
        val own = assertNotNull(timeline((0..60).map { sample(it, it * 5.0) }))
        val follower = follower(own)
        assertEquals(30_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 200.0)

        // 100 m went by while the app was dead, with no time counted: the lag stays.
        follower.onSecond(true, progress(400.0), 60_000)
        assertEquals(30_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 200.0)
        follower.onSecond(true, progress(500.0), 70_000)
        assertEquals(30_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 200.0)
    }

    @Test
    fun `time measured after a recovery counts`() {
        val own = assertNotNull(timeline((0..60).map { sample(it, it * 5.0) }))

        // Back for a bottle just after the recovery: 300 -> 310 -> 290 -> 310 in 40 s.
        val back = follower(own)
        back.onSecond(true, progress(300.0), 60_000)
        back.onSecond(true, progress(290.0), 80_000)
        back.onSecond(true, progress(310.0), 100_000)
        assertEquals(69_000.0, assertNotNull(back.status?.deltaMs).toDouble(), 300.0)

        // Recovered on a detour: 300 s until the rider is back on the route, 100 m further.
        val detour = follower(own)
        detour.onSecond(true, progress(300.0, isOffRoute = true, fromRouteM = 200.0), 61_000)
        detour.onSecond(true, progress(400.0), 360_000)
        assertEquals(320_000.0, assertNotNull(detour.status?.deltaMs).toDouble(), 300.0)
    }

    @Test
    fun `a ride recovered after the end keeps its result`() {
        val follower = follower(own = steady(mps = 12.5))

        assertEquals(GhostPhase.FINISHED, follower.status?.phase)
        assertEquals(-20_000.0, assertNotNull(follower.status?.deltaMs).toDouble(), 200.0)
    }

    @Test
    fun `crossing the end while the app was dead finishes with the last lead`() {
        val follower = follower(own = assertNotNull(timeline((0..60).map { sample(it, it * 12.5) })))
        val lead = assertNotNull(follower.status?.deltaMs)

        follower.onSecond(true, progress(1_000.0), 62_000)

        assertEquals(GhostPhase.FINISHED, follower.status?.phase)
        assertEquals(lead, follower.status?.deltaMs)
    }

    @Test
    fun `joining the route past the end of the ghost is no race`() {
        val follower = follower()
        follower.onSecond(true, progress(1_000.0), 5_000)

        assertEquals(GhostPhase.WAITING, follower.status?.phase)
    }

    @Test
    fun `a paused ride changes nothing`() {
        val follower = follower()
        follower.onSecond(false, progress(300.0), 5_000)

        assertEquals(GhostPhase.WAITING, follower.status?.phase)
    }
}
