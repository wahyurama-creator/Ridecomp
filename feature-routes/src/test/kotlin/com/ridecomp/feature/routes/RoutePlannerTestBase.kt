package com.ridecomp.feature.routes

import androidx.lifecycle.SavedStateHandle
import com.ridecomp.core.engine.planner.LegFinder
import com.ridecomp.core.engine.planner.RoutePlanner
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeExportFileStore
import com.ridecomp.core.testing.FakeExportedFileHandler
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
import com.ridecomp.core.usecase.GetEditableRouteUseCase
import com.ridecomp.core.usecase.GetPlannerStartUseCase
import com.ridecomp.core.usecase.GetRouteProfileUseCase
import com.ridecomp.core.usecase.GetUsualSpeedUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.PlanSpotRouteUseCase
import com.ridecomp.core.usecase.SaveDrawnRouteUseCase
import com.ridecomp.core.usecase.ShareDrawnRouteUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUseCases
import com.ridecomp.feature.routes.viewmodel.RoutePlannerViewModel
import com.ridecomp.ui.map.MapPoint
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** Without roads every leg is straight, the search itself is tested in :core. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class RoutePlannerTestBase {
    protected val dispatcher = StandardTestDispatcher()
    protected val maps = FakeOfflineMapRepository().apply { add("here", sizeBytes = 1) }
    protected val roads = FakeRoadTileSource()
    protected val location = FakeLocationSource()
    protected val settings = FakeSettingsRepository()
    protected val saved = SavedStateHandle()
    protected val rides = FakeRideController()
    protected val terrain = FakeTerrainSource()
    protected val packs = FakeElevationPackRepository()
    protected val routes = FakeRouteRepository()
    protected val files = FakeExportFileStore()
    protected val sharing = FakeExportedFileHandler()
    protected val cities = FakeCities(TrainingCalendar(FakeClock()))
    private val getStart = GetPlannerStartUseCase(FakeActivityRepository(), routes, maps)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    protected fun viewModel(savedState: SavedStateHandle = saved, routeId: Long? = null, spotId: String? = null) =
        RoutePlannerViewModel(
            routeId = routeId,
            spotId = spotId,
            planner = RoutePlanner(LegFinder(roads, terrain, TestDispatcherProvider(dispatcher))),
            useCases = RoutePlannerUseCases(
                getStart,
                FindPositionUseCase(location),
                ObserveOfflineMapsUseCase(maps),
                ObserveMapTilesUseCase(FakeNetworkStatusSource(), settings, maps),
                ObserveRideSettingsUseCase(settings),
                ObserveLiveRideUseCase(rides),
                GetRouteProfileUseCase(terrain, packs, RecordingLogger()),
                GetUsualSpeedUseCase(FakeActivityRepository()),
                GetEditableRouteUseCase(routes),
                SaveDrawnRouteUseCase(routes, FakeClock(), TestDispatcherProvider(dispatcher), RecordingLogger()),
                ShareDrawnRouteUseCase(files, sharing, RecordingLogger()),
                PlanSpotRouteUseCase(cities.book, getStart),
            ),
            savedState = savedState,
        )

    protected fun at(index: Int) = MapPoint(0.5, 0.5 + index * STEP_DEG)

    protected fun RoutePlannerViewModel.tap(vararg indexes: Int) =
        indexes.forEach { onEvent(RoutePlannerUiEvent.Tap(at(it), RADIUS_M)) }

    protected val RoutePlannerViewModel.state get() = uiState.value

    protected companion object {
        const val STEP_DEG = 0.005
        const val STEP_M = 556.0
        const val RADIUS_M = 100.0
    }
}
