package com.ridecomp.feature.ride

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.safety.IncidentAction
import com.ridecomp.core.engine.sensors.TrainerControl
import com.ridecomp.core.engine.training.TargetSource
import com.ridecomp.core.engine.training.TargetStatus
import com.ridecomp.core.model.ActivePlanState
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.BuiltInPlan
import com.ridecomp.core.model.EmergencyContact
import com.ridecomp.core.model.Intensity
import com.ridecomp.core.model.PlanRef
import com.ridecomp.core.model.PlanSession
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.SafetySettings
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.WorkoutRepository
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBatteryLevelSource
import com.ridecomp.core.testing.FakeBikeComponentRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeProfileRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRoadTileSource
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSafetyRepository
import com.ridecomp.core.testing.FakeSensorRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTrainingPlanRepository
import com.ridecomp.core.testing.FakeWeatherRepository
import com.ridecomp.core.testing.FakeWeatherSource
import com.ridecomp.core.testing.FakeWorkoutRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.GetGhostCandidatesUseCase
import com.ridecomp.core.usecase.GetRoutePointsUseCase
import com.ridecomp.core.usecase.GetWeatherUseCase
import com.ridecomp.core.usecase.GpsStatus
import com.ridecomp.core.usecase.LoadRideTrailUseCase
import com.ridecomp.core.usecase.LoadRouteTimelineUseCase
import com.ridecomp.core.usecase.ObserveActivePlanUseCase
import com.ridecomp.core.usecase.ObserveActivityProfilesUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveComponentWearUseCase
import com.ridecomp.core.usecase.ObserveDataPagesUseCase
import com.ridecomp.core.usecase.ObserveGpsStatusUseCase
import com.ridecomp.core.usecase.ObserveHasProfileUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveProfileUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveRouteUseCase
import com.ridecomp.core.usecase.ObserveSafetyUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.ObserveTrainerUseCase
import com.ridecomp.core.usecase.ObserveWayBackUseCase
import com.ridecomp.core.usecase.ObserveWorkoutsUseCase
import com.ridecomp.core.usecase.PerformIncidentActionUseCase
import com.ridecomp.core.usecase.PerformRideActionUseCase
import com.ridecomp.core.usecase.ReadBatteryUseCase
import com.ridecomp.core.usecase.RenameActivityUseCase
import com.ridecomp.core.usecase.SaveRideSettingsUseCase
import com.ridecomp.core.usecase.SelectBikeUseCase
import com.ridecomp.core.usecase.SetTrainerTargetUseCase
import com.ridecomp.core.usecase.StartRideUseCase
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.model.DefaultDataPages
import com.ridecomp.feature.ride.model.MetricCategory
import com.ridecomp.feature.ride.model.RideMetric
import com.ridecomp.feature.ride.ui.component.ErgPresets
import com.ridecomp.feature.ride.ui.component.TrainerAction
import com.ridecomp.feature.ride.viewmodel.PreRideArgs
import com.ridecomp.feature.ride.viewmodel.PreRideBikeUseCases
import com.ridecomp.feature.ride.viewmodel.PreRideEffect
import com.ridecomp.feature.ride.viewmodel.PreRideOptionUseCases
import com.ridecomp.feature.ride.viewmodel.PreRideUiEvent
import com.ridecomp.feature.ride.viewmodel.PreRideUseCases
import com.ridecomp.feature.ride.viewmodel.PreRideViewModel
import com.ridecomp.feature.ride.viewmodel.PreRideWorkoutUseCases
import com.ridecomp.feature.ride.viewmodel.RideEffect
import com.ridecomp.feature.ride.viewmodel.RideMapUseCases
import com.ridecomp.feature.ride.viewmodel.RideTrainerUseCases
import com.ridecomp.feature.ride.viewmodel.RideUseCases
import com.ridecomp.feature.ride.viewmodel.RideViewModel
import com.ridecomp.feature.ride.viewmodel.SummaryEffect
import com.ridecomp.feature.ride.viewmodel.SummaryUiEvent
import com.ridecomp.feature.ride.viewmodel.SummaryViewModel
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RideViewModelsTest {
    private val controller = FakeRideController()
    private val repository = FakeActivityRepository()
    private val settings = FakeSettingsRepository()
    private val profiles = FakeActivityProfileRepository()
    private val network = FakeNetworkStatusSource()
    private val plans = FakeTrainingPlanRepository()
    private val trainer = TrainerControl()
    private val trainerProfile = FakeProfileRepository()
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

    private val riderProfiles = FakeProfileRepository()

    private val workouts = FakeWorkoutRepository()

    private fun preRideViewModel(
        location: FakeLocationSource = FakeLocationSource(),
        args: PreRideArgs = PreRideArgs(),
        savedState: SavedStateHandle = SavedStateHandle(),
        workoutRepository: WorkoutRepository = workouts,
    ) = PreRideViewModel(
        args,
        PreRideUseCases(
            ObserveGpsStatusUseCase(location),
            ReadBatteryUseCase(FakeBatteryLevelSource()),
            PreRideBikeUseCases(
                ObserveBikeChoiceUseCase(bikes),
                SelectBikeUseCase(bikes),
                ObserveProfileChoiceUseCase(profiles, bikes),
                ObserveComponentWearUseCase(FakeBikeComponentRepository()),
            ),
            ObserveRouteUseCase(FakeRouteRepository()),
            StartRideUseCase(controller),
            PreRideOptionUseCases(
                ObserveSavedSensorsUseCase(FakeSensorRepository()),
                ObserveRideSettingsUseCase(settings),
                SaveRideSettingsUseCase(settings),
                ObserveActivePlanUseCase(plans, TrainingCalendar(FakeClock())),
                ObserveHasProfileUseCase(riderProfiles),
                GetWeatherUseCase(
                    settings,
                    FakeWeatherRepository(),
                    FakeWeatherSource(),
                    FakeNetworkStatusSource(),
                    FakeClock(),
                ),
            ),
            PreRideWorkoutUseCases(ObserveWorkoutsUseCase(workoutRepository), SummarizeWorkoutUseCase()),
            GetGhostCandidatesUseCase(
                FakeRouteRepository(),
                repository,
                LoadRouteTimelineUseCase(repository),
            ),
        ),
        savedState,
        TestDispatcherProvider(UnconfinedTestDispatcher()),
    )

    @Test
    fun `a skipped profile is offered on the pre-ride check until it is saved`() = runTest {
        val viewModel = preRideViewModel()
        assertTrue(viewModel.uiState.value.isProfileMissing)

        riderProfiles.save(RiderProfile())
        assertFalse(viewModel.uiState.value.isProfileMissing)
    }

    @Test
    fun `today's planned session is used by default and can be turned off`() = runTest {
        plans.active.value = ActivePlanState(PlanRef.BuiltIn(BuiltInPlan.ZONE2_BASE), FakeClock().nowMs() / DAY_MS)
        val viewModel = preRideViewModel()
        assertEquals(PlanSession(Intensity.ENDURANCE, 45), viewModel.uiState.value.session)

        viewModel.onEvent(PreRideUiEvent.Start)
        assertTrue(controller.startedWithSession)

        viewModel.onEvent(PreRideUiEvent.SessionOn(false))
        viewModel.onEvent(PreRideUiEvent.Start)
        assertFalse(controller.startedWithSession)
    }

    @Test
    fun `a chosen workout replaces today's session until it is removed or deleted`() = runTest {
        plans.active.value = ActivePlanState(PlanRef.BuiltIn(BuiltInPlan.ZONE2_BASE), FakeClock().nowMs() / DAY_MS)
        val step = WorkoutItem.Single(WorkoutStep(StepKind.WORK, StepEnd.Time(60), StepTarget.None))
        val first = workouts.save(Workout(name = "Tempo", items = listOf(step)))
        val second = workouts.save(Workout(name = "Sprint", items = listOf(step, step)))
        val viewModel = preRideViewModel(args = PreRideArgs(workoutId = first))
        assertEquals("Tempo", viewModel.uiState.value.workout?.workout?.name)

        viewModel.onEvent(PreRideUiEvent.SelectWorkout(second))
        assertEquals(2, viewModel.uiState.value.workout?.totals?.stepCount)
        viewModel.onEvent(PreRideUiEvent.Start)
        assertEquals(second, controller.startedWorkoutId)
        assertFalse(controller.startedWithSession)

        workouts.delete(second)
        assertNull(viewModel.uiState.value.workout)
        viewModel.onEvent(PreRideUiEvent.SelectWorkout(first))
        viewModel.onEvent(PreRideUiEvent.ClearWorkout)
        viewModel.onEvent(PreRideUiEvent.Start)
        assertNull(controller.startedWorkoutId)
        assertTrue(controller.startedWithSession)
    }

    @Test
    fun `start uses the chosen workout even before the workout list is read`() = runTest {
        val notRead = object : WorkoutRepository by workouts {
            override fun observeAll(): Flow<List<Workout>> = emptyFlow()
        }
        val viewModel = preRideViewModel(args = PreRideArgs(workoutId = 7L), workoutRepository = notRead)
        assertNull(viewModel.uiState.value.workout)

        viewModel.onEvent(PreRideUiEvent.Start)
        assertEquals(7L, controller.startedWorkoutId)
    }

    @Test
    fun `start uses the chosen route even before it is read, and a removed one stays removed`() = runTest {
        val savedState = SavedStateHandle()
        val args = PreRideArgs(routeId = 5L)
        val viewModel = preRideViewModel(args = args, savedState = savedState)
        assertNull(viewModel.uiState.value.route)

        viewModel.onEvent(PreRideUiEvent.Start)
        assertEquals(5L, controller.startedRouteId)

        viewModel.onEvent(PreRideUiEvent.ClearRoute)
        preRideViewModel(args = args, savedState = savedState).onEvent(PreRideUiEvent.Start)
        assertNull(controller.startedRouteId)
    }

    @Test
    fun `a restored pre-ride check keeps the chosen or removed workout`() = runTest {
        val step = WorkoutItem.Single(WorkoutStep(StepKind.WORK, StepEnd.Time(60), StepTarget.None))
        val first = workouts.save(Workout(name = "Tempo", items = listOf(step)))
        val second = workouts.save(Workout(name = "Sprint", items = listOf(step)))
        val args = PreRideArgs(workoutId = first)
        val savedState = SavedStateHandle()
        preRideViewModel(args = args, savedState = savedState).onEvent(PreRideUiEvent.SelectWorkout(second))

        val restored = preRideViewModel(args = args, savedState = savedState)
        assertEquals("Sprint", restored.uiState.value.workout?.workout?.name)

        restored.onEvent(PreRideUiEvent.ClearWorkout)
        assertNull(preRideViewModel(args = args, savedState = savedState).uiState.value.workout)
    }

    @Test
    fun `pre ride start launches the ride with the picked bike's profile`() = runTest {
        val location = FakeLocationSource()
        val viewModel = preRideViewModel(location)
        assertEquals(ActivityKind.ROAD, viewModel.uiState.value.selected?.kind)
        // The trainer bike is an indoor bike: its type decides the profile (D-89).
        viewModel.onEvent(PreRideUiEvent.SelectBike(TRAINER_BIKE_ID))
        assertEquals(TRAINER_BIKE_ID, viewModel.uiState.value.bike?.id)
        assertEquals(ActivityKind.INDOOR, viewModel.uiState.value.selected?.kind)
        viewModel.gpsStatus.test {
            // Indoor: no GPS is started at all (BAT-01).
            assertEquals(GpsStatus.NotUsed, expectMostRecentItem())
            assertEquals(0, location.activeCollectors)
        }
        assertEquals(80, viewModel.uiState.value.battery?.percent)

        viewModel.effects.test {
            viewModel.onEvent(PreRideUiEvent.Start)
            assertEquals(PreRideEffect.OpenRide, awaitItem())
        }
        assertEquals(listOf(FakeRideController.START), controller.commands)
        assertEquals(INDOOR_ID, controller.startedProfileId)
        // On by default; the service finds none without a plan.
        assertTrue(controller.startedWithSession)
    }

    private fun rideViewModel(safety: FakeSafetyRepository = FakeSafetyRepository()) = RideViewModel(
        RideUseCases(
            ObserveLiveRideUseCase(controller),
            ObserveRideSettingsUseCase(settings),
            ObserveDataPagesUseCase(settings, profiles),
            ObserveActivityProfilesUseCase(profiles),
            ObserveSafetyUseCase(safety),
            PerformRideActionUseCase(controller),
            PerformIncidentActionUseCase(controller),
            GetRoutePointsUseCase(FakeRouteRepository()),
        ),
        TestDispatcherProvider(UnconfinedTestDispatcher()),
        RideMapUseCases(
            ObserveMapTilesUseCase(network, settings, FakeOfflineMapRepository()),
            LoadRideTrailUseCase(repository),
            noWayBack(controller),
        ),
        RideTrainerUseCases(
            ObserveTrainerUseCase(trainer),
            SetTrainerTargetUseCase(trainer),
            ObserveProfileUseCase(trainerProfile),
        ),
    )

    @Test
    fun `an interval session on a trainer offers easy and zone buttons that set ERG`() = runTest {
        trainerProfile.save(RiderProfile(ftpW = 200))
        val viewModel = rideViewModel()
        controller.live.value = LiveRide(
            status = RideStatus.RECORDING,
            target = TargetStatus(Intensity.THRESHOLD, 3_600_000, TargetSource.POWER),
        )

        viewModel.ergPresets.test {
            assertEquals(ErgPresets(easyW = 130, zone = 4, zoneW = 196), expectMostRecentItem())
        }
        viewModel.onTrainer(TrainerAction.Set(196))
        viewModel.onTrainer(TrainerAction.Adjust(10))
        assertEquals(206, trainer.state.value.targetW)
    }

    @Test
    fun `a ride without a route draws the stored and live trail on the online map`() = runTest {
        val id = repository.create(NewActivity("u", "Ride", 0))
        repository.appendSamples(id, listOf(RideSample(timeMs = 0, latDeg = -7.0, lonDeg = 110.0)))
        controller.activityId.value = id
        controller.live.value = LiveRide(status = RideStatus.RECORDING, latDeg = -7.0, lonDeg = 110.0)
        val viewModel = rideViewModel()

        viewModel.map.test {
            assertEquals(1, expectMostRecentItem().trail.size)
            controller.live.value = LiveRide(status = RideStatus.RECORDING, latDeg = -7.001, lonDeg = 110.0)
            val map = expectMostRecentItem()
            assertEquals(2, map.trail.size)
            assertTrue(map.isOnline)
            network.status.value = NetworkStatus.OFFLINE
            // The tiles just seen online stay on the map from the cache, without the network (T11.11).
            val offline = expectMostRecentItem()
            assertEquals(false, offline.isOnline)
            assertTrue(offline.isCached)
            assertTrue(offline.hasMap)
        }
        // Leaving the screen stops watching the network (09 §1).
        advanceTimeBy(STOP_TIMEOUT_MS + 1)
        assertEquals(0, network.activeCollectors)
    }

    @Test
    fun `back to start follows the ridden line once turned on`() = runTest {
        val id = repository.create(NewActivity("u", "Ride", 0))
        repository.appendSamples(id, listOf(RideSample(timeMs = 0, latDeg = -7.0, lonDeg = 110.0)))
        controller.activityId.value = id
        controller.live.value = LiveRide(status = RideStatus.RECORDING, latDeg = -7.01, lonDeg = 110.0)
        val viewModel = rideViewModel()

        viewModel.backToStart.test {
            assertEquals(null, expectMostRecentItem())
            viewModel.toggleBackToStart()
            val back = assertNotNull(expectMostRecentItem())
            assertEquals(-7.0, back.start.latDeg)
            assertTrue(back.straightM > 1_000.0)
            viewModel.toggleBackToStart()
            assertEquals(null, expectMostRecentItem())
        }
    }

    @Test
    fun `ride screen opens the summary when finished and closes when the ride ends`() = runTest {
        val safety = FakeSafetyRepository()
        val viewModel = rideViewModel(safety)
        // SOS only with the feature on and a contact (12-FEATURE-SPECS §5.3).
        viewModel.isSosAvailable.test {
            assertEquals(false, awaitItem())
            safety.addContact(EmergencyContact(displayName = "Ibu", phone = "0811000000"))
            safety.saveSettings(SafetySettings(isEnabled = true))
            assertEquals(true, expectMostRecentItem())
        }
        viewModel.onIncident(IncidentAction.SOS)
        assertEquals("${FakeRideController.INCIDENT_PREFIX}SOS", controller.commands.single())
        controller.commands.clear()

        viewModel.effects.test {
            controller.live.value = LiveRide(status = RideStatus.RECORDING)
            controller.live.value = LiveRide(status = RideStatus.FINISHED)
            assertEquals(RideEffect.OpenSummary, awaitItem())
            controller.live.value = LiveRide(status = RideStatus.IDLE)
            assertEquals(RideEffect.Close, awaitItem())
        }
        viewModel.onEvent(RideAction.LAP)
        assertEquals(listOf("LAP"), controller.commands)
    }

    @Test
    fun `summary renames before saving`() = runTest {
        val id = repository.create(NewActivity("u", "Morning ride", 0))
        controller.activityId.value = id
        val viewModel = SummaryViewModel(
            ObserveLiveRideUseCase(controller),
            ObserveActivityUseCase(repository),
            ObserveRideSettingsUseCase(settings),
            RenameActivityUseCase(repository),
            PerformRideActionUseCase(controller),
        )
        assertEquals("Morning ride", viewModel.uiState.value.name)

        viewModel.effects.test {
            viewModel.onEvent(SummaryUiEvent.NameChanged("Kaliurang"))
            viewModel.onEvent(SummaryUiEvent.Save)
            assertEquals(SummaryEffect.Saved(id), awaitItem())
        }
        assertEquals("Kaliurang", repository.get(id)?.name)
        assertEquals(listOf("SAVE"), controller.commands)
        assertEquals(ActivityStatus.RECORDING, repository.get(id)?.status)
    }

    @Test
    fun `every metric is offered in exactly one picker category`() {
        val listed = MetricCategory.entries.flatMap { it.metrics }
        assertEquals(RideMetric.entries.toSet(), listed.toSet())
        assertEquals(listed.size, listed.toSet().size)
    }

    @Test
    fun `metrics show placeholders for missing data and units`() {
        val formatter = UnitFormatter(UnitSystem.METRIC, Locale.US)
        val live = LiveRide(distanceM = 12_345.0, movingMs = 3_723_000)

        assertEquals("12.35", RideMetric.DISTANCE.value(live, formatter))
        assertEquals("1:02:03", RideMetric.MOVING_TIME.value(live, formatter))
        assertEquals(UnitFormatter.NO_VALUE, RideMetric.SPEED.value(live, formatter))
        assertEquals(UnitFormatter.NO_VALUE, RideMetric.HEART_RATE.value(live, formatter))
        // Hero + 6 fields (13-UI-SCREENS #6, D-54).
        assertEquals(7, DefaultDataPages.MAIN.metrics.size)
    }

    private companion object {
        /** Built-in ids follow BuiltInProfiles order in the fake (Road = 1 … Indoor = 4). */
        const val INDOOR_ID = 4L
        const val TRAINER_BIKE_ID = 2L
        const val UPDATE_PAGE = "https://github.com/wahyurama-creator/Ridecomp/releases/tag/v0.9.2"
        const val STOP_TIMEOUT_MS = 5_000L
        const val DAY_MS = 86_400_000L
    }
}

/** No offline map, so never a way back; the use case has its own tests. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun noWayBack(controller: FakeRideController) = ObserveWayBackUseCase(
    controller,
    FakeRouteRepository(),
    FakeRoadTileSource(),
    TestDispatcherProvider(UnconfinedTestDispatcher()),
    RecordingLogger(),
)
