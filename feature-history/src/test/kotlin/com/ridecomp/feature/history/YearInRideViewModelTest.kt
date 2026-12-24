package com.ridecomp.feature.history

import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeShareCardFiles
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.GetYearSummaryUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ShareCardImageUseCase
import com.ridecomp.feature.history.viewmodel.YearInRideUiEvent
import com.ridecomp.feature.history.viewmodel.YearInRideViewModel
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** T22.3: "Year in Ride" recap screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class YearInRideViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val activities = FakeActivityRepository()
    private val efforts = FakeBestEffortRepository(activities)
    private val settings = FakeSettingsRepository()
    private val shareFiles = FakeShareCardFiles()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun ms(year: Int, month: Int, day: Int) =
        ZonedDateTime.of(year, month, day, 12, 0, 0, 0, jakarta).toInstant().toEpochMilli()

    private fun viewModel() = YearInRideViewModel(
        GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta }),
        ObserveRideSettingsUseCase(settings),
        ShareCardImageUseCase(shareFiles, FakeClock(ms(2026, 7, 1))),
        TestDispatcherProvider(dispatcher),
        FakeClock(ms(2026, 7, 1)),
        { jakarta },
    )

    @Test
    fun `starts on the current year's summary`() = runTest {
        activities.put(
            Activity(
                id = 1,
                uuid = "u1",
                name = "Ride",
                status = ActivityStatus.FINISHED,
                startedAtMs = ms(2026, 3, 1),
                endedAtMs = ms(2026, 3, 1),
                totals = RideTotals(distanceM = 10_000.0),
                lastCheckpointAtMs = ms(2026, 3, 1),
            ),
        )

        val viewModel = viewModel()

        assertEquals(2026, viewModel.uiState.value.summary.year)
        assertEquals(10_000.0, viewModel.uiState.value.summary.totalDistanceM)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    @Test
    fun `previous and next year events reload the summary`() = runTest {
        activities.put(
            Activity(
                id = 1,
                uuid = "u1",
                name = "Ride",
                status = ActivityStatus.FINISHED,
                startedAtMs = ms(2025, 3, 1),
                endedAtMs = ms(2025, 3, 1),
                totals = RideTotals(distanceM = 5_000.0),
                lastCheckpointAtMs = ms(2025, 3, 1),
            ),
        )
        val viewModel = viewModel()

        viewModel.onEvent(YearInRideUiEvent.PreviousYear)

        assertEquals(2025, viewModel.uiState.value.summary.year)
        assertEquals(5_000.0, viewModel.uiState.value.summary.totalDistanceM)
        assertEquals(true, viewModel.uiState.value.hasNextYear)

        viewModel.onEvent(YearInRideUiEvent.NextYear)

        assertEquals(2026, viewModel.uiState.value.summary.year)
        assertEquals(false, viewModel.uiState.value.hasNextYear)
    }

    @Test
    fun `share event starts capturing the card`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(YearInRideUiEvent.Share)

        assertEquals(true, viewModel.uiState.value.isSharing)
    }

    @Test
    fun `next year does not go past the current year`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(YearInRideUiEvent.NextYear)

        assertEquals(2026, viewModel.uiState.value.summary.year)
    }

    @Test
    fun `a failed load is shown, not crashed on`() = runTest {
        val standard = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(standard)
        val viewModel = YearInRideViewModel(
            GetYearSummaryUseCase(FailingActivityYearRepository(), efforts, FakeClock(ms(2026, 7, 1)), { jakarta }),
            ObserveRideSettingsUseCase(settings),
            ShareCardImageUseCase(shareFiles, FakeClock(ms(2026, 7, 1))),
            TestDispatcherProvider(standard),
            FakeClock(ms(2026, 7, 1)),
            { jakarta },
        )

        advanceUntilIdle()

        assertEquals(true, viewModel.uiState.value.isLoadFailed)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    @Test
    fun `a slow earlier year load never overwrites a faster later one`() = runTest {
        val standard = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(standard)
        activities.put(
            Activity(
                id = 1,
                uuid = "u1",
                name = "Ride",
                status = ActivityStatus.FINISHED,
                startedAtMs = ms(2025, 3, 1),
                endedAtMs = ms(2025, 3, 1),
                totals = RideTotals(distanceM = 5_000.0),
                lastCheckpointAtMs = ms(2025, 3, 1),
            ),
        )
        val slowRepository = DelayedFirstCallActivityYearRepository(activities)
        val viewModel = YearInRideViewModel(
            GetYearSummaryUseCase(slowRepository, efforts, FakeClock(ms(2026, 7, 1)), { jakarta }),
            ObserveRideSettingsUseCase(settings),
            ShareCardImageUseCase(shareFiles, FakeClock(ms(2026, 7, 1))),
            TestDispatcherProvider(standard),
            FakeClock(ms(2026, 7, 1)),
            { jakarta },
        )
        advanceUntilIdle()

        viewModel.onEvent(YearInRideUiEvent.PreviousYear)
        runCurrent() // lets the 2025 load start and reach its `delay`, so cancelling it below is mid-flight
        viewModel.onEvent(YearInRideUiEvent.PreviousYear)
        advanceUntilIdle()

        assertEquals(2024, viewModel.uiState.value.summary.year)
    }

    private class FailingActivityYearRepository : ActivityYearRepository {
        override suspend fun finishedBetween(startMs: Long, endMs: Long): List<Activity> = error("DB query failed")
    }

    private class DelayedFirstCallActivityYearRepository(private val real: ActivityYearRepository) :
        ActivityYearRepository {
        private var callCount = 0

        override suspend fun finishedBetween(startMs: Long, endMs: Long): List<Activity> {
            callCount++
            if (callCount == 2) delay(1_000)
            return real.finishedBetween(startMs, endMs)
        }
    }
}
