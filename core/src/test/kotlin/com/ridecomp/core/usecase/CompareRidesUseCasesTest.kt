package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.segments.Segment
import com.ridecomp.core.engine.segments.SegmentMatch
import com.ridecomp.core.engine.segments.SegmentSource
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.SegmentEffort
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSegmentRepository
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

private const val METER_IN_LAT_DEG = 1.0 / 111_320.0
private const val ROUTE_M = 2_500.0
private const val KM = 1_000.0

/** T29.2: two rides over the same route next to each other. */
class CompareRidesUseCasesTest {
    private val activities = FakeActivityRepository()
    private val routes = FakeRouteRepository()
    private val segments = FakeSegmentRepository(activities)
    private val loadTimeline = LoadRouteTimelineUseCase(activities)
    private val getComparable =
        GetComparableRidesUseCase(activities, routes, GetGhostCandidatesUseCase(routes, activities, loadTimeline))
    private val compare = CompareRidesUseCase(activities, routes, segments, loadTimeline)

    private suspend fun saveRoute(): Long {
        val points = (0..25).map { RoutePoint(-7.0 + it * 100 * METER_IN_LAT_DEG, 110.0, null, it * 100.0) }
        return routes.save(NewRoute("Loop", null, points, ROUTE_M, ascentM = 0.0, createdAtMs = 0))
    }

    /** North over the route from [fromM] to [toM], each second [mps] at that place. */
    private suspend fun ride(
        routeId: Long?,
        heartRateBpm: Int? = null,
        fromM: Double = 0.0,
        toM: Double = ROUTE_M,
        mps: (Double) -> Double,
    ): Long {
        val id = activities.create(NewActivity("u", "Ride", startedAtMs = 0, routeId = routeId))
        val along = generateSequence(fromM) { it + mps(it) }.takeWhile { it <= toM }.toList()
        val samples = along.mapIndexed { second, northM ->
            RideSample(
                timeMs = second * 1_000L,
                latDeg = -7.0 + northM * METER_IN_LAT_DEG,
                lonDeg = 110.0,
                gpsAccuracyM = 5.0,
                heartRateBpm = heartRateBpm,
            )
        }
        activities.appendSamples(id, samples)
        val seconds = along.size - 1L
        val totals = RideTotals(elapsedS = seconds, movingS = seconds, distanceM = toM - fromM)
        activities.finish(id, "Ride", totals, endedAtMs = seconds * 1_000)
        return id
    }

    private fun pass(segmentId: Long, activityId: Long, startMs: Long, elapsedS: Double) =
        SegmentEffort(segmentId, activityId, SegmentMatch(startMs, startMs + 1, elapsedS, 9.0, 150, null), isPr = false)

    @Test
    fun `a ride is compared with the others that rode the whole route`() = runTest {
        val route = saveRoute()
        val slow = ride(route) { 8.0 }
        assertEquals(emptyList(), assertNotNull(getComparable(slow)).others)

        val fast = ride(route) { 10.0 }
        val short = ride(route, toM = 1_000.0) { 10.0 }
        val free = ride(routeId = null) { 10.0 }

        val rides = assertNotNull(getComparable(slow))
        assertEquals("Loop", rides.route.name)
        assertEquals(slow, rides.ride.activity.id)
        assertEquals(listOf(fast), rides.others.map { it.activity.id })
        assertEquals(fast, rides.fastestId)
        listOf(short, free, 99L).forEach { assertNull(getComparable(it)) }
    }

    @Test
    fun `totals, splits and the difference along the route`() = runTest {
        val route = saveRoute()
        // Faster over the first kilometer, slower after it.
        val own = ride(route, heartRateBpm = 150) { if (it < KM) 10.0 else 5.0 }
        val other = ride(route) { 8.0 }

        val result = assertNotNull(compare(own, other, KM))

        assertEquals(400_000.0, result.own.timeMs.toDouble(), 3_000.0)
        assertEquals(312_500.0, result.other.timeMs.toDouble(), 3_000.0)
        assertEquals(150, result.own.heartRateBpm)
        assertNull(result.other.heartRateBpm)
        assertEquals(listOf(100L, 200L, 250L), result.splits.map { (it.endM / 10).roundToLong() })
        assertEquals(10.0, assertNotNull(result.splits[0].own.speedMps), 0.1)
        assertEquals(5.0, assertNotNull(result.splits[1].own.speedMps), 0.1)
        assertEquals(result.own.timeMs, result.splits.sumOf { it.own.timeMs })
        assertEquals(0L, result.deltas.first().deltaMs)
        assertEquals(-25_000.0, result.deltas.minOf { it.deltaMs }.toDouble(), 1_500.0)
        assertEquals(result.own.timeMs - result.other.timeMs, result.deltas.last().deltaMs)
    }

    @Test
    fun `only the stretch both rode counts and a short rest joins the split next to it`() = runTest {
        val route = saveRoute()
        val own = ride(route, fromM = 980.0) { 10.0 }
        val other = ride(route, toM = 2_030.0) { 10.0 }

        val result = assertNotNull(compare(own, other, KM))

        assertEquals(1, result.splits.size)
        assertEquals(105_000.0, result.own.timeMs.toDouble(), 2_000.0)
        assertEquals(0.0, result.deltas.last().deltaMs.toDouble(), 1_500.0)
    }

    @Test
    fun `personal segments both passed, each with its fastest pass`() = runTest {
        val route = saveRoute()
        val own = ride(route) { 10.0 }
        val other = ride(route) { 8.0 }
        val (climb, sprint) = listOf("Climb", "Sprint").map {
            segments.create(Segment(0, it, 500.0, 0.0, 0.0, emptyList(), MapBounds(0.0, 0.0, 0.0, 0.0), SOURCE, 0))
        }
        segments.replaceForActivity(own, listOf(pass(climb, own, 0, 60.0), pass(climb, own, 9, 55.5)))
        segments.replaceForActivity(other, listOf(pass(climb, other, 0, 58.0), pass(sprint, other, 9, 20.0)))

        val compared = assertNotNull(compare(own, other, KM)).segments.single()

        assertEquals("Climb", compared.name)
        assertEquals(55_500L, compared.own.timeMs)
        assertEquals(58_000L, compared.other.timeMs)
    }

    @Test
    fun `a stop inside a segment does not count, but the seconds an auto-resume was late do`() = runTest {
        val route = saveRoute()
        val other = ride(route) { 10.0 }
        // 100 s ridden, 90 s stopped, 100 s ridden; the resume came 3 s after setting off.
        val own = ride(route) { 10.0 }
        activities.finish(own, "Ride", RideTotals(elapsedS = 290, movingS = 200), endedAtMs = 290_000)
        activities.appendEvents(
            own,
            listOf(RideEvent(100_000, RideEventType.AUTO_PAUSE), RideEvent(193_000, RideEventType.AUTO_RESUME)),
        )
        val id = segments.create(
            Segment(0, "Climb", 500.0, 0.0, 0.0, emptyList(), MapBounds(0.0, 0.0, 0.0, 0.0), SOURCE, 0),
        )
        val match = SegmentMatch(80_000, 220_000, 140.0, avgSpeedMps = 500 / 140.0, 150, null)
        segments.replaceForActivity(own, listOf(SegmentEffort(id, own, match, isPr = false)))
        segments.replaceForActivity(other, listOf(pass(id, other, 0, 50.0)))

        val compared = assertNotNull(compare(own, other, KM)).segments.single()

        assertEquals(50_000L, compared.own.timeMs)
        assertEquals(10.0, assertNotNull(compared.own.speedMps), 0.01)
        assertEquals(50_000L, compared.other.timeMs)
    }

    @Test
    fun `rides on different routes or a deleted ride cannot be compared`() = runTest {
        val own = ride(saveRoute()) { 10.0 }
        val elsewhere = ride(saveRoute()) { 10.0 }

        assertNull(compare(own, elsewhere, KM))
        assertNull(compare(own, 99L, KM))
    }

    private companion object {
        val SOURCE = SegmentSource.entries.first()
    }
}
