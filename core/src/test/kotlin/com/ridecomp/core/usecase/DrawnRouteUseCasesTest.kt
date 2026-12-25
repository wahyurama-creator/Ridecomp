package com.ridecomp.core.usecase

import com.ridecomp.core.engine.elevation.RouteProfile
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.DrawnRoute
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.PlannedRoute
import com.ridecomp.core.engine.planner.RouteLeg
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.SavedLeg
import com.ridecomp.core.engine.planner.legsIn
import com.ridecomp.core.engine.route.GpxParser
import com.ridecomp.core.engine.route.ParsedGpx
import com.ridecomp.core.engine.route.RouteBuilder
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeExportFileStore
import com.ridecomp.core.testing.FakeExportedFileHandler
import com.ridecomp.core.testing.FakeRouteRepository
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
    fun `heights are kept between far bends too, and the climb is that of the chart`() = runTest {
        val id = assertNotNull(save()(drawn, "Bukit", replacedId = null))
        val saved = routes.getPoints(id)

        assertTrue(saved.all { it.elevationM != null })
        assertTrue(saved.zipWithNext().all { (a, b) -> b.cumDistanceM - a.cumDistanceM in 0.5..25.0 })
        assertEquals(1, routes.getClimbs(id).size)
        assertEquals(drawn.ascentM, routes.observe(id).first()?.ascentM)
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

    private companion object {
        const val M_PER_DEG = 111_195.0
    }
}
