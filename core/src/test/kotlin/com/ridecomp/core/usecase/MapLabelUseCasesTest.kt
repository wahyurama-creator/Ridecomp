package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapLabels
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.core.repository.PlacePackRepository
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.DeviceCapabilitySource
import com.ridecomp.core.testing.FakeDeviceCapabilitySource
import com.ridecomp.core.testing.FakePlacePackRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class MapLabelUseCasesTest {
    private val settings = FakeSettingsRepository()
    private val places = FakePlacePackRepository().apply { add("places-dki-jakarta", 3_000_000L) }
    private val device = FakeDeviceCapabilitySource()
    private val logger = RecordingLogger()

    private suspend fun TestScope.read(
        settings: SettingsRepository = this@MapLabelUseCasesTest.settings,
        places: PlacePackRepository = this@MapLabelUseCasesTest.places,
        device: DeviceCapabilitySource = this@MapLabelUseCasesTest.device,
    ): MapLabels {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        return GetMapLabelsUseCase(settings, places, device, dispatchers, logger)()
    }

    @Test
    fun `a map gets the level of this phone and the place files on it, and nothing stays open`() = runTest {
        assertEquals(MapLabels(MapDetail.LIGHT, places.packs.value), read())
        assertEquals(0, places.packs.subscriptionCount.value)
        assertTrue(logger.entries.isEmpty())
    }

    @Test
    fun `a changed choice counts for the next map, battery saver only for automatic`() = runTest {
        device.isPowerSave = true
        assertEquals(MapDetail.OFF, read().detail)

        SetMapDetailUseCase(settings)(MapDetailChoice.FULL)
        assertEquals(MapDetailChoice.FULL, settings.getRideSettings().mapDetail)
        assertEquals(MapDetail.FULL, read().detail)
    }

    @Test
    fun `place files are not read for a map that names areas only`() = runTest {
        SetMapDetailUseCase(settings)(MapDetailChoice.OFF)

        assertEquals(MapLabels(MapDetail.OFF, emptyList()), read(places = brokenPlaces(IOException("not read"))))
        assertTrue(logger.entries.isEmpty())
    }

    @Test
    fun `unreadable place files leave the level, and it is logged`() = runTest {
        val labels = read(places = brokenPlaces(IOException("disk")))

        assertEquals(MapLabels(MapDetail.LIGHT, emptyList()), labels)
        assertEquals("disk", logger.entries.single().throwable?.message)
    }

    @Test
    fun `an unreadable setting names areas only instead of failing, and it is logged`() = runTest {
        val broken = object : SettingsRepository by settings {
            override suspend fun getRideSettings() = throw IOException("database")
        }

        assertEquals(MapLabels(MapDetail.OFF, emptyList()), read(settings = broken))
        assertEquals("database", logger.entries.single().throwable?.message)
    }

    @Test
    fun `closing the map while the files are read is no error`() = runTest {
        assertFailsWith<CancellationException> { read(places = brokenPlaces(CancellationException("closed"))) }
        assertTrue(logger.entries.isEmpty())
    }

    @Test
    fun `the advice says the memory and whether battery saver is on, read off the main thread`() = runTest {
        assertEquals(MapDetailAdvice(ramGb = 4), advice(device))
        assertTrue(logger.entries.isEmpty())

        device.ramBytes = 2_900_000_000L
        device.isPowerSave = true
        assertEquals(MapDetailAdvice(ramGb = 3, isPowerSaveOn = true), advice(device))

        // Nothing is read before the injected dispatcher runs.
        var reads = 0
        val counting = object : DeviceCapabilitySource by device {
            override fun totalRamBytes() = device.totalRamBytes().also { reads++ }
        }
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { advice(counting) }
        assertEquals(0, reads)
        job.join()
        assertEquals(1, reads)
    }

    @Test
    fun `a phone that does not tell its memory leaves the advice empty, and it is logged`() = runTest {
        val broken = object : DeviceCapabilitySource by device {
            override fun totalRamBytes(): Long = error("no service")
        }

        assertEquals(MapDetailAdvice(ramGb = null), advice(broken))
        assertEquals("no service", logger.entries.single().throwable?.message)
    }

    private suspend fun TestScope.advice(device: DeviceCapabilitySource) = GetMapDetailAdviceUseCase(
        device,
        TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
        logger,
    )()

    private fun brokenPlaces(error: Exception) = object : PlacePackRepository by places {
        override fun observeAll(): Flow<List<PlacePack>> = flow { throw error }
    }
}
