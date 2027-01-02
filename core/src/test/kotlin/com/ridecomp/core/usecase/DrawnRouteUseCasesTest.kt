package com.ridecomp.core.usecase

import com.ridecomp.core.engine.elevation.RouteProfile
import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.DrawnRoute
import com.ridecomp.core.engine.planner.LegChoice
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.PlannedRoute
import com.ridecomp.core.engine.planner.RouteLeg
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.SavedLeg
import com.ridecomp.core.engine.planner.SavedPlan
import com.ridecomp.core.engine.planner.legsIn
import com.ridecomp.core.engine.route.GpxParser
import com.ridecomp.core.engine.route.ParsedGpx
import com.ridecomp.core.engine.route.RouteBuilder
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeExportFileStore
import com.ridecomp.core.testing.FakeExportedFileHandler
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.util.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class DrawnRouteUseCasesTest {
    private val routes = FakeRouteRepository()

    /** The tap was beside the road; a bend after 500 m, then 1 km straight back to the start. */
    private val start = TrailPoint(0.0, 0.0)
    private val bend = TrailPoint(0.0, 0.0045)
    private val end = TrailPoint(0.0045, 0.0045)
    private val plan =
        RoutePlan(listOf(PlanPoint(TrailPoint(0.0001, 0.0)), PlanPoint(TrailPoint(0.0045, 0.0046), 200.0)), true)
    private val planned = PlannedRoute(
        places = listOf(start, end),
        legs = listOf(
            RouteLeg(listOf(start, bend, end), 1_000.0, LegKind.ROAD),
            RouteLeg(listOf(end, start), 707.0, LegKind.NO_WAY),
        ),
    )
    private val drawn =
        DrawnRoute.of(plan, planned, RouteProfile.of(planned.line()) { lat, lon -> (lat + lon) * M_PER_DEG / 20 })

    private fun TestScope.save() = SaveDrawnRouteUseCase(
        routes,
        FakeClock(),
        TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
        RecordingLogger(),
    )

    @Test
    fun `35 - a saved route opens with the same points and lines, and is replaced`() = runTest {
        val id = assertNotNull(save()(drawn, "  Sore ", replacedId = null))
        val opened = assertNotNull(GetEditableRouteUseCase(routes)(id))

        assertEquals("Sore", opened.name)
        // On the road, where the taps landed.
        assertEquals(listOf(PlanPoint(start), PlanPoint(end, 200.0)), opened.plan.points)
        assertTrue(opened.plan.isLoop)
        assertEquals(listOf(LegKind.ROAD, LegKind.NO_WAY), opened.legs.map { it.kind })
        assertTrue(bend in opened.legs[0].points)
        assertEquals(listOf(end, start), opened.legs[1].points.let { listOf(it.first(), it.last()) })
        assertEquals(planned.legs.map { it?.points?.first() }, opened.legs.map { it.points.first() })

        // Saving it again adds nothing.
        val line = PlannedRoute(opened.plan.points.map { it.tap }, opened.legs)
        val again = DrawnRoute.of(opened.plan, line, RouteProfile.of(line.line()) { _, _ -> 5.0 })
        assertEquals(drawn.points.size, again.points.size)
        assertEquals(id, save()(again, "Pagi", replacedId = id))
        assertEquals(listOf("Pagi"), routes.observeAll().first().map { it.name })
    }

    @Test
    fun `T41_7 - the way the rider chose is saved with its leg`() = runTest {
        val route = PlannedRoute(
            places = listOf(start, end),
            legs = listOf(
                RouteLeg(listOf(start, bend, end), 1_000.0, LegKind.DIRECT, walkedM = 300.0),
                RouteLeg(listOf(end, start), 707.0, LegKind.CHOSEN),
            ),
        )
        val chosen = plan.choose(0, LegChoice.DIRECT).choose(1, LegChoice.STRAIGHT)
        val id = assertNotNull(save()(DrawnRoute.of(chosen, route, profile = null), "Sore", replacedId = null))
        val opened = assertNotNull(GetEditableRouteUseCase(routes)(id))

        assertEquals(listOf(LegChoice.DIRECT, LegChoice.STRAIGHT), opened.plan.points.map { it.onward })
        assertEquals(route.legs.map { it?.copy(distanceM = 0.0) }, opened.legs.map { it.copy(distanceM = 0.0) })

        // A damaged backup: nobody walks farther than the leg is long, the riding time would be below zero.
        val points = routes.getPoints(id)
        val broken =
            SavedPlan(
                chosen,
                listOf(SavedLeg(LegKind.DIRECT, points.lastIndex - 1, 9e9), SavedLeg(LegKind.CHOSEN, points.lastIndex)),
            )
        val leg = assertNotNull(broken.legsIn(points)).first()
        assertEquals(leg.distanceM, leg.walkedM)
    }

    @Test
    fun `heights are kept between far bends too, and the climb is that of the chart`() = runTest {
        val id = assertNotNull(save()(drawn, "Bukit", replacedId = null))
        val saved = routes.getPoints(id)

        assertTrue(saved.all { it.elevationM != null })
        assertTrue(saved.zipWithNext().all { (a, b) -> b.cumDistanceM - a.cumDistanceM in 0.5..25.0 })
        assertEquals(1, routes.getClimbs(id).size)
        assertEquals(drawn.ascentM, routes.observe(id).first()?.ascentM)
    }

    @Test
    fun `T10_25 - a route drawn without climb data gets its heights once the data is there`() = runTest {
        val id = assertNotNull(save()(DrawnRoute.of(plan, planned, profile = null), "Bukit", replacedId = null))
        val terrain = FakeTerrainSource()
        val fill = FillRouteHeightsUseCase(
            routes,
            GetRouteProfileUseCase(terrain, FakeElevationPackRepository(), RecordingLogger()),
            TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
            RecordingLogger(),
        )
        assertFalse(fill(id))
        assertTrue(routes.getPoints(id).all { it.elevationM == null })

        // Renamed while the heights are read: the new name stays, the heights come the next time.
        terrain.heights = TerrainHeights { lat, lon ->
            routes.renameNow(id, "Tanjakan")
            (lat + lon) * M_PER_DEG / 20
        }
        assertFalse(fill(id))
        assertEquals("Tanjakan", routes.observe(id).first()?.name)

        assertTrue(fill(id))
        assertEquals(drawn.points, routes.getPoints(id))
        assertEquals(drawn.ascentM, routes.observe(id).first()?.ascentM)
        assertEquals("Tanjakan", routes.observe(id).first()?.name)
        assertEquals(1, routes.getClimbs(id).size)
        assertEquals(drawn.saved.legs, routes.getPlan(id)?.legs)
        assertEquals(listOf(id), routes.sameLineIds)

        // Known now: not read again. A route from a file has no plan and stays as it is.
        assertFalse(fill(id))
        assertFalse(fill(routes.save(RouteBuilder.build(emptyList(), "GPX", "a.gpx", 0))))
    }

    @Test
    fun `34 - a full disk is a failure, not a crash`() = runTest {
        routes.isFailing = true
        assertNull(save()(drawn, "Sore", replacedId = null))
    }

    @Test
    fun `36 - other routes and damaged plans do not open`() = runTest {
        val id = routes.save(RouteBuilder.build(emptyList(), "GPX", "a.gpx", 0))
        assertNull(GetEditableRouteUseCase(routes)(id))
        assertNull(GetEditableRouteUseCase(routes)(99))

        val saved = drawn.saved
        listOf(
            saved.copy(legs = saved.legs.dropLast(1)),
            saved.copy(legs = saved.legs.reversed()),
            saved.copy(legs = listOf(SavedLeg(LegKind.ROAD, -1), saved.legs[1])),
            saved.copy(legs = saved.legs.map { it.copy(endIndex = it.endIndex + 1) }),
            saved.copy(plan = RoutePlan()),
        ).forEach { assertNull(it.legsIn(drawn.points), "$it") }
    }

    @Test
    fun `33, 39 - the shared GPX comes back with the same name and distance`() = runTest {
        val store = FakeExportFileStore()
        val handler = FakeExportedFileHandler()
        val share = ShareDrawnRouteUseCase(store, handler, RecordingLogger())

        assertTrue(share(drawn, "Naik <Bukit> & turun"))
        val file = store.files.getValue(handler.shared.single().fileName)
        val gpx = assertIs<Outcome.Success<ParsedGpx>>(
            GpxParser.parse(file.inputStream()),
        ).value
        assertEquals("Naik <Bukit> & turun", gpx.name)
        val route = RouteBuilder.build(gpx.points, "x", null, 0)
        assertEquals(drawn.distanceM, route.distanceM, 1.0)
        assertEquals(drawn.points.size, route.points.size)

        store.isFailing = true
        assertFalse(share(drawn, "x"))
    }

    @Test
    fun `a saved route is written to the picked file under its new name`() = runTest {
        val store = FakeExportFileStore()
        val handler = FakeExportedFileHandler()
        val saveGpx = SaveRouteGpxUseCase(routes, store, handler, RecordingLogger())
        val id = assertNotNull(save()(drawn, "Sore", replacedId = null))
        routes.rename(id, "Pagi 3/4 & pulang")

        assertTrue(saveGpx(id, "content://picked"))
        val (file, destination) = handler.copied.single()
        assertEquals("content://picked", destination)
        val gpx = assertIs<Outcome.Success<ParsedGpx>>(
            GpxParser.parse(store.files.getValue(file.fileName).inputStream()),
        ).value
        assertEquals("Pagi 3/4 & pulang", gpx.name)
        assertEquals(drawn.points.size, gpx.points.size)
        drawn.points.zip(gpx.points).forEach { (kept, read) ->
            assertEquals(kept.latDeg, read.latDeg, 1e-6)
            assertEquals(kept.lonDeg, read.lonDeg, 1e-6)
            assertEquals(assertNotNull(kept.elevationM), assertNotNull(read.elevationM), 0.1)
        }
    }

    @Test
    fun `a GPX that cannot be saved says so`() = runTest {
        val store = FakeExportFileStore()
        val handler = FakeExportedFileHandler()
        val saveGpx = SaveRouteGpxUseCase(routes, store, handler, RecordingLogger())
        val id = assertNotNull(save()(drawn, "Sore", replacedId = null))

        assertFalse(saveGpx(99, "content://picked"))
        handler.isCopyFailing = true
        assertFalse(saveGpx(id, "content://picked"))
        handler.isCopyFailing = false
        store.isFailing = true
        assertFalse(saveGpx(id, "content://picked"))
        assertTrue(handler.copied.isEmpty())
    }

    private companion object {
        const val M_PER_DEG = 111_195.0
    }
}
