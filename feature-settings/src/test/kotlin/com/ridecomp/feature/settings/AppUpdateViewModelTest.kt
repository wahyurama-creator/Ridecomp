package com.ridecomp.feature.settings

import com.ridecomp.core.testing.FakeAppInfoSource
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEventRepository
import com.ridecomp.core.testing.FakeReleaseSource
import com.ridecomp.core.testing.FakeUpdateRepository
import com.ridecomp.core.usecase.CheckForUpdateUseCase
import com.ridecomp.core.usecase.ObserveEventsOnUseCase
import com.ridecomp.core.usecase.ObserveUpdateSettingsUseCase
import com.ridecomp.core.usecase.SetAutoUpdateCheckUseCase
import com.ridecomp.core.usecase.SetEventsOnUseCase
import com.ridecomp.feature.settings.viewmodel.AppUpdateUiEvent
import com.ridecomp.feature.settings.viewmodel.AppUpdateUseCases
import com.ridecomp.feature.settings.viewmodel.AppUpdateViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest {
    private val updates = FakeUpdateRepository()
    private val events = FakeEventRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): AppUpdateViewModel {
        val app = FakeAppInfoSource("0.15.0")
        return AppUpdateViewModel(
            AppUpdateUseCases(
                ObserveUpdateSettingsUseCase(updates, app),
                SetAutoUpdateCheckUseCase(updates),
                CheckForUpdateUseCase(updates, FakeReleaseSource(), app, FakeClock()),
                ObserveEventsOnUseCase(events),
                SetEventsOnUseCase(events),
            ),
        )
    }

    @Test
    fun `the events are switched on their own`() {
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.areEventsOn)

        viewModel.onEvent(AppUpdateUiEvent.SetEventsOn(false))

        assertFalse(viewModel.uiState.value.areEventsOn)
        assertFalse(events.isOn.value)
        assertEquals(true, viewModel.uiState.value.settings?.isAutoCheckEnabled)
    }

    @Test
    fun `events switched off on home are off here`() {
        events.isOn.value = false

        assertFalse(viewModel().uiState.value.areEventsOn)
    }
}
