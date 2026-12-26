package com.ridecomp.feature.settings

import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.DeviceCapabilitySource
import com.ridecomp.core.testing.FakeDeviceCapabilitySource
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.GetMapDetailAdviceUseCase
import com.ridecomp.core.usecase.ObserveMapStutterUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.feature.settings.viewmodel.MapDetailSign
import com.ridecomp.feature.settings.viewmodel.MapDetailUiEvent
import com.ridecomp.feature.settings.viewmodel.MapDetailUiState
import com.ridecomp.feature.settings.viewmodel.MapDetailViewModel
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MapDetailViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val settings = FakeSettingsRepository()
    private val device = FakeDeviceCapabilitySource()
    private val logger = RecordingLogger()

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
            ObserveMapStutterUseCase(settings),
            logger,
        )

    /** [save] decides when and whether the page's change is stored. */
    private fun repository(save: suspend (store: suspend () -> Unit) -> Unit) =
        object : SettingsRepository by settings {
            override suspend fun changeMapStutter(detail: MapDetailChoice?, change: (MapStutter) -> MapStutter) =
                save { settings.changeMapStutter(detail, change) }
        }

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
    fun `battery saver lowers automatic when the page is in front again`() = runTest {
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
        val slow = repository { store ->
            delay(if (saves++ == 0) SLOW_MS else 1)
            store()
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
    fun `a failed save is logged and shows what is stored, and a later tap still works`() = runTest(dispatcher) {
        var isDiskFull = true
        val viewModel = viewModel(
            settings = repository { store -> if (isDiskFull) error("disk full") else store() },
        )

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.OFF))
        assertEquals(MapDetailChoice.AUTO, viewModel.state.choice)
        assertEquals(1, logger.entries.count { it.level == RecordingLogger.Level.ERROR })

        isDiskFull = false
        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.OFF))
        assertEquals(MapDetailChoice.OFF, viewModel.state.choice)
        assertEquals(MapDetailChoice.OFF, stored())

        // Back to what was stored last, not to what the page opened with.
        isDiskFull = true
        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.LIGHT))
        assertEquals(MapDetailChoice.OFF, viewModel.state.choice)
    }

    @Test
    fun `a failed save does not undo a newer tap`() = runTest(dispatcher) {
        var saves = 0
        val viewModel = viewModel(
            settings = repository { store ->
                val isFirst = saves++ == 0
                delay(SLOW_MS)
                if (isFirst) error("disk full")
                store()
            },
        )

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.LIGHT))
        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.OFF))
        advanceTimeBy(SLOW_MS + 1)
        assertEquals(MapDetailChoice.OFF, viewModel.state.choice)
        advanceUntilIdle()

        assertEquals(MapDetailChoice.OFF, viewModel.state.choice)
        assertEquals(MapDetailChoice.OFF, stored())
    }

    @Test
    fun `leaving the page at once keeps the running save and the tap waiting behind it`() = runTest(dispatcher) {
        val slow = repository { store ->
            delay(SLOW_MS)
            store()
        }
        listOf(listOf(MapDetail.OFF), listOf(MapDetail.OFF, MapDetail.LIGHT)).forEach { taps ->
            store(MapDetailChoice.AUTO)
            val viewModel = viewModel(settings = slow)

            taps.forEach { viewModel.onEvent(MapDetailUiEvent.Pick(it)) }
            viewModel.viewModelScope.cancel()
            advanceUntilIdle()

            assertEquals(MapDetailChoice.of(taps.last()), stored())
        }
    }

    @Test
    fun `switching off keeps the level of this moment, also when battery saver changed unseen`() = runTest {
        val viewModel = viewModel()
        device.isPowerSave = true

        viewModel.onEvent(MapDetailUiEvent.Automatic(isOn = false))

        assertEquals(MapDetailChoice.OFF, stored())
        assertEquals(MapDetailChoice.OFF, viewModel.state.choice)
        assertEquals(MapDetail.OFF, viewModel.state.shown)
    }

    @Test
    fun `a failed refresh keeps the memory that was read, so the question stays`() = runTest {
        var isBroken = false
        val flaky = object : DeviceCapabilitySource by device {
            override fun totalRamBytes(): Long = if (isBroken) error("no service") else device.totalRamBytes()
        }
        val viewModel = viewModel(device = flaky)
        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.FULL))
        val before = viewModel.state

        isBroken = true
        viewModel.onEvent(MapDetailUiEvent.Resumed)

        assertEquals(before, viewModel.state)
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

    @Test
    fun `going lighter is stored at once, without a question`() = runTest {
        listOf(MapDetail.LIGHT, MapDetail.OFF).forEach { lighter ->
            store(MapDetailChoice.FULL)
            settings.mapStutter.value = MapStutter().found(MapDetail.FULL)
            val viewModel = viewModel()

            viewModel.onEvent(MapDetailUiEvent.Pick(lighter))

            assertNull(viewModel.state.asked)
            assertEquals(MapDetailChoice.of(lighter), stored())
            assertNull(settings.mapStutter.value.asking)
        }
    }

    @Test
    fun `what was seen to stutter beats the memory of the phone`() = runTest {
        phoneOf(8)
        val viewModel = viewModel()
        assertEquals(MapDetailSign.SUITED, viewModel.state.signOf(MapDetail.FULL))

        settings.mapStutter.value = MapStutter(setOf(MapDetail.FULL, MapDetail.OFF))

        assertEquals(MapDetailSign.STUTTERED, viewModel.state.signOf(MapDetail.FULL))
        assertEquals(MapDetailSign.STUTTERED, viewModel.state.signOf(MapDetail.OFF))
        assertEquals(MapDetailSign.SUITED, viewModel.state.signOf(MapDetail.MEDIUM))
        phoneOf(4)
        assertEquals(MapDetailSign.HEAVY, viewModel().state.signOf(MapDetail.MEDIUM))
    }

    @Test
    fun `a level that stuttered is asked about again although the memory is enough`() = runTest {
        phoneOf(8)
        store(MapDetailChoice.OFF)
        settings.mapStutter.value = MapStutter(setOf(MapDetail.FULL, MapDetail.OFF))
        val viewModel = viewModel()

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.FULL))
        assertEquals(MapDetail.FULL, viewModel.state.asked)
        assertEquals(MapDetailChoice.OFF, stored())
        viewModel.onEvent(MapDetailUiEvent.ConfirmPick)
        assertEquals(MapDetailChoice.FULL, stored())

        // Nothing is lighter than areas only, so there is nothing to warn about.
        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.OFF))
        assertNull(viewModel.state.asked)
    }

    @Test
    fun `automatic keeps the answer about the level it gives`() = runTest {
        store(MapDetailChoice.LIGHT)
        settings.mapStutter.value = MapStutter(setOf(MapDetail.LIGHT), kept = MapDetail.LIGHT)
        val viewModel = viewModel()

        viewModel.onEvent(MapDetailUiEvent.Automatic(isOn = true))
        assertEquals(MapDetail.LIGHT, settings.mapStutter.value.kept)

        viewModel.onEvent(MapDetailUiEvent.Pick(MapDetail.OFF))
        assertNull(settings.mapStutter.value.kept)
    }

    /** So it opens on a phone whose maps are too heavy (T27.7). */
    @Test
    fun `the page has no live map`() {
        val page = File("src/main/kotlin/com/ridecomp/feature/settings/ui").listFiles().orEmpty()
            .filter { it.name.startsWith("MapDetail") || it.name.startsWith("MapPreview") }

        assertTrue(page.size >= PAGE_FILES)
        page.forEach { file ->
            assertFalse(Regex("RouteMap|PlannerMap|HeatmapScreen|maplibre").containsMatchIn(file.readText()), file.name)
        }
    }

    private companion object {
        const val PAGE_FILES = 3
        const val SLOW_MS = 500L
    }
}
