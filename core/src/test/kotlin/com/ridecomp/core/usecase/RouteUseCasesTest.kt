package com.ridecomp.core.usecase

import com.ridecomp.core.engine.route.GpxError
import com.ridecomp.core.engine.route.GpxPoint
import com.ridecomp.core.engine.route.PolylineSimplifier
import com.ridecomp.core.engine.route.RouteBuilder
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.TurnDirection
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeGpxDocumentSource
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.util.Outcome
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class RouteUseCasesTest {
    private val repository = FakeRouteRepository()
    private val documents = FakeGpxDocumentSource()
    private val clock = FakeClock()

    /** ~1.11 km north per 0.01°, climbing 10 m then descending 3 m (below hysteresis) then +20 m. */
    private val gpx = """<gpx><trk><trkseg>
        <trkpt lat="0.00" lon="0"><ele>100</ele></trkpt>
        <trkpt lat="0.01" lon="0"><ele>110</ele></trkpt>
        <trkpt lat="0.02" lon="0"><ele>109</ele></trkpt>
        <trkpt lat="0.03" lon="0"><ele>130</ele></trkpt>
        </trkseg></trk></gpx>"""

    @Test
    fun `import builds distance and ascent and names the route from the file label`() = runTest {
        documents.documents["content://a"] = gpx
        documents.names["content://a"] = "Kaliurang.gpx"
        val import =
            ImportGpxUseCase(
                documents,
                repository,
                clock,
                TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
            )

        val id = assertNotNull((import("content://a", "Route") as? Outcome.Success)?.value)

        val route = assertNotNull(repository.observe(id).first())
        assertEquals("Kaliurang", route.name)
        assertEquals("Kaliurang.gpx", route.sourceLabel)
        assertTrue(abs(route.distanceM - 3_335.8) < 5.0, "distance ${route.distanceM}")
        assertEquals(30.0, route.ascentM)
        assertEquals(4, repository.getPoints(id).size)

        documents.documents["content://bad"] = "<!DOCTYPE x><gpx/>"
        assertEquals(Outcome.Failure(GpxError.DOCTYPE_NOT_ALLOWED), import("content://bad", "Route"))
        assertEquals(Outcome.Failure(GpxError.MALFORMED), import("content://missing", "Route"))
    }

    @Test
    fun `reverse, rename and delete`() = runTest {
        documents.documents["u"] = gpx
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val id =
            assertNotNull(
                (ImportGpxUseCase(documents, repository, clock, dispatchers)("u", "Route") as? Outcome.Success)?.value,
            )

        val reversedId = assertNotNull(ReverseRouteUseCase(repository, clock, dispatchers)(id, "Route (reverse)"))
        val reversed = repository.getPoints(reversedId)
        assertEquals(0.03, reversed.first().latDeg)
        assertEquals(0.0, reversed.first().cumDistanceM)
        assertEquals(repository.getPoints(id).last().cumDistanceM, reversed.last().cumDistanceM, 1e-6)
        // Reversed: 130 → 109 → 110 → 100; the 1 m rise is below the 2 m hysteresis.
        assertEquals(0.0, assertNotNull(repository.observe(reversedId).first()).ascentM)

        RenameRouteUseCase(repository)(id, "  Merapi  ")
        assertEquals("Merapi", repository.observe(id).first()?.name)
        DeleteRouteUseCase(repository)(id)
        assertEquals(listOf(reversedId), ObserveRoutesUseCase(repository)().first().map { it.id })
    }

    @Test
    fun `simplification keeps corners and drops points on a straight line`() {
        val straight = (0..100).map { RoutePoint(it * 0.0001, 0.0, null, it * 11.0) }
        assertEquals(2, PolylineSimplifier.simplify(straight).size)

        val corner = straight.take(50) + (1..50).map { RoutePoint(49 * 0.0001, it * 0.0001, null, 0.0) }
        val simplified = PolylineSimplifier.simplify(corner)
        assertEquals(3, simplified.size)
        assertEquals(corner[49], simplified[1])
        assertEquals(0.0, RouteBuilder.ascent(emptyList()))
    }

    @Test
    fun `routes saved without climbs and turns get them detected when read`() = runTest {
        // ~600 m north then ~600 m east in 0.0001° (~11 m) steps: one right turn, no elevation.
        val points =
            (0..54).map { GpxPoint(it * 0.0001, 0.0, null) } + (1..54).map { GpxPoint(0.0054, it * 0.0001, null) }
        val legacyId = repository.save(RouteBuilder.build(points, "Old", null, 0))
        val guidance =
            GetRouteGuidanceUseCase(repository, TestDispatcherProvider(StandardTestDispatcher(testScheduler)))

        val detected = guidance(legacyId)

        assertTrue(detected.climbs.isEmpty())
        assertEquals(TurnDirection.RIGHT, detected.turns.single().direction)
        // Stored detections are used as they are.
        val storedId = repository.save(
            RouteBuilder.build(points, "New", null, 0).withDetections(),
        )
        assertEquals(guidance(storedId), detected)
    }
}

class SaveRideAsRouteUseCaseTest {
    private val routes = FakeRouteRepository()
    private val activities = FakeActivityRepository()
    private val clock = FakeClock()

    private fun ride(id: Long, samples: List<RideSample>, totals: RideTotals = RideTotals()): Long {
        activities.put(
            Activity(
                id = id,
                uuid = "u$id",
                name = "  Gowes $id  ",
                status = ActivityStatus.FINISHED,
                startedAtMs = 0,
                endedAtMs = 1_000,
                totals = totals,
                lastCheckpointAtMs = 1_000,
            ),
        )
        activities.samples[id] = samples.toMutableList()
        return id
    }

    private fun TestScope.useCase() =
        SaveRideAsRouteUseCase(activities, routes, clock, TestDispatcherProvider(StandardTestDispatcher(testScheduler)))

    @Test
    fun `saves the ride's GPS points as a new route, trimmed name and the ride's own ascent`() = runTest {
        val id = ride(
            1,
            listOf(
                RideSample(timeMs = 0, latDeg = 0.0, lonDeg = 0.0, altitudeM = 100.0, distanceM = 0.0),
                RideSample(timeMs = 1_000, latDeg = 0.01, lonDeg = 0.0, altitudeM = 110.0, distanceM = 1_113.0),
            ),
            totals = RideTotals(distanceM = 1_113.0, ascentM = 12.0),
        )

        val routeId = assertNotNull(useCase()(id))

        val route = assertNotNull(routes.observe(routeId).first())
        assertEquals("Gowes 1", route.name)
        assertEquals(1, route.sourceRideId)
        assertEquals(1_113.0, route.distanceM)
        // The ride's recorded ascent (hysteresis already applied while recording), not recomputed here.
        assertEquals(12.0, route.ascentM)
        assertEquals(2, routes.getPoints(routeId).size)
    }

    @Test
    fun `distance is counted from the first gps fix, not from ride start`() = runTest {
        // The GPS fix arrives late: the first 300 m were already recorded (e.g. from a wheel sensor).
        val id = ride(
            5,
            listOf(
                RideSample(timeMs = 0, latDeg = 0.0, lonDeg = 0.0, distanceM = 300.0),
                RideSample(timeMs = 1_000, latDeg = 0.01, lonDeg = 0.0, distanceM = 1_413.0),
            ),
        )

        val routeId = assertNotNull(useCase()(id))

        val route = assertNotNull(routes.observe(routeId).first())
        assertEquals(1_113.0, route.distanceM)
        assertEquals(0.0, routes.getPoints(routeId).first().cumDistanceM)
    }

    @Test
    fun `skips samples without a GPS fix`() = runTest {
        val id = ride(
            2,
            listOf(
                RideSample(timeMs = 0, latDeg = 0.0, lonDeg = 0.0, distanceM = 0.0),
                RideSample(timeMs = 1_000, latDeg = null, lonDeg = null, distanceM = 50.0),
                RideSample(timeMs = 2_000, latDeg = 0.01, lonDeg = 0.0, distanceM = 1_113.0),
            ),
        )

        val routeId = assertNotNull(useCase()(id))

        assertEquals(2, routes.getPoints(routeId).size)
    }

    @Test
    fun `a ride without GPS cannot be saved as a route`() = runTest {
        val id = ride(3, listOf(RideSample(timeMs = 0, latDeg = null, lonDeg = null, distanceM = 0.0)))

        assertNull(useCase()(id))
        assertEquals(emptyList(), routes.observeAll().first())
    }

    @Test
    fun `an unknown ride cannot be saved as a route`() = runTest {
        assertNull(useCase()(404))
    }

    @Test
    fun `tapping again replaces the route previously derived from the same ride`() = runTest {
        val id = ride(
            4,
            listOf(
                RideSample(timeMs = 0, latDeg = 0.0, lonDeg = 0.0, distanceM = 0.0),
                RideSample(timeMs = 1_000, latDeg = 0.01, lonDeg = 0.0, distanceM = 1_113.0),
            ),
        )

        assertNotNull(useCase()(id))
        val secondId = assertNotNull(useCase()(id))

        assertEquals(listOf(secondId), routes.observeAll().first().map { it.id })
    }
}
