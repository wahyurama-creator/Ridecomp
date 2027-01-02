package com.ridecomp.feature.routes

import app.cash.turbine.test
import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.SavedLeg
import com.ridecomp.core.engine.planner.SavedPlan
import com.ridecomp.core.engine.route.GpxError
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeExportFileStore
import com.ridecomp.core.testing.FakeExportedFileHandler
import com.ridecomp.core.testing.FakeGpxDocumentSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSegmentRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.AnalysisRequests
import com.ridecomp.core.usecase.CreateSegmentFromClimbUseCase
import com.ridecomp.core.usecase.DeleteRouteUseCase
import com.ridecomp.core.usecase.FillRouteHeightsUseCase
import com.ridecomp.core.usecase.GetEditableRouteUseCase
import com.ridecomp.core.usecase.GetRouteGuidanceUseCase
import com.ridecomp.core.usecase.GetRoutePointsUseCase
import com.ridecomp.core.usecase.GetRouteProfileUseCase
import com.ridecomp.core.usecase.ImportGpxUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveRouteUseCase
import com.ridecomp.core.usecase.ObserveRoutesUseCase
import com.ridecomp.core.usecase.RenameRouteUseCase
import com.ridecomp.core.usecase.RequestReanalysisUseCase
import com.ridecomp.core.usecase.ReverseRouteUseCase
import com.ridecomp.core.usecase.SaveRouteGpxUseCase
import com.ridecomp.core.util.Outcome
import com.ridecomp.feature.routes.viewmodel.GpxSave
import com.ridecomp.feature.routes.viewmodel.RouteDetailEffect
import com.ridecomp.feature.routes.viewmodel.RouteDetailUiEvent
import com.ridecomp.feature.routes.viewmodel.RouteDetailUseCases
import com.ridecomp.feature.routes.viewmodel.RouteDetailViewModel
import com.ridecomp.feature.routes.viewmodel.RoutesEffect
import com.ridecomp.feature.routes.viewmodel.RoutesUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutesViewModel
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RoutesViewModelsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val routes = FakeRouteRepository()
    private val documents = FakeGpxDocumentSource()
    private val settings = FakeSettingsRepository()
    private val clock = FakeClock()
    private val rides = FakeRideController()
    private val files = FakeExportedFileHandler()
    private val terrain = FakeTerrainSource()
    private val gpx = """<gpx><rte><name>Loop</name><rtept lat="0" lon="0"><ele>10</ele></rtept>
        <rtept lat="0.01" lon="0"><ele>40</ele></rtept></rte></gpx>"""

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun detailViewModel(id: Long) = RouteDetailViewModel(
        id,
        RouteDetailUseCases(
            ObserveRouteUseCase(routes),
            GetRoutePointsUseCase(routes),
            GetRouteGuidanceUseCase(routes, TestDispatcherProvider(dispatcher)),
            ObserveOfflineMapsUseCase(FakeOfflineMapRepository()),
            ObserveRideSettingsUseCase(settings),
            RenameRouteUseCase(routes),
            ReverseRouteUseCase(routes, clock, TestDispatcherProvider(dispatcher)),
            DeleteRouteUseCase(routes),
            CreateSegmentFromClimbUseCase(
                routes,
                FakeSegmentRepository(FakeActivityRepository()),
                RequestReanalysisUseCase(
                    FakeActivityAnalysisRepository(FakeActivityRepository()),
                    AnalysisRequests(),
                ),
                clock,
            ),
            ObserveMapTilesUseCase(FakeNetworkStatusSource(), settings, FakeOfflineMapRepository()),
            GetEditableRouteUseCase(routes),
            SaveRouteGpxUseCase(routes, FakeExportFileStore(), files, RecordingLogger()),
            FillRouteHeightsUseCase(
                routes,
                GetRouteProfileUseCase(terrain, FakeElevationPackRepository(), RecordingLogger()),
                TestDispatcherProvider(dispatcher),
                RecordingLogger(),
            ),
        ),
        TestDispatcherProvider(dispatcher),
    )

    private fun routesViewModel() = RoutesViewModel(
        ObserveRoutesUseCase(routes),
        ObserveRideSettingsUseCase(settings),
        ObserveLiveRideUseCase(rides),
        ImportGpxUseCase(documents, routes, clock, TestDispatcherProvider(dispatcher)),
    )

    @Test
    fun `38 - no route can be created during a ride`() = runTest {
        val viewModel = routesViewModel()
        assertEquals(false, viewModel.uiState.value.isRiding)
        rides.activityId.value = 1L
        assertEquals(true, viewModel.uiState.value.isRiding)
    }

    @Test
    fun `import opens the new route, a bad file shows the reason`() = runTest {
        documents.documents["ok"] = gpx
        documents.documents["bad"] = "<gpx>"
        val viewModel = routesViewModel()

        viewModel.effects.test {
            viewModel.onEvent(RoutesUiEvent.Import("ok", "Route"))
            assertIs<RoutesEffect.Imported>(awaitItem())
        }
        assertEquals(listOf("Loop"), viewModel.uiState.value.routes.map { it.name })

        viewModel.onEvent(RoutesUiEvent.Import("bad", "Route"))
        assertEquals(GpxError.MALFORMED, viewModel.uiState.value.importError)
        viewModel.onEvent(RoutesUiEvent.ErrorShown)
        assertEquals(null, viewModel.uiState.value.importError)
    }

    @Test
    fun `detail shows the elevation profile, reverses and deletes`() = runTest {
        documents.documents["ok"] = gpx
        val imported = ImportGpxUseCase(documents, routes, clock, TestDispatcherProvider(dispatcher))("ok", "R")
        val id = assertIs<Outcome.Success<Long>>(imported).value
        val viewModel = detailViewModel(id)

        assertFalse(viewModel.uiState.value.canEdit)
        assertEquals(UnitSystem.METRIC, viewModel.uiState.value.unitSystem)
        assertEquals(listOf(10.0, 40.0), viewModel.uiState.value.elevation.map { it.y })
        viewModel.effects.test {
            viewModel.onEvent(RouteDetailUiEvent.Reverse("Loop (reverse)"))
            assertIs<RouteDetailEffect.Open>(awaitItem())
            viewModel.onEvent(RouteDetailUiEvent.Delete)
            assertEquals(RouteDetailEffect.Deleted, awaitItem())
        }
        assertTrue(viewModel.uiState.value.isMissing)
    }

    @Test
    fun `36 - only a drawn route with readable points can be edited`() = runTest {
        val points = listOf(RoutePoint(0.0, 0.0, null, 0.0), RoutePoint(0.01, 0.0, null, 1_112.0))
        val plan = RoutePlan(points.map { PlanPoint(TrailPoint(it.latDeg, it.lonDeg)) })
        suspend fun canEdit(endIndex: Int): Boolean {
            val saved = SavedPlan(plan, listOf(SavedLeg(LegKind.ROAD, endIndex)))
            val id = routes.save(NewRoute("Sore", null, points, 1_112.0, 0.0, 0, plan = saved))
            return detailViewModel(id).uiState.value.canEdit
        }
        assertTrue(canEdit(endIndex = 1))
        assertFalse(canEdit(endIndex = 9))
    }

    @Test
    fun `T10_25 - a route drawn before its climb data shows its climb now`() = runTest {
        val points = listOf(RoutePoint(0.0, 0.0, null, 0.0), RoutePoint(0.01, 0.0, null, 1_112.0))
        val plan = RoutePlan(points.map { PlanPoint(TrailPoint(it.latDeg, it.lonDeg)) })
        val saved = SavedPlan(plan, listOf(SavedLeg(LegKind.ROAD, 1)))
        val id = routes.save(NewRoute("Bukit", null, points, 1_112.0, 0.0, 0, plan = saved))
        assertTrue(detailViewModel(id).uiState.value.elevation.isEmpty())

        terrain.heights = TerrainHeights { lat, _ -> lat * 6_000 }
        val state = detailViewModel(id).uiState.value
        assertTrue(state.elevation.isNotEmpty())
        assertEquals(1, state.climbs.size)
        // 60 m up, less the two ends that averaging the heights takes off.
        assertEquals(60.0, state.route?.ascentM ?: 0.0, 6.0)
    }

    @Test
    fun `saving the GPX tells how it went until the message is closed`() = runTest {
        val points = listOf(RoutePoint(0.0, 0.0, null, 0.0), RoutePoint(0.01, 0.0, null, 1_112.0))
        val viewModel = detailViewModel(routes.save(NewRoute("Sore", null, points, 1_112.0, 0.0, 0)))
        assertNull(viewModel.uiState.value.gpxSave)

        viewModel.onEvent(RouteDetailUiEvent.SaveGpx("content://picked"))
        assertEquals(GpxSave.SAVED, viewModel.uiState.value.gpxSave)
        assertEquals("content://picked", files.copied.single().second)

        viewModel.onEvent(RouteDetailUiEvent.GpxMessageShown)
        assertNull(viewModel.uiState.value.gpxSave)

        files.isCopyFailing = true
        viewModel.onEvent(RouteDetailUiEvent.SaveGpx("content://picked"))
        assertEquals(GpxSave.FAILED, viewModel.uiState.value.gpxSave)
    }
}
