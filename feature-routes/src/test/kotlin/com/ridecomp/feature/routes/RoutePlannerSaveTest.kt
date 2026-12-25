package com.ridecomp.feature.routes

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.feature.routes.viewmodel.RoutePlannerEffect
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** Saving, sharing and editing a drawn route (T31.5); the numbers are cases of PHASE-PLAN. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutePlannerSaveTest : RoutePlannerTestBase() {
    @Test
    fun `31 - save waits for the line, and a double tap saves once`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.effects.test {
            planner.tap(0, 1)
            planner.onEvent(RoutePlannerUiEvent.OpenSave)
            planner.onEvent(RoutePlannerUiEvent.Save("Too early"))
            assertFalse(planner.state.canStore)
            advanceUntilIdle()
            assertTrue(planner.state.canStore)

            repeat(2) { planner.onEvent(RoutePlannerUiEvent.Save("Sore")) }
            assertEquals(RoutePlannerEffect.Saved(1, isEdited = false), awaitItem())
            expectNoEvents()
        }
        assertEquals(listOf("Sore"), routes.observeAll().first().map { it.name })
    }

    @Test
    fun `34, 39 - a full disk keeps the route here, sharing does not save it`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1)
        planner.onEvent(RoutePlannerUiEvent.OpenSave)
        advanceUntilIdle()
        routes.isFailing = true
        planner.onEvent(RoutePlannerUiEvent.Save("Sore"))
        advanceUntilIdle()
        assertTrue(planner.state.isStoreFailed)
        assertEquals(2, planner.state.points.size)

        planner.onEvent(RoutePlannerUiEvent.Share("Sore"))
        advanceUntilIdle()
        assertFalse(planner.state.isStoreFailed)
        assertEquals(1, sharing.shared.size)
        assertTrue(planner.state.canStore && !planner.state.isStoring)
        assertEquals(emptyList(), routes.observeAll().first())
    }

    @Test
    fun `an unchanged line keeps its heights after the climb data was deleted`() = runTest(dispatcher) {
        terrain.heights = TerrainHeights { _, lon -> (lon - 0.5) * 10_000 }
        viewModel().apply {
            tap(0, 1)
            advanceUntilIdle()
            onEvent(RoutePlannerUiEvent.Save("Sore"))
            advanceUntilIdle()
        }
        val stored = routes.getPoints(1)
        assertTrue(stored.all { it.elevationM != null })
        terrain.heights = null

        val planner = viewModel(SavedStateHandle(), routeId = 1)
        advanceUntilIdle()
        planner.onEvent(RoutePlannerUiEvent.Save("Pagi"))
        advanceUntilIdle()
        assertEquals(listOf("Pagi"), routes.observeAll().first().map { it.name })
        val kept = routes.getPoints(1)
        assertEquals(stored.map { it.latDeg to it.lonDeg }, kept.map { it.latDeg to it.lonDeg })
        // Distances are added up again.
        stored.zip(kept).forEach { (old, new) -> assertEquals(old.elevationM ?: 0.0, new.elevationM ?: -1.0, 0.001) }

        // Another line has other heights.
        planner.tap(2)
        advanceUntilIdle()
        assertEquals(null, planner.state.profile?.ascentM)
    }

    @Test
    fun `35 - a saved route is edited in its place, its lines stay without the map`() = runTest(dispatcher) {
        viewModel().apply {
            tap(0, 1, 2)
            onEvent(RoutePlannerUiEvent.ToggleLoop)
            advanceUntilIdle()
            onEvent(RoutePlannerUiEvent.Save("Sore"))
            advanceUntilIdle()
        }
        maps.delete("here")
        // The first planner is still there and searches again.
        advanceUntilIdle()
        val readsBefore = roads.reads
        val planner = viewModel(SavedStateHandle(), routeId = 1)
        planner.effects.test {
            advanceUntilIdle()
            assertEquals("Sore", planner.state.editedName)
            assertEquals(listOf(at(0), at(1), at(2)), planner.state.points)
            assertTrue(planner.state.isLoop && planner.state.canStore)
            assertFalse(planner.state.isMapMissing)
            assertEquals(readsBefore, roads.reads)

            planner.onEvent(RoutePlannerUiEvent.Remove(1))
            planner.onEvent(RoutePlannerUiEvent.Back)
            assertTrue(planner.state.isLeaving)
            planner.onEvent(RoutePlannerUiEvent.Stay)
            advanceUntilIdle()
            planner.onEvent(RoutePlannerUiEvent.Save("Pagi"))
            assertEquals(RoutePlannerEffect.Saved(1, isEdited = true), awaitItem())
        }
        assertEquals(listOf("Pagi"), routes.observeAll().first().map { it.name })
        assertEquals(2, routes.getPlan(1)?.plan?.points?.size)
    }

    @Test
    fun `29, 30, 36 - an unchanged route closes at once, edits survive, another route does not open`() =
        runTest(dispatcher) {
            viewModel().apply {
                tap(0, 1)
                advanceUntilIdle()
                onEvent(RoutePlannerUiEvent.Save("Sore"))
                advanceUntilIdle()
            }
            val state = SavedStateHandle()
            viewModel(state, routeId = 1).effects.test {
                advanceUntilIdle()
                expectNoEvents()
            }
            val unchanged = viewModel(SavedStateHandle(), routeId = 1)
            unchanged.effects.test {
                advanceUntilIdle()
                unchanged.onEvent(RoutePlannerUiEvent.Back)
                assertEquals(RoutePlannerEffect.Leave, awaitItem())
            }
            viewModel(state, routeId = 1).apply {
                advanceUntilIdle()
                tap(3)
                onEvent(RoutePlannerUiEvent.OpenSave)
            }
            val back = viewModel(SavedStateHandle(state.keys().associateWith { state.get<Any>(it) }), routeId = 1)
            advanceUntilIdle()
            assertEquals(3, back.state.points.size)
            assertTrue(back.state.isSaveOpen)
            back.onEvent(RoutePlannerUiEvent.Back)
            assertFalse(back.state.isSaveOpen)

            viewModel(SavedStateHandle(), routeId = 99).effects.test {
                assertEquals(RoutePlannerEffect.Leave, awaitItem())
            }
        }
}
