package com.ridecomp.feature.routes

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.engine.planner.LegFinder
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.RoutePlanner
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRoadTileSource
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.FindPositionUseCase
import com.ridecomp.core.usecase.GetPlannerStartUseCase
import com.ridecomp.core.usecase.GetRouteProfileUseCase
import com.ridecomp.core.usecase.GetUsualSpeedUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.feature.routes.viewmodel.PlannerNotice
import com.ridecomp.feature.routes.viewmodel.PlannerPanel
import com.ridecomp.feature.routes.viewmodel.RoutePlannerEffect
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUseCases
import com.ridecomp.feature.routes.viewmodel.RoutePlannerViewModel
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.PlannerCamera
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** Without roads every leg is straight, the search itself is tested in :core. The numbers are cases of PHASE-PLAN. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutePlannerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val maps = FakeOfflineMapRepository().apply { add("here", sizeBytes = 1) }
    private val roads = FakeRoadTileSource()
    private val location = FakeLocationSource()
    private val settings = FakeSettingsRepository()
    private val saved = SavedStateHandle()
    private val rides = FakeRideController()
    private val terrain = FakeTerrainSource()
    private val packs = FakeElevationPackRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(savedState: SavedStateHandle = saved) = RoutePlannerViewModel(
        planner = RoutePlanner(LegFinder(roads, TestDispatcherProvider(dispatcher))),
        useCases = RoutePlannerUseCases(
            GetPlannerStartUseCase(FakeActivityRepository(), FakeRouteRepository(), maps),
            FindPositionUseCase(location),
            ObserveOfflineMapsUseCase(maps),
            ObserveMapTilesUseCase(FakeNetworkStatusSource(), settings, maps),
            ObserveRideSettingsUseCase(settings),
            ObserveLiveRideUseCase(rides),
            GetRouteProfileUseCase(terrain, packs, RecordingLogger()),
            GetUsualSpeedUseCase(FakeActivityRepository()),
        ),
        savedState = savedState,
    )

    private fun at(index: Int) = MapPoint(0.5, 0.5 + index * STEP_DEG)

    private fun RoutePlannerViewModel.tap(vararg indexes: Int) =
        indexes.forEach { onEvent(RoutePlannerUiEvent.Tap(at(it), RADIUS_M)) }

    private val RoutePlannerViewModel.state get() = uiState.value

    @Test
    fun `7 - fast taps show at once, the lines follow`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1, 2)

        assertEquals(listOf(at(0), at(1), at(2)), planner.state.points)
        assertNull(planner.state.distanceM)
        assertNull(planner.state.straight)

        advanceUntilIdle()
        assertEquals(2 * STEP_M, planner.state.distanceM ?: 0.0, 3.0)
        assertEquals(listOf(0.0, STEP_M, 2 * STEP_M), planner.state.distancesM.map { it?.let(Math::round)?.toDouble() })
        assertEquals(LegKind.NO_MAP, planner.state.straight?.kind)
        assertEquals(listOf(2, 3), planner.state.straight?.let { listOf(it.fromNumber, it.toNumber) })
    }

    @Test
    fun `6 - a tap on a point chooses it instead of adding one`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1, 1)

        assertEquals(2, planner.state.points.size)
        assertEquals(PlannerPanel.Point(1), planner.state.panel)
        // Beside it only lets it go.
        planner.tap(5)
        assertEquals(PlannerPanel.Summary, planner.state.panel)
        assertEquals(2, planner.state.points.size)
    }

    @Test
    fun `10, 20 - a point is deleted, and undo brings it back`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1, 2)
        planner.onEvent(RoutePlannerUiEvent.Select(1))
        planner.onEvent(RoutePlannerUiEvent.Remove(1))

        assertEquals(listOf(at(0), at(2)), planner.state.points)
        assertEquals(PlannerPanel.Summary, planner.state.panel)
        assertEquals(PlannerNotice.Removed(2), planner.state.notice)

        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertEquals(3, planner.state.points.size)
        assertNull(planner.state.notice)
    }

    @Test
    fun `15 - a tap on the line asks first, then the new point can be dragged`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 2)
        advanceUntilIdle()
        planner.tap(1)

        assertEquals(2, planner.state.points.size)
        assertEquals(1, assertIs<PlannerPanel.Insert>(planner.state.panel).index)
        planner.onEvent(RoutePlannerUiEvent.Insert)
        assertEquals(3, planner.state.points.size)
        assertEquals(PlannerPanel.Point(1), planner.state.panel)

        val to = MapPoint(0.51, 0.51)
        planner.onEvent(RoutePlannerUiEvent.Move(1, to, RADIUS_M))
        assertEquals(to, planner.state.points[1])
        assertEquals(PlannerPanel.Point(1), planner.state.panel)
    }

    @Test
    fun `8 - point 101 is refused and said so`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(*IntArray(101) { it })

        assertEquals(100, planner.state.points.size)
        assertEquals(PlannerNotice.Full, planner.state.notice)
    }

    @Test
    fun `12, 21 - after deleting everything the panel closes, undo brings all back`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1)
        planner.onEvent(RoutePlannerUiEvent.ShowPoints)
        planner.onEvent(RoutePlannerUiEvent.Remove(0))
        assertEquals(PlannerPanel.Points, planner.state.panel)
        planner.onEvent(RoutePlannerUiEvent.Clear)

        assertEquals(PlannerPanel.Summary, planner.state.panel)
        assertEquals(0.0, planner.state.distanceM)
        planner.onEvent(RoutePlannerUiEvent.Undo)
        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertEquals(2, planner.state.points.size)
        // A point that is gone after an undo is not chosen any more.
        planner.onEvent(RoutePlannerUiEvent.Select(1))
        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertEquals(PlannerPanel.Summary, planner.state.panel)
    }

    @Test
    fun `17 - back to the start and open again`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1)
        planner.onEvent(RoutePlannerUiEvent.ToggleLoop)
        advanceUntilIdle()

        assertTrue(planner.state.isLoop)
        assertEquals(2, planner.state.lines.size)
        assertEquals(2 * STEP_M, planner.state.distanceM ?: 0.0, 3.0)
        assertEquals(1, planner.state.straight?.toNumber)
        planner.onEvent(RoutePlannerUiEvent.ToggleLoop)
        assertFalse(planner.state.isLoop)
    }

    @Test
    fun `22 - without a map it asks to download, afterwards the lines are searched again`() = runTest(dispatcher) {
        maps.delete("here")
        val planner = viewModel()
        advanceUntilIdle()
        assertTrue(planner.state.isMapMissing)
        assertEquals(PlannerCamera.Country, planner.state.camera)

        planner.onEvent(RoutePlannerUiEvent.UseStraightLines)
        assertFalse(planner.state.isMapMissing)
        planner.tap(0, 1)
        advanceUntilIdle()
        val before = roads.reads
        maps.add("here", sizeBytes = 1)
        advanceUntilIdle()
        assertTrue(roads.reads > before)
        assertFalse(planner.state.isMapMissing)
    }

    @Test
    fun `29 - back closes the panel, then asks, then leaves`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.effects.test {
            planner.tap(0)
            planner.onEvent(RoutePlannerUiEvent.Select(0))
            planner.onEvent(RoutePlannerUiEvent.Back)
            assertEquals(PlannerPanel.Summary, planner.state.panel)
            assertFalse(planner.state.isLeaving)

            planner.onEvent(RoutePlannerUiEvent.Back)
            assertTrue(planner.state.isLeaving)
            planner.onEvent(RoutePlannerUiEvent.Stay)
            assertFalse(planner.state.isLeaving)
            expectNoEvents()

            planner.onEvent(RoutePlannerUiEvent.Undo)
            planner.onEvent(RoutePlannerUiEvent.Back)
            assertEquals(RoutePlannerEffect.Leave, awaitItem())
        }
    }

    @Test
    fun `30 - the points are back after Android closed the app`() = runTest(dispatcher) {
        viewModel().apply {
            tap(0, 1, 2)
            onEvent(RoutePlannerUiEvent.ToggleLoop)
        }
        val planner = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        advanceUntilIdle()

        assertEquals(listOf(at(0), at(1), at(2)), planner.state.points)
        assertTrue(planner.state.isLoop)
        assertFalse(planner.state.canUndo)
        assertEquals(PlannerCamera.Place(at(0)), planner.state.camera)
    }

    @Test
    fun `41, 42 - GPS runs only after the button, until a fix or leaving the screen`() = runTest(dispatcher) {
        val planner = viewModel()
        advanceUntilIdle()
        assertIs<PlannerCamera.Area>(planner.state.camera)
        assertEquals(0, location.activeCollectors)

        planner.onEvent(RoutePlannerUiEvent.Locate)
        runCurrent()
        assertEquals(1, location.activeCollectors)
        planner.onEvent(RoutePlannerUiEvent.StopLocating)
        runCurrent()
        assertEquals(0, location.activeCollectors)
        assertFalse(planner.state.isLocating)

        repeat(2) { time ->
            planner.onEvent(RoutePlannerUiEvent.Locate)
            runCurrent()
            location.fixesFlow.tryEmit(fix(accuracyM = 200.0))
            location.fixesFlow.tryEmit(fix(accuracyM = 5.0))
            runCurrent()
            assertEquals(PlannerCamera.Place(MapPoint(0.4, 0.4), time + 1), planner.state.camera)
            assertEquals(0, location.activeCollectors)
        }

        planner.onEvent(RoutePlannerUiEvent.Locate)
        advanceTimeBy(31_000)
        assertEquals(PlannerNotice.NoPosition, planner.state.notice)
        assertEquals(0, location.activeCollectors)
    }

    @Test
    fun `43 - without permission or GPS a route can still be made`() = runTest(dispatcher) {
        val planner = viewModel()
        location.isGpsEnabledValue = false
        planner.onEvent(RoutePlannerUiEvent.Locate)
        runCurrent()
        assertEquals(PlannerNotice.GpsOff, planner.state.notice)

        location.isPermissionGrantedValue = false
        planner.onEvent(RoutePlannerUiEvent.Locate)
        runCurrent()
        assertEquals(PlannerNotice.NoPermission, planner.state.notice)
        planner.tap(0)
        assertEquals(1, planner.state.points.size)
    }

    @Test
    fun `19, 20 - the panel closes when the number becomes another point`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1, 2)
        planner.onEvent(RoutePlannerUiEvent.Select(0))
        planner.onEvent(RoutePlannerUiEvent.Reverse)
        assertEquals(PlannerPanel.Summary, planner.state.panel)

        // A moved point is still the same one.
        planner.onEvent(RoutePlannerUiEvent.Select(1))
        planner.onEvent(RoutePlannerUiEvent.Move(1, at(5), RADIUS_M))
        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertEquals(PlannerPanel.Point(1), planner.state.panel)
        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertEquals(PlannerPanel.Point(1), planner.state.panel)

        planner.onEvent(RoutePlannerUiEvent.Select(0))
        planner.onEvent(RoutePlannerUiEvent.Undo)
        assertEquals(PlannerPanel.Point(0), planner.state.panel)
    }

    @Test
    fun `38 - a ride started elsewhere stops GPS and hides the map, the points stay`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 1)
        planner.onEvent(RoutePlannerUiEvent.Locate)
        runCurrent()
        rides.activityId.value = 1L
        runCurrent()
        assertTrue(planner.state.isRiding)
        assertEquals(0, location.activeCollectors)

        rides.activityId.value = null
        runCurrent()
        assertFalse(planner.state.isRiding)
        assertEquals(2, planner.state.points.size)
    }

    @Test
    fun `25 - the hills appear once climb data is downloaded, and follow every edit`() = runTest(dispatcher) {
        val planner = viewModel()
        planner.tap(0, 2)
        advanceUntilIdle()
        assertNull(planner.state.profile?.ascentM)
        assertFalse(planner.state.isMeasuring)

        terrain.heights = TerrainHeights { _, lon -> (lon - 0.5) * 10_000 }
        packs.add("here", sizeBytes = 1)
        advanceUntilIdle()
        assertEquals(100.0, planner.state.profile?.ascentM ?: 0.0, 15.0)

        planner.tap(4)
        assertTrue(planner.state.isMeasuring)
        advanceUntilIdle()
        assertFalse(planner.state.isMeasuring)
        assertEquals(200.0, planner.state.profile?.ascentM ?: 0.0, 15.0)

        planner.onEvent(RoutePlannerUiEvent.Clear)
        advanceUntilIdle()
        assertNull(planner.state.profile)
    }

    private fun fix(accuracyM: Double) =
        LocationFix(0, 0.4, 0.4, altitudeM = null, accuracyM = accuracyM, speedMps = null)

    private companion object {
        const val STEP_DEG = 0.005
        const val STEP_M = 556.0
        const val RADIUS_M = 100.0
    }
}
