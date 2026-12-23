package com.ridecomp.feature.ride

import androidx.lifecycle.SavedStateHandle
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBatteryLevelSource
import com.ridecomp.core.testing.FakeBikeComponentRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeProfileRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSensorRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTrainingPlanRepository
import com.ridecomp.core.testing.FakeWorkoutRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.GetGhostCandidatesUseCase
import com.ridecomp.core.usecase.LoadRouteTimelineUseCase
import com.ridecomp.core.usecase.ObserveActivePlanUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveComponentWearUseCase
import com.ridecomp.core.usecase.ObserveGpsStatusUseCase
import com.ridecomp.core.usecase.ObserveHasProfileUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveRouteUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.ObserveWorkoutsUseCase
import com.ridecomp.core.usecase.ReadBatteryUseCase
import com.ridecomp.core.usecase.SaveRideSettingsUseCase
import com.ridecomp.core.usecase.SelectBikeUseCase
import com.ridecomp.core.usecase.StartRideUseCase
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.ride.viewmodel.PreRideArgs
import com.ridecomp.feature.ride.viewmodel.PreRideBikeUseCases
import com.ridecomp.feature.ride.viewmodel.PreRideOptionUseCases
import com.ridecomp.feature.ride.viewmodel.PreRideUiEvent
import com.ridecomp.feature.ride.viewmodel.PreRideUseCases
import com.ridecomp.feature.ride.viewmodel.PreRideViewModel
import com.ridecomp.feature.ride.viewmodel.PreRideWorkoutUseCases
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class PreRideGhostTest {
    private val controller = FakeRideController()
    private val repository = FakeActivityRepository()
    private val routes = FakeRouteRepository()
    private val settings = FakeSettingsRepository()
    private val bikes = FakeBikeRepository(
        listOf(Bike(id = 1, profileId = 1), Bike(id = TRAINER_BIKE_ID, name = "Trainer", profileId = INDOOR_ID)),
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun preRideViewModel(args: PreRideArgs, savedState: SavedStateHandle = SavedStateHandle()) =
        PreRideViewModel(
            args,
            PreRideUseCases(
                ObserveGpsStatusUseCase(FakeLocationSource()),
                ReadBatteryUseCase(FakeBatteryLevelSource()),
                PreRideBikeUseCases(
                    ObserveBikeChoiceUseCase(bikes),
                    SelectBikeUseCase(bikes),
                    ObserveProfileChoiceUseCase(FakeActivityProfileRepository()),
                    ObserveComponentWearUseCase(FakeBikeComponentRepository()),
                ),
                ObserveRouteUseCase(routes),
                StartRideUseCase(controller),
                PreRideOptionUseCases(
                    ObserveSavedSensorsUseCase(FakeSensorRepository()),
                    ObserveRideSettingsUseCase(settings),
                    SaveRideSettingsUseCase(settings),
                    ObserveActivePlanUseCase(FakeTrainingPlanRepository(), TrainingCalendar(FakeClock())),
                    ObserveHasProfileUseCase(FakeProfileRepository()),
                ),
                PreRideWorkoutUseCases(ObserveWorkoutsUseCase(FakeWorkoutRepository()), SummarizeWorkoutUseCase()),
                GetGhostCandidatesUseCase(routes, repository, LoadRouteTimelineUseCase(repository)),
            ),
            savedState,
            TestDispatcherProvider(UnconfinedTestDispatcher()),
        )

    /** A finished ride over the whole route whose time on it was measured before. */
    private suspend fun rideOn(routeId: Long, routeMovingMs: Long): Long {
        val id = repository.create(NewActivity(uuid = "ride", startedAtMs = 1_000L, name = "Ride", routeId = routeId))
        repository.appendSamples(id, listOf(RideSample(timeMs = 1_000L, latDeg = 0.0, lonDeg = 0.0)))
        repository.finish(id, "Ride", RideTotals(distanceM = ROUTE_M), endedAtMs = 2_000L)
        repository.saveRouteTime(id, routeMovingMs)
        return id
    }

    private suspend fun saveRoute() = routes.save(
        NewRoute("Loop", null, listOf(RoutePoint(0.0, 0.0, null, 0.0)), distanceM = ROUTE_M, ascentM = 0.0, 0L),
    )

    @Test
    fun `the fastest ride on the route is the ghost until another one is picked or it is turned off`() = runTest {
        val route = saveRoute()
        val slow = rideOn(route, routeMovingMs = 200_000L)
        val fast = rideOn(route, routeMovingMs = 100_000L)
        val savedState = SavedStateHandle()
        val viewModel = preRideViewModel(args = PreRideArgs(routeId = route), savedState = savedState)
        assertEquals(listOf(fast, slow), viewModel.uiState.value.ghost.candidates.map { it.activity.id })
        assertTrue(viewModel.uiState.value.ghost.isFastest)
        viewModel.onEvent(PreRideUiEvent.Start)
        assertEquals(fast, controller.startedGhostId)

        viewModel.onEvent(PreRideUiEvent.SelectGhost(slow))
        val restored = preRideViewModel(args = PreRideArgs(routeId = route), savedState = savedState)
        assertFalse(restored.uiState.value.ghost.isFastest)
        restored.onEvent(PreRideUiEvent.Start)
        assertEquals(slow, controller.startedGhostId)

        restored.onEvent(PreRideUiEvent.GhostOn(false))
        restored.onEvent(PreRideUiEvent.Start)
        assertNull(controller.startedGhostId)
    }

    @Test
    fun `no ghost without an earlier ride on the route, without the route or on an indoor bike`() = runTest {
        val ridden = saveRoute()
        val fresh = saveRoute()
        rideOn(ridden, routeMovingMs = 100_000L)
        assertNull(preRideViewModel(args = PreRideArgs(routeId = fresh)).uiState.value.ghost.chosen)

        val viewModel = preRideViewModel(args = PreRideArgs(routeId = ridden))
        viewModel.onEvent(PreRideUiEvent.SelectBike(TRAINER_BIKE_ID))
        assertFalse(viewModel.uiState.value.canRaceGhost)
        viewModel.onEvent(PreRideUiEvent.Start)
        assertNull(controller.startedGhostId)

        viewModel.onEvent(PreRideUiEvent.SelectBike(1))
        assertTrue(viewModel.uiState.value.canRaceGhost)
        viewModel.onEvent(PreRideUiEvent.ClearRoute)
        assertNull(viewModel.uiState.value.ghost.chosen)
        viewModel.onEvent(PreRideUiEvent.Start)
        assertNull(controller.startedGhostId)
    }

    private companion object {
        const val INDOOR_ID = 4L
        const val TRAINER_BIKE_ID = 2L
        const val ROUTE_M = 1_000.0
    }
}
