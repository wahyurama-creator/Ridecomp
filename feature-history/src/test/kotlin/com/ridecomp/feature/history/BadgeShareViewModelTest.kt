package com.ridecomp.feature.history

import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeShareCardFiles
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.ShareCardImageUseCase
import com.ridecomp.feature.history.viewmodel.BadgeShareUiEvent
import com.ridecomp.feature.history.viewmodel.BadgeShareUiState
import com.ridecomp.feature.history.viewmodel.BadgeShareViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/** The card of a badge (T39.4). */
@OptIn(ExperimentalCoroutinesApi::class)
class BadgeShareViewModelTest {
    private val viewModel = BadgeShareViewModel(
        ShareCardImageUseCase(FakeShareCardFiles(), FakeClock()),
        TestDispatcherProvider(UnconfinedTestDispatcher()),
    )

    @Test
    fun `the picture is made only after the tap on share`() {
        viewModel.onEvent(BadgeShareUiEvent.FormatPicked(ShareFormat.SQUARE))
        assertEquals(BadgeShareUiState(ShareFormat.SQUARE, isSharing = false), viewModel.uiState.value)

        viewModel.onEvent(BadgeShareUiEvent.Share)

        assertEquals(BadgeShareUiState(ShareFormat.SQUARE, isSharing = true), viewModel.uiState.value)
    }

    @Test
    fun `a picture that could not be made is said, and can be tried again`() {
        viewModel.onEvent(BadgeShareUiEvent.Share)
        viewModel.onEvent(BadgeShareUiEvent.CaptureFailed)
        assertEquals(BadgeShareUiState(isSharing = false, isFailed = true), viewModel.uiState.value)

        viewModel.onEvent(BadgeShareUiEvent.Share)

        assertEquals(BadgeShareUiState(isSharing = true, isFailed = false), viewModel.uiState.value)
    }

    @Test
    fun `a sheet that was closed does not share by itself or show an old error when it opens again`() {
        viewModel.onEvent(BadgeShareUiEvent.Share)
        viewModel.onEvent(BadgeShareUiEvent.Closed)
        assertEquals(BadgeShareUiState(), viewModel.uiState.value)

        viewModel.onEvent(BadgeShareUiEvent.Share)
        viewModel.onEvent(BadgeShareUiEvent.CaptureFailed)
        viewModel.onEvent(BadgeShareUiEvent.Closed)
        assertEquals(BadgeShareUiState(), viewModel.uiState.value)
    }
}
