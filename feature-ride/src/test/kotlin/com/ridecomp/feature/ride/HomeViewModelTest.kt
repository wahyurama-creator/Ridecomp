package com.ridecomp.feature.ride

import app.cash.turbine.test
import com.ridecomp.core.engine.events.EventProgress
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.engine.update.AppRelease
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.repository.ActivityRoutePreviewRepository
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.RoutePoint
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeAppInfoSource
import com.ridecomp.core.testing.FakeBackupStateRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBatteryLevelSource
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDailyPlanRepository
import com.ridecomp.core.testing.FakeDriveBackupStore
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeReleaseSource
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeSensorRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTrainingGoalRepository
import com.ridecomp.core.testing.FakeTrainingRepository
import com.ridecomp.core.testing.FakeUpdateRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.testing.testEvent
import com.ridecomp.core.usecase.AnalysisRequests
import com.ridecomp.core.usecase.BackupReminder
import com.ridecomp.core.usecase.BadgeBook
import com.ridecomp.core.usecase.CheckCitiesUseCase
import com.ridecomp.core.usecase.CheckEventsUseCase
import com.ridecomp.core.usecase.CheckForUpdateUseCase
import com.ridecomp.core.usecase.CheckGpsAvailabilityUseCase
import com.ridecomp.core.usecase.CloseEventNudgeUseCase
import com.ridecomp.core.usecase.CloseStreakNudgeUseCase
import com.ridecomp.core.usecase.DismissUpdateUseCase
import com.ridecomp.core.usecase.EventNudge
import com.ridecomp.core.usecase.GenerateDailyPlanUseCase
import com.ridecomp.core.usecase.GetRecoverableRideUseCase
import com.ridecomp.core.usecase.GetTrainingDashboardUseCase
import com.ridecomp.core.usecase.HandleRecoveredRideUseCase
import com.ridecomp.core.usecase.LoadRoutePreviewUseCase
import com.ridecomp.core.usecase.ObserveAvailableUpdateUseCase
import com.ridecomp.core.usecase.ObserveBackupReminderUseCase
import com.ridecomp.core.usecase.ObserveEventsUseCase
import com.ridecomp.core.usecase.ObserveHistoryPageUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveRideNudgesUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.ObserveTrainingGoalUseCase
import com.ridecomp.core.usecase.ReadBatteryUseCase
import com.ridecomp.core.usecase.RecoveryChoice
import com.ridecomp.core.usecase.ReviewTrainingDayUseCase
import com.ridecomp.core.usecase.RideNudges
import com.ridecomp.core.usecase.SetEventsOnUseCase
import com.ridecomp.core.usecase.SnoozeBackupReminderUseCase
import com.ridecomp.core.usecase.StreakNudge
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.ride.model.TrainingTarget
import com.ridecomp.feature.ride.model.todayTarget
import com.ridecomp.feature.ride.viewmodel.HomeDeviceUseCases
import com.ridecomp.feature.ride.viewmodel.HomeEffect
import com.ridecomp.feature.ride.viewmodel.HomeLastRideUseCases
import com.ridecomp.feature.ride.viewmodel.HomeNotice
import com.ridecomp.feature.ride.viewmodel.HomeNudgeUiEvent
import com.ridecomp.feature.ride.viewmodel.HomeNudgeUseCases
import com.ridecomp.feature.ride.viewmodel.HomeTrainingUseCases
import com.ridecomp.feature.ride.viewmodel.HomeUiEvent
import com.ridecomp.feature.ride.viewmodel.HomeUiState
import com.ridecomp.feature.ride.viewmodel.HomeUpdateUseCases
import com.ridecomp.feature.ride.viewmodel.HomeUseCases
import com.ridecomp.feature.ride.viewmodel.HomeViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val controller = FakeRideController()
    private val location = FakeLocationSource()
    private val repository = FakeActivityRepository()
    private val settings = FakeSettingsRepository()
    private val profiles = FakeActivityProfileRepository()
    private val backupState = FakeBackupStateRepository()
    private val updates = FakeUpdateRepository()
    private val releases = FakeReleaseSource()
    private val bikes = FakeBikeRepository(listOf(Bike(id = 1, profileId = 1), Bike(id = 2, profileId = 3)))
    private val goals = FakeTrainingGoalRepository()
    private val dailyPlans = FakeDailyPlanRepository()
    private val trainingCalendar = TrainingCalendar(FakeClock())

    /** Saturday 13 February 2027. */
    private val nudgeClock = FakeClock(LocalDateTime.parse("2027-02-13T12:00").toInstant(ZoneOffset.UTC).toEpochMilli())
    private val calendar = TrainingCalendar(nudgeClock) { ZoneOffset.UTC }
    private val badges = FakeBadgeRepository(repository)
    private val events = FakeEvents(calendar)
    private val cities = FakeCities(calendar, settings = events.settings)

    private val previews = object : ActivityRoutePreviewRepository {
        override suspend fun getRoutePreview(activityId: Long, maxPoints: Int): List<RoutePoint> =
            listOf(RoutePoint(latDeg = activityId.toDouble(), lonDeg = 107.0))
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun trainingUseCases() = HomeTrainingUseCases(
        ObserveProfileChoiceUseCase(profiles, bikes),
        ObserveTrainingGoalUseCase(goals),
        GetTrainingDashboardUseCase(
            dailyPlans,
            ReviewTrainingDayUseCase(repository, dailyPlans, trainingCalendar),
            trainingCalendar,
        ),
        GenerateDailyPlanUseCase(
            profiles,
            goals,
            FakeTrainingRepository(repository),
            dailyPlans,
            repository,
            trainingCalendar,
        ),
    )

    private fun homeViewModel() = HomeViewModel(
        HomeUseCases(
            GetRecoverableRideUseCase(repository),
            HandleRecoveredRideUseCase(controller, repository),
            HomeLastRideUseCases(ObserveHistoryPageUseCase(repository), LoadRoutePreviewUseCase(previews)),
            ObserveLiveRideUseCase(controller),
            ObserveRideSettingsUseCase(settings),
            ObserveBackupReminderUseCase(backupState, repository, FakeClock(), FakeDriveBackupStore(), controller),
            SnoozeBackupReminderUseCase(backupState, FakeClock()),
            HomeDeviceUseCases(
                ReadBatteryUseCase(FakeBatteryLevelSource()),
                ObserveSavedSensorsUseCase(FakeSensorRepository()),
                CheckGpsAvailabilityUseCase(location),
            ),
            trainingUseCases(),
            HomeUpdateUseCases(
                CheckForUpdateUseCase(updates, releases, FakeAppInfoSource("0.9.1"), FakeClock()),
                ObserveAvailableUpdateUseCase(updates, FakeAppInfoSource("0.9.1")),
                DismissUpdateUseCase(updates),
            ),
            emptyHomeMapUseCases(controller),
            nudgeUseCases(),
        ),
        FakeClock(),
    )

    private fun nudgeUseCases(): HomeNudgeUseCases {
        val dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher())
        val observeEvents = ObserveEventsUseCase(events.book, calendar, dispatchers)
        return HomeNudgeUseCases(
            ObserveRideNudgesUseCase(badges, observeEvents, events.settings, controller, calendar, dispatchers),
            CloseStreakNudgeUseCase(badges),
            CloseEventNudgeUseCase(events.settings),
            CheckEventsUseCase(
                events.book,
                BadgeBook(badges, events.book, cities.book, calendar, dispatchers),
                controller,
                dispatchers,
                RecordingLogger(),
            ),
            CheckCitiesUseCase(cities.book, AnalysisRequests(), controller, dispatchers, RecordingLogger()),
            SetEventsOnUseCase(events.settings),
        )
    }

    private suspend fun rideAt(time: String) {
        val at = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()
        val id = repository.create(NewActivity(time, "Ride", startedAtMs = at))
        repository.finish(id, "Ride", RideTotals(distanceM = 12_000.0), endedAtMs = at + 1)
        repository.analyzedVersions[id] = 1
    }

    @Test
    fun `home checks for a new version once, opens its page and can put it off`() = runTest {
        releases.release = AppRelease("0.9.2", UPDATE_PAGE)
        val viewModel = homeViewModel()
        assertEquals("0.9.2", viewModel.uiState.value.update?.version)
        assertEquals("0.9.1", viewModel.uiState.value.installedVersion)
        assertEquals(1, releases.requests)

        viewModel.effects.test {
            viewModel.onEvent(HomeUiEvent.OpenUpdate)
            assertEquals(HomeEffect.OpenUrl(UPDATE_PAGE), awaitItem())
        }
        viewModel.onEvent(HomeUiEvent.DismissUpdate)
        assertEquals(null, viewModel.uiState.value.update)
        homeViewModel()
        assertEquals(1, releases.requests)
    }

    @Test
    fun `home shows one notice at a time, the most urgent first`() {
        val ride = Activity(1, "u", "Ride", ActivityStatus.RECORDING, 0, null, RideTotals(), 0)
        val all = HomeUiState(
            recoverable = ride,
            backupReminder = BackupReminder.DrivePassword,
            update = AppRelease("0.9.2", UPDATE_PAGE),
        )
        assertEquals(HomeNotice.RECOVERY, all.notice)
        assertEquals(HomeNotice.BACKUP, all.copy(recoverable = null).notice)
        assertEquals(HomeNotice.UPDATE, all.copy(recoverable = null, backupReminder = null).notice)
        assertNull(HomeUiState().notice)
    }

    @Test
    fun `the streak goes before the event, and both come last`() {
        val streak = StreakNudge(weeks = 2, daysLeft = 2, monday = LocalDate.parse("2027-02-08"))
        val event = EventNudge(EventProgress(testEvent("e-1", "2027-02-08", "2027-03-09"), 2.0, null), daysToGo = 24)
        val both = HomeUiState(nudges = RideNudges(streak, event))

        assertEquals(HomeNotice.UPDATE, both.copy(update = AppRelease("0.9.2", UPDATE_PAGE)).notice)
        assertEquals(HomeNotice.STREAK, both.notice)
        assertEquals(HomeNotice.EVENT, both.copy(nudges = RideNudges(event = event)).notice)
    }

    @Test
    fun `opening home asks for events and shows the one of today`() = runTest {
        events.publish(testEvent("ramadan", "2027-02-08", "2027-03-09"))
        val viewModel = homeViewModel()
        assertNull(viewModel.uiState.value.nudges.event)

        viewModel.onEvent(HomeUiEvent.Refresh)
        assertEquals("ramadan", viewModel.uiState.value.nudges.event?.progress?.event?.id)

        viewModel.onEvent(HomeNudgeUiEvent.CloseEvent)
        assertNull(viewModel.uiState.value.nudges.event)
        assertEquals(listOf("ramadan"), events.settings.closed.value)
    }

    @Test
    fun `switching the events off hides them`() = runTest {
        events.put(testEvent("ramadan", "2027-02-08", "2027-03-09"))
        val viewModel = homeViewModel()
        assertEquals("ramadan", viewModel.uiState.value.nudges.event?.progress?.event?.id)

        viewModel.onEvent(HomeNudgeUiEvent.TurnEventsOff)

        assertNull(viewModel.uiState.value.nudges.event)
        assertEquals(false, events.settings.isOn.value)
    }

    @Test
    fun `the closed streak card stays away, and another day is seen when home opens again`() = runTest {
        rideAt("2027-02-03T07:00")
        val viewModel = homeViewModel()
        assertEquals(1, viewModel.uiState.value.nudges.streak?.weeks)

        viewModel.onEvent(HomeNudgeUiEvent.CloseStreak)
        assertNull(viewModel.uiState.value.nudges.streak)

        rideAt("2027-02-10T07:00")
        nudgeClock.advanceBy(7 * 24 * 3_600_000L)
        viewModel.onEvent(HomeUiEvent.Refresh)
        assertEquals(2, viewModel.uiState.value.nudges.streak?.weeks)
    }

    @Test
    fun `home loads the line of the last ride and of a newer one`() = runTest {
        val viewModel = homeViewModel()
        assertNull(viewModel.uiState.value.lastRidePoints)
        listOf("a", "b").forEachIndexed { index, uuid ->
            val id = repository.create(NewActivity(uuid, "Ride", startedAtMs = index.toLong()))
            repository.finish(id, "Ride", RideTotals(), endedAtMs = index + 1L)
            assertEquals(id.toDouble(), viewModel.uiState.value.lastRidePoints?.single()?.latDeg)
        }
    }

    @Test
    fun `home offers recovery for an unfinished ride and records it again`() = runTest {
        val id = repository.create(NewActivity("u", "Ride", 0))
        val viewModel = homeViewModel()
        assertEquals(id, viewModel.uiState.value.recoverable?.id)

        viewModel.effects.test {
            viewModel.onEvent(HomeUiEvent.Recover(RecoveryChoice.RESUME))
            assertEquals(HomeEffect.OpenRide, awaitItem())
        }
        assertEquals(listOf("RESUME:$id", "RESUME"), controller.commands)
        assertNull(viewModel.uiState.value.recoverable)
    }

    @Test
    fun `without the location permission the unsaved ride waits, only discard works`() = runTest {
        val id = repository.create(NewActivity("u", "Morning ride", 0))
        location.isPermissionGrantedValue = false
        val viewModel = homeViewModel()
        viewModel.onEvent(HomeUiEvent.Refresh)

        viewModel.onEvent(HomeUiEvent.Recover(RecoveryChoice.RESUME))
        viewModel.onEvent(HomeUiEvent.Recover(RecoveryChoice.SAVE))
        assertEquals(emptyList(), controller.commands)
        assertEquals(id, viewModel.uiState.value.recoverable?.id)

        viewModel.onEvent(HomeUiEvent.Recover(RecoveryChoice.DISCARD))
        assertEquals(null, repository.get(id))
    }

    @Test
    fun `the unsaved ride shows its own line beside the last one`() = runTest {
        val saved = repository.create(NewActivity("saved", "Saved", 0))
        repository.finish(saved, "Saved", RideTotals(), endedAtMs = 1)
        val unsaved = repository.create(NewActivity("u", "Ride", 2))

        val state = homeViewModel().uiState.value

        assertEquals(unsaved.toDouble(), state.recoverablePoints?.single()?.latDeg)
        assertEquals(saved.toDouble(), state.lastRidePoints?.single()?.latDeg)
    }

    @Test
    fun `the ride currently recorded is never offered for recovery`() = runTest {
        repository.create(NewActivity("u", "Ride", 0))
        controller.live.value = LiveRide(status = RideStatus.RECORDING)

        val viewModel = homeViewModel()

        assertNull(viewModel.uiState.value.recoverable)
        assertTrue(viewModel.uiState.value.isRideInProgress)
    }

    @Test
    fun `home has no training goal until one is set for the active profile`() = runTest {
        val viewModel = homeViewModel()
        assertNull(viewModel.uiState.value.trainingGoal)
        assertNull(viewModel.uiState.value.trainingDashboard)
    }

    @Test
    fun `picking another bike type keeps a goal and gets its own plan for today`() = runTest {
        goals.set(TrainingGoal(1, TrainingGoalType.ENDURANCE))
        val viewModel = homeViewModel()
        assertEquals(1, viewModel.uiState.value.trainingDashboard?.todayPlan?.activityProfileId)

        bikes.setLastUsedId(2)
        assertEquals(TrainingGoalType.ENDURANCE, viewModel.uiState.value.trainingGoal?.goal)
        assertEquals(3, viewModel.uiState.value.trainingDashboard?.todayPlan?.activityProfileId)
    }

    @Test
    fun `home shows today's recommendation once a goal and plan exist`() = runTest {
        val profileId = profiles.get(1)?.id ?: error("seed profile missing")
        goals.set(TrainingGoal(profileId, TrainingGoalType.ENDURANCE))
        val today = trainingCalendar.today()
        dailyPlans.save(
            DailyPlan(
                activityProfileId = profileId,
                date = today,
                dayType = TrainingDayType.EASY,
                targetDurationS = 1_800,
                reason = PlanReason.EASY_LOW_FORM,
                generatedAtMs = 0,
            ),
        )

        val viewModel = homeViewModel()

        assertEquals(TrainingGoalType.ENDURANCE, viewModel.uiState.value.trainingGoal?.goal)
        assertEquals(TrainingTarget(30, 0), viewModel.uiState.value.trainingDashboard?.todayTarget())

        // A ride saved while Home is alive fills the ring.
        val startedAtMs = trainingCalendar.startOfDayMs(today)
        val totals = RideTotals(movingS = 1_230)
        repository.put(
            Activity(
                1, "u1", "Ride", ActivityStatus.FINISHED, startedAtMs, null, totals, startedAtMs, profileId = profileId,
            ),
        )
        assertEquals(TrainingTarget(30, 20), viewModel.uiState.value.trainingDashboard?.todayTarget())
    }

    private companion object {
        const val UPDATE_PAGE = "https://github.com/wahyurama-creator/Ridecomp/releases/tag/v0.9.2"
    }
}
