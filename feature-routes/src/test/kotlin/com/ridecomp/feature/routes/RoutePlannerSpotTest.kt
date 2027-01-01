package com.ridecomp.feature.routes

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.testing.testPlace
import com.ridecomp.feature.routes.viewmodel.RoutePlannerEffect
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import com.ridecomp.ui.map.PlannerCamera
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** "Buat rute" of a badge (T39.10b): the planner opens with the way to its place. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutePlannerSpotTest : RoutePlannerTestBase() {
    /** At the third point of the test road. */
    private val tugu = testPlace(SPOT, at(3).latDeg, at(3).lonDeg)

    private fun putCity() = cities.put(City("semarang", "Semarang", listOf(tugu)))

    /** Without rides the newest route tells where the rider is. */
    private suspend fun putStart() {
        val points = listOf(RoutePoint(at(0).latDeg, at(0).lonDeg, null, 0.0))
        routes.save(NewRoute("Loop", null, points, 0.0, 0.0, 0))
    }

    @Test
    fun `the way from the start to the place is there at once, and leaving it asks nothing`() = runTest(dispatcher) {
        putCity()
        putStart()
        val planner = viewModel(spotId = SPOT)
        planner.effects.test {
            advanceUntilIdle()
            assertEquals(listOf(at(0), at(3)), planner.state.points)
            assertEquals(PlannerCamera.Area(at(0), at(3)), planner.state.camera)
            assertFalse(planner.state.isStartMissing || planner.state.canUndo)
            assertTrue(planner.state.canStore)

            planner.onEvent(RoutePlannerUiEvent.Back)
            assertEquals(RoutePlannerEffect.Leave, awaitItem())
        }
    }

    @Test
    fun `without a start the first tap is one, the next goes behind the place`() = runTest(dispatcher) {
        putCity()
        val planner = viewModel(spotId = SPOT)
        advanceUntilIdle()
        assertTrue(planner.state.isStartMissing)
        assertEquals(PlannerCamera.Place(at(3)), planner.state.camera)

        planner.tap(1)
        assertFalse(planner.state.isStartMissing)
        planner.tap(5)
        assertEquals(listOf(at(1), at(3), at(5)), planner.state.points)

        // Undone, the start is missing again.
        planner.onEvent(RoutePlannerUiEvent.Undo)
        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertTrue(planner.state.isStartMissing)
    }

    @Test
    fun `after Android closed the app the edits are still there`() = runTest(dispatcher) {
        putCity()
        putStart()
        maps.delete("here")
        viewModel(spotId = SPOT).run {
            advanceUntilIdle()
            tap(5)
        }

        val planner = viewModel(spotId = SPOT)
        advanceUntilIdle()
        assertEquals(listOf(at(0), at(3), at(5)), planner.state.points)
        // The rider went on without the map, so it is not asked again.
        assertFalse(planner.state.isMapMissing)
        planner.onEvent(RoutePlannerUiEvent.Back)
        assertTrue(planner.state.isLeaving)
    }

    @Test
    fun `without the map of the city it asks to download`() = runTest(dispatcher) {
        putCity()
        maps.delete("here")
        val planner = viewModel(spotId = SPOT)
        advanceUntilIdle()
        assertTrue(planner.state.isMapMissing)

        maps.add("here", sizeBytes = 1)
        advanceUntilIdle()
        assertFalse(planner.state.isMapMissing)
    }

    @Test
    fun `the whole way is shown again once the question about the map is gone`() = runTest(dispatcher) {
        putCity()
        putStart()
        maps.delete("here")
        val planner = viewModel(spotId = SPOT)
        advanceUntilIdle()
        assertEquals(PlannerCamera.Area(at(0), at(3)), planner.state.camera)

        // The panel with the numbers is higher than the question and would cover the start.
        planner.onEvent(RoutePlannerUiEvent.UseStraightLines)
        assertEquals(PlannerCamera.Area(at(0), at(3), request = 1), planner.state.camera)
    }

    @Test
    fun `a map that was downloaded meanwhile shows the whole way again too`() = runTest(dispatcher) {
        putCity()
        putStart()
        maps.delete("here")
        val planner = viewModel(spotId = SPOT)
        advanceUntilIdle()

        maps.add("here", sizeBytes = 1)
        advanceUntilIdle()
        assertEquals(PlannerCamera.Area(at(0), at(3), request = 1), planner.state.camera)
    }

    @Test
    fun `a spot that left the list opens an empty planner`() = runTest(dispatcher) {
        val planner = viewModel(SavedStateHandle(), spotId = SPOT)
        advanceUntilIdle()

        assertTrue(planner.state.points.isEmpty() && !planner.state.isStartMissing)
        planner.tap(0)
        assertEquals(listOf(at(0)), planner.state.points)
    }

    private companion object {
        const val SPOT = "semarang.tugu"
    }
}
