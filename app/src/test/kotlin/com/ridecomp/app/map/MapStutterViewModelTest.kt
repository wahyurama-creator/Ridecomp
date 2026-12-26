package com.ridecomp.app.map

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.engine.map.MapStutterOffer
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.usecase.KeepMapDetailUseCase
import com.ridecomp.core.usecase.ObserveMapStutterOfferUseCase
import com.ridecomp.core.usecase.ReportMapStutterUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.ui.map.MapLabelLevel
import com.ridecomp.ui.map.MapMotionListener
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MapStutterViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val settings = FakeSettingsRepository()
    private val rides = FakeRideController()
    private val logger = RecordingLogger()
    private var nowNanos = 0L

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(settings: SettingsRepository = this@MapStutterViewModelTest.settings) =
        MapStutterViewModel(
            ObserveMapStutterOfferUseCase(settings, rides),
            ReportMapStutterUseCase(settings),
            SetMapDetailUseCase(settings),
            KeepMapDetailUseCase(settings),
            logger,
        ).also { viewModel -> backgroundScope.launch(dispatcher) { viewModel.offer.collect {} } }

    /** Eleven seconds of movement at [gapMs] per picture. */
    private fun MapMotionListener.move(gapMs: Long) {
        onMoveStarted()
        repeat((MOVE_MS / gapMs).toInt()) {
            nowNanos += gapMs * NANOS_PER_MS
            onFrame(nowNanos)
        }
        onMoveEnded()
    }

    @Test
    fun `a stuttering map is offered the lighter level, and switching saves it as the rider's choice`() = runTest {
        val viewModel = viewModel()
        val map = viewModel.onShown(MapLabelLevel.LIGHT)
        assertEquals(MapDetailChoice.AUTO, settings.getRideSettings().mapDetail)

        map.move(gapMs = 33)
        val offer = MapStutterOffer(MapDetail.LIGHT, MapDetail.OFF)
        assertEquals(offer, viewModel.offer.value)
        // Only offered: the level stays until the rider answers.
        assertEquals(MapDetailChoice.AUTO, settings.getRideSettings().mapDetail)

        viewModel.onSwitch(offer)
        assertNull(viewModel.offer.value)
        assertEquals(MapDetailChoice.OFF, settings.getRideSettings().mapDetail)
    }

    @Test
    fun `a smooth map offers nothing`() = runTest {
        val viewModel = viewModel()

        viewModel.onShown(MapLabelLevel.FULL).move(gapMs = 17)

        assertNull(viewModel.offer.value)
        assertEquals(MapStutter(), settings.mapStutter.value)
    }

    @Test
    fun `keeping the level ends the offers for it`() = runTest {
        val viewModel = viewModel()
        val map = viewModel.onShown(MapLabelLevel.FULL)
        map.move(gapMs = 33)

        viewModel.onKeep(MapStutterOffer(MapDetail.FULL, MapDetail.LIGHT))
        map.move(gapMs = 33)

        assertNull(viewModel.offer.value)
        assertEquals(MapDetail.FULL, settings.mapStutter.value.kept)
        assertEquals(MapDetailChoice.AUTO, settings.getRideSettings().mapDetail)
    }

    @Test
    fun `stutter during a ride is offered at the next map after it`() = runTest {
        val viewModel = viewModel()
        rides.live.value = LiveRide(status = RideStatus.RECORDING)
        val rideMap = viewModel.onShown(MapLabelLevel.MEDIUM)
        rideMap.move(gapMs = 33)
        assertNull(viewModel.offer.value)

        rideMap.onHidden()
        rides.live.value = LiveRide()
        assertNull(viewModel.offer.value)

        viewModel.onShown(MapLabelLevel.MEDIUM)
        assertEquals(MapDetail.LIGHT, viewModel.offer.value?.to)
    }

    @Test
    fun `short movements of several maps add up`() = runTest {
        val viewModel = viewModel()
        repeat(3) {
            assertNull(viewModel.offer.value)
            viewModel.onShown(MapLabelLevel.FULL).run {
                onMoveStarted()
                repeat(120) {
                    nowNanos += 33 * NANOS_PER_MS
                    onFrame(nowNanos)
                }
                onMoveEnded()
                if (it < 2) onHidden()
            }
        }
        assertEquals(MapDetail.LIGHT, viewModel.offer.value?.to)
    }

    @Test
    fun `an answer that cannot be stored is logged and the card stays`() = runTest {
        settings.mapStutter.value = MapStutter().found(MapDetail.FULL)
        val full = object : SettingsRepository by settings {
            override suspend fun changeMapStutter(detail: MapDetailChoice?, change: (MapStutter) -> MapStutter) =
                error("disk full")
        }
        val viewModel = viewModel(full)
        viewModel.onShown(MapLabelLevel.FULL)
        val offer = MapStutterOffer(MapDetail.FULL, MapDetail.LIGHT)

        viewModel.onSwitch(offer)

        assertEquals(offer, viewModel.offer.value)
        assertEquals("disk full", logger.entries.single().throwable?.message)
    }

    private companion object {
        const val MOVE_MS = 11_000L
        const val NANOS_PER_MS = 1_000_000L
    }
}
