package com.ridecomp.feature.settings

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.DeviceCapabilitySource
import com.ridecomp.core.testing.FakeDeviceCapabilitySource
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.GetMapDetailAdviceUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.feature.settings.viewmodel.MapDetailUiEvent
import com.ridecomp.feature.settings.viewmodel.MapDetailUiState
import com.ridecomp.feature.settings.viewmodel.MapDetailViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MapDetailViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val settings = FakeSettingsRepository()
    private val device = FakeDeviceCapabilitySource()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(settings: SettingsRepository = this.settings, device: DeviceCapabilitySource = this.device) =
        MapDetailViewModel(
            ObserveRideSettingsUseCase(settings),
            GetMapDetailAdviceUseCase(device, TestDispatcherProvider(dispatcher), RecordingLogger()),
            SetMapDetailUseCase(settings),
        )

    private suspend fun stored() = settings.getRideSettings().mapDetail

    private suspend fun store(choice: MapDetailChoice) =
        settings.saveRideSettings(settings.getRideSettings().copy(mapDetail = choice))

    private val MapDetailViewModel.state: MapDetailUiState get() = uiState.value

    private fun phoneOf(ramGb: Int) {
        device.ramBytes = ramGb.toLong() shl 30
    }

    @Test
    fun `automatic shows the level of this phone, switching off keeps it and on follows the phone again`() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.state.isAutomatic)
        assertEquals(MapDetail.LIGHT, viewModel.state.shown)

        viewModel.onEvent(MapDetailUiEvent.Automatic(isOn = false))
        assertFalse(viewModel.state.isAutomatic)
        assertEquals(MapDetailChoice.LIGHT, stored())

        viewModel.onEvent(MapDetailUiEvent.Automatic(isOn = true))
        assertTrue(viewModel.state.isAutomatic)
        assertEquals(MapDetailChoice.AUTO, stored())
    }

    @Test
    fun `battery saver lowers automatic, also when it changes while the page is open`() = runTest {
        val viewModel = viewModel()
        device.isPowerSave = true
        viewModel.onEvent(MapDetailUiEvent.Resumed)
        assertEquals(MapDetail.OFF, viewModel.state.shown)

        viewModel.onEvent(MapDetailUiEvent.Automatic(isOn = false))
        assertEquals(MapDetailChoice.OFF, stored())
    }

    @Test
    fun `a suited level is saved at once and turns automatic off`() = runTest {
        phoneOf(6)
        MapDetail.entries.forEach { detail ->
            store(MapDetailChoice.AUTO)
            val viewModel = viewModel()

            viewModel.onEvent(MapDetailUiEvent.Pick(detail))

            assertNull(viewModel.state.asked, "$detail")
            assertEquals(detail, viewModel.state.shown)
            assertFalse(viewModel.state.isAutomatic)
            assertEquals(MapDetailChoice.of(detail), stored())
        }
    }

    @Test
    fun `a 4 GB phone is asked about medium and full only`() = runTest {
        val asked = MapDetail.entries.filter { detail ->
            store(MapDetailChoice.AUTO)
            val viewModel = viewModel()
            viewModel.onEvent(MapDetailUiEvent.Pick(detail))
            viewModel.state.asked == detail
        }

        assertEquals(listOf(MapDetail.MEDIUM, MapDetail.FULL), asked)
    }

    @Test
    fun `a heavy level shows while asked, and is saved only when confirmed`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.FULL))
        assertEquals(MapDetail.FULL, viewModel.state.shown)
        assertTrue(viewModel.state.isAutomatic)
        assertEquals(MapDetailChoice.AUTO, stored())

        viewModel.onEvent(MapDetailUiEvent.ConfirmPick)
        assertNull(viewModel.state.asked)
        assertFalse(viewModel.state.isAutomatic)
        assertEquals(MapDetail.FULL, viewModel.state.shown)
        assertEquals(MapDetailChoice.FULL, stored())
    }

    @Test
    fun `cancelling a heavy level goes back to what was saved`() = runTest {
        listOf(
            MapDetailChoice.AUTO to MapDetail.LIGHT,
            MapDetailChoice.OFF to MapDetail.OFF,
        ).forEach { (choice, level) ->
            store(choice)
            val viewModel = viewModel()

            viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.MEDIUM))
            viewModel.onEvent(MapDetailUiEvent.DismissPick)

            assertNull(viewModel.state.asked)
            assertEquals(level, viewModel.state.shown)
            assertEquals(choice, viewModel.state.choice)
            assertEquals(choice, stored())
        }
    }

    @Test
    fun `the level in use asks nothing, another heavy one asks again`() = runTest {
        store(MapDetailChoice.FULL)
        val viewModel = viewModel()

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.FULL))
        assertNull(viewModel.state.asked)

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.MEDIUM))
        assertEquals(MapDetail.MEDIUM, viewModel.state.asked)
    }

    @Test
    fun `a page opened again after rotation still asks`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.FULL))

        // The view model outlives the rotation; the new page only says it is in front.
        viewModel.onEvent(MapDetailUiEvent.Resumed)

        assertEquals(MapDetail.FULL, viewModel.state.asked)
    }

    @Test
    fun `quick taps end on the last level, also when an earlier one takes longer to store`() = runTest(dispatcher) {
        phoneOf(8)
        var saves = 0
        val slow = object : SettingsRepository by settings {
            override suspend fun saveRideSettings(settings: RideSettings) {
                delay(if (saves++ == 0) SLOW_MS else 1)
                this@MapDetailViewModelTest.settings.saveRideSettings(settings)
            }
        }
        val viewModel = viewModel(settings = slow)

        listOf(MapDetail.FULL, MapDetail.OFF, MapDetail.MEDIUM, MapDetail.LIGHT)
            .forEach { viewModel.onEvent(MapDetailUiEvent.Pick(it)) }
        assertEquals(MapDetail.LIGHT, viewModel.state.shown)
        advanceUntilIdle()

        assertEquals(MapDetailChoice.LIGHT, stored())
        assertEquals(MapDetail.LIGHT, viewModel.state.shown)
    }

    @Test
    fun `the example starts on the app theme, and its theme and the level change apart`() = runTest {
        val viewModel = viewModel()
        val before = settings.getRideSettings()
        assertTrue(viewModel.state.isPreviewDark(isAppDark = true))
        assertFalse(viewModel.state.isPreviewDark(isAppDark = false))

        viewModel.onEvent(MapDetailUiEvent.PreviewTheme(isDark = false))
        assertFalse(viewModel.state.isPreviewDark(isAppDark = true))
        assertEquals(MapDetail.LIGHT, viewModel.state.shown)
        assertEquals(before, settings.getRideSettings())

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.OFF))
        assertFalse(viewModel.state.isPreviewDark(isAppDark = true))
    }

    @Test
    fun `without the memory of the phone every level can be picked and none is judged`() = runTest {
        val broken = object : DeviceCapabilitySource by device {
            override fun totalRamBytes(): Long = error("no service")
        }
        val viewModel = viewModel(device = broken)
        assertEquals(MapDetail.OFF, viewModel.state.shown)

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.FULL))

        assertNull(viewModel.state.asked)
        assertNull(viewModel.state.advice?.isSuited(MapDetail.FULL))
        assertEquals(MapDetailChoice.FULL, stored())
    }

    private companion object {
        const val SLOW_MS = 500L
    }
}
