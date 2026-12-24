package com.ridecomp.feature.history

import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.StravaUpload
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeStravaUploadRepository
import com.ridecomp.core.usecase.ObserveHistoryCountUseCase
import com.ridecomp.core.usecase.ObserveHistoryPageUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveMonthTotalsUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveRidesOnStravaUseCase
import com.ridecomp.feature.history.viewmodel.HistoryUiEvent
import com.ridecomp.feature.history.viewmodel.HistoryViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** The ride list (T1.13): pages and the Strava mark. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryListViewModelTest {
    private val repository = FakeActivityRepository()
    private val settings = FakeSettingsRepository()
    private val stravaUploads = FakeStravaUploadRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `history loads 20 rides then more on demand`() = runTest {
        (1L..45L).forEach { startedAt ->
            val id = repository.create(NewActivity("u$startedAt", "Ride $startedAt", startedAt))
            repository.finish(id, "Ride $startedAt", RideTotals(distanceM = 1_000.0), startedAt + 1_000)
        }
        val viewModel = HistoryViewModel(
            ObserveHistoryPageUseCase(repository),
            ObserveHistoryCountUseCase(repository),
            ObserveRideSettingsUseCase(settings),
            ObserveMonthTotalsUseCase(repository, FakeClock()),
            FakeClock(),
            ObserveRidesOnStravaUseCase(stravaUploads),
            ObserveMapTilesUseCase(FakeNetworkStatusSource(), settings, FakeOfflineMapRepository()),
        )
        stravaUploads.save(StravaUpload(3, StravaUploadState.DONE, 1, 2))
        stravaUploads.save(StravaUpload(4, StravaUploadState.QUEUED))

        assertEquals(setOf(3L), viewModel.uiState.value.onStrava)
        assertEquals(20, viewModel.uiState.value.rides.size)
        assertEquals(45L, viewModel.uiState.value.rides.first().startedAtMs)
        viewModel.onEvent(HistoryUiEvent.LoadMore)
        viewModel.onEvent(HistoryUiEvent.LoadMore)
        viewModel.onEvent(HistoryUiEvent.LoadMore)

        assertEquals(45, viewModel.uiState.value.rides.size)
        assertTrue(!viewModel.uiState.value.hasMore)
    }
}
