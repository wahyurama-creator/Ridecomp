package com.ridecomp.feature.history

import app.cash.turbine.test
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.feature.history.viewmodel.ActivityDetailEffect
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiEvent
import com.ridecomp.feature.history.viewmodel.FileMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest

/** "Lanjutkan ride ini" on the ride detail (T37.3). */
@OptIn(ExperimentalCoroutinesApi::class)
class ActivityDetailContinueTest : ActivityDetailTestBase() {
    private suspend fun rideSavedJustNow(): Long {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        clock.setWallClock(FakeClock.DEFAULT_START_MS + 2_000)
        return id
    }

    @Test
    fun `continuing opens the ride page once the ride records`() = runTest {
        val id = rideSavedJustNow()
        val viewModel = detailViewModel(id)
        assertTrue(viewModel.uiState.value.canContinue)

        viewModel.effects.test {
            viewModel.onEvent(ActivityDetailUiEvent.ContinueRide)
            assertTrue(viewModel.uiState.value.isWorking)
            expectNoEvents()

            controller.live.value = LiveRide(status = RideStatus.RECORDING)
            assertEquals(ActivityDetailEffect.Continued, awaitItem())
        }
        assertEquals(ActivityStatus.PAUSED, repository.get(id)?.status)
        assertFalse(viewModel.uiState.value.canContinue)
    }

    @Test
    fun `an old ride has no menu, and a page left open too long says so`() = runTest {
        val id = rideSavedJustNow()
        val viewModel = detailViewModel(id)
        clock.setWallClock(FakeClock.DEFAULT_START_MS + 1_000 + RecordingConfig.CONTINUE_WINDOW_MS + 1)

        viewModel.onEvent(ActivityDetailUiEvent.ContinueRide)

        assertEquals(FileMessage.CONTINUE_NOT_ALLOWED, viewModel.uiState.value.message)
        assertEquals(ActivityStatus.FINISHED, repository.get(id)?.status)
        assertFalse(detailViewModel(id).uiState.value.canContinue)
    }

    @Test
    fun `a ride that does not record in time is reported`() = runTest {
        val viewModel = detailViewModel(rideSavedJustNow())

        viewModel.onEvent(ActivityDetailUiEvent.ContinueRide)
        advanceTimeBy(RecordingConfig.CONTINUE_TIMEOUT_MS + 1)

        assertEquals(FileMessage.CONTINUE_FAILED, viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.isWorking)
    }
}
