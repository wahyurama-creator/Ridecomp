package com.ridecomp.feature.history

import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDailyPlanRepository
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.FakeExportFileStore
import com.ridecomp.core.testing.FakeExportedFileHandler
import com.ridecomp.core.testing.FakeGuideRepository
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakePressureSource
import com.ridecomp.core.testing.FakeProfileRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeStravaAccountStore
import com.ridecomp.core.testing.FakeStravaApi
import com.ridecomp.core.testing.FakeStravaUploadRepository
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.FakeTrainingGoalRepository
import com.ridecomp.core.testing.FakeTrainingRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.AnalysisSectionKind
import com.ridecomp.core.usecase.AnalysisStatKind
import com.ridecomp.core.usecase.BadgeBook
import com.ridecomp.core.usecase.ContinueFinishedRideUseCase
import com.ridecomp.core.usecase.ContinueSavedRideUseCase
import com.ridecomp.core.usecase.DeleteActivityUseCase
import com.ridecomp.core.usecase.DismissTipUseCase
import com.ridecomp.core.usecase.EstimateFtpUseCase
import com.ridecomp.core.usecase.ExportActivityUseCase
import com.ridecomp.core.usecase.ExportFitUseCase
import com.ridecomp.core.usecase.ExportGpxUseCase
import com.ridecomp.core.usecase.GenerateDailyPlanUseCase
import com.ridecomp.core.usecase.GetComparableRidesUseCase
import com.ridecomp.core.usecase.GetGhostCandidatesUseCase
import com.ridecomp.core.usecase.GetLapsUseCase
import com.ridecomp.core.usecase.GetRideRewardsUseCase
import com.ridecomp.core.usecase.HasBarometerUseCase
import com.ridecomp.core.usecase.LoadActivityAnalysisUseCase
import com.ridecomp.core.usecase.LoadRideChartUseCase
import com.ridecomp.core.usecase.LoadRouteTimelineUseCase
import com.ridecomp.core.usecase.LoadWorkoutResultUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveBadgesUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveCanContinueRideUseCase
import com.ridecomp.core.usecase.ObserveEventsUseCase
import com.ridecomp.core.usecase.ObserveGuideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveProfileUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveStravaStatusUseCase
import com.ridecomp.core.usecase.ObserveStravaUploadUseCase
import com.ridecomp.core.usecase.QueueStravaUploadUseCase
import com.ridecomp.core.usecase.RecomputeTrainingUseCase
import com.ridecomp.core.usecase.SaveActivityFileUseCase
import com.ridecomp.core.usecase.SaveRideAsRouteUseCase
import com.ridecomp.core.usecase.ShareActivityFileUseCase
import com.ridecomp.core.usecase.StravaUploadRequests
import com.ridecomp.core.usecase.SuggestExportFileNameUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiState
import com.ridecomp.feature.history.viewmodel.ActivityDetailUseCases
import com.ridecomp.feature.history.viewmodel.ActivityDetailViewModel
import com.ridecomp.feature.history.viewmodel.ActivityStravaUseCases
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** The ride detail with fakes behind it. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ActivityDetailTestBase {
    protected val dispatcher = UnconfinedTestDispatcher()
    protected val repository = FakeActivityRepository()
    protected val routeRepository = FakeRouteRepository()
    protected val saveAsRoute =
        SaveRideAsRouteUseCase(repository, routeRepository, FakeClock(), TestDispatcherProvider(dispatcher))
    protected val getComparable = GetComparableRidesUseCase(
        repository,
        routeRepository,
        GetGhostCandidatesUseCase(routeRepository, repository, LoadRouteTimelineUseCase(repository)),
    )
    protected val settings = FakeSettingsRepository()
    protected val handler = FakeExportedFileHandler()
    protected val store = FakeExportFileStore()
    protected val profiles = FakeProfileRepository()
    protected val guide = FakeGuideRepository()
    protected val bikes =
        FakeBikeRepository(listOf(Bike(1, "Strattos", profileId = 1), Bike(2, "Lipat", profileId = 1)))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    protected val stravaStore = FakeStravaAccountStore()
    protected val stravaUploads = FakeStravaUploadRepository()
    private val strava = ActivityStravaUseCases(
        ObserveStravaStatusUseCase(stravaStore, FakeStravaApi.SETUP),
        ObserveStravaUploadUseCase(stravaUploads),
        QueueStravaUploadUseCase(stravaUploads, repository, StravaUploadRequests(), FakeClock()),
    )
    protected val controller = FakeRideController()
    protected val clock = FakeClock(nowMs = 0)
    protected val location = FakeLocationSource()
    private val canContinue = ObserveCanContinueRideUseCase(repository, stravaUploads, controller, clock)
    private val continueSaved = ContinueSavedRideUseCase(
        canContinue,
        location,
        FakeActivityAnalysisRepository(repository),
        ContinueFinishedRideUseCase(controller),
        RecordingLogger(),
    )

    protected suspend fun savedRide(startedAt: Long): Long {
        val id = repository.create(NewActivity("u$startedAt", "Ride $startedAt", startedAt))
        repository.finish(id, "Ride $startedAt", RideTotals(distanceM = 1_000.0, movingS = 200), startedAt + 1_000)
        return id
    }

    protected val badges = FakeBadgeRepository(repository)
    private val calendar = TrainingCalendar(FakeClock())
    private val events = FakeEvents(calendar).book
    protected val badgeBook =
        BadgeBook(badges, events, FakeCities(calendar).book, calendar, TestDispatcherProvider(dispatcher))

    private val getRewards = GetRideRewardsUseCase(
        ObserveBadgesUseCase(
            badges,
            FakeBikeRepository(),
            ObserveEventsUseCase(events, calendar, TestDispatcherProvider(dispatcher)),
            FakeCities(calendar).book,
            calendar,
            TestDispatcherProvider(dispatcher),
        ),
        badgeBook,
        badges,
    )

    protected fun deleteActivityUseCase(): DeleteActivityUseCase = DeleteActivityUseCase(
        repository,
        RecomputeTrainingUseCase(
            FakeTrainingRepository(repository),
            TrainingCalendar(FakeClock()),
            TestDispatcherProvider(dispatcher),
        ),
        GenerateDailyPlanUseCase(
            FakeActivityProfileRepository(),
            FakeTrainingGoalRepository(),
            FakeTrainingRepository(repository),
            FakeDailyPlanRepository(),
            repository,
            TrainingCalendar(FakeClock()),
        ),
        badgeBook,
    )

    protected val terrain = FakeTerrainSource()
    protected val elevation = FakeElevationPackRepository()

    protected fun ActivityDetailUiState.ascent(): Double? = sections.single { it.kind == AnalysisSectionKind.ELEVATION }
        .stats.first { it.kind == AnalysisStatKind.ASCENT }.value

    protected fun detailViewModel(id: Long): ActivityDetailViewModel {
        val export = ExportActivityUseCase(
            ExportFitUseCase(repository, store, FakeClock(), ZoneOffset.UTC, FakeActivityProfileRepository()),
            ExportGpxUseCase(repository, store, ZoneOffset.UTC),
        )
        val useCases = ActivityDetailUseCases(
            observeActivity = ObserveActivityUseCase(repository),
            getLaps = GetLapsUseCase(repository),
            loadAnalysis = LoadActivityAnalysisUseCase(
                LoadRideChartUseCase(repository),
                repository,
                profiles,
                EstimateFtpUseCase(profiles, FakeBestEffortRepository(repository), guide, FakeClock()),
                FakeClock(),
            ),
            observeSettings = ObserveRideSettingsUseCase(settings),
            observeProfile = ObserveProfileUseCase(profiles),
            share = ShareActivityFileUseCase(export, handler),
            save = SaveActivityFileUseCase(export, handler),
            suggestName = SuggestExportFileNameUseCase(repository, ZoneOffset.UTC),
            delete = deleteActivityUseCase(),
            observeMapTiles = ObserveMapTilesUseCase(FakeNetworkStatusSource(), settings, FakeOfflineMapRepository()),
            observeGuide = ObserveGuideUseCase(guide),
            dismissTip = DismissTipUseCase(guide),
            // The test phone has no barometer: climbing is shown as an estimate (D-148).
            hasBarometer = HasBarometerUseCase(FakePressureSource()),
            saveAsRoute = saveAsRoute,
            loadWorkoutResult = LoadWorkoutResultUseCase(repository),
            getComparable = getComparable,
            observeClimbData = observeClimbData(elevation, dispatcher),
            recalculateClimb = recalculateClimb(repository, terrain, dispatcher),
            observeCanContinue = canContinue,
            continueSaved = continueSaved,
            badges = badgeBook,
            getRewards = getRewards,
            observeBikes = ObserveBikeChoiceUseCase(bikes),
        )
        return ActivityDetailViewModel(id, useCases, strava, TestDispatcherProvider(dispatcher))
    }
}
