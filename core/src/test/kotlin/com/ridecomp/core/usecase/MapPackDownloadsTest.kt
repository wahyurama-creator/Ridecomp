package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapFileTransfer
import com.ridecomp.core.engine.map.MapPack
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.repository.MapPackStateRepository
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** Province map packs (T11.12): index checks, the region here, the offer and downloads. */
/** Start, pause, cancel and failure of a download, also of several packs at once (T27.4). */
@OptIn(ExperimentalCoroutinesApi::class)
class MapPackDownloadsTest : MapPackTestBase() {
    @Test
    fun `leaving the app pauses, the partial file shows after a restart, cancel deletes it`() = runTest {
        downloader.gate = CompletableDeferred()
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertIs<MapDownload.Running>(downloads.downloads.value["di-yogyakarta"])

        downloads.pause()
        advanceUntilIdle()
        assertEquals(MapDownload.Paused(HALF, SIZE), downloads.downloads.value["di-yogyakarta"])

        // A new process: the partial file is found again.
        val restarted = downloads()
        restarted.restorePaused(listOf(DIY, JATENG))
        assertEquals(MapDownload.Paused(HALF, SIZE), restarted.downloads.value["di-yogyakarta"])
        assertNull(restarted.downloads.value["jawa-tengah"])

        restarted.cancel(DIY)
        advanceUntilIdle()
        assertNull(restarted.downloads.value["di-yogyakarta"])
        assertTrue(downloader.partial.isEmpty())
    }

    @Test
    fun `a ride starting pauses the download`() = runTest {
        downloader.gate = CompletableDeferred()
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        advanceUntilIdle()

        rides.activityId.value = 7
        advanceUntilIdle()

        assertIs<MapDownload.Paused>(downloads.downloads.value["di-yogyakarta"])
    }

    @Test
    fun `a ride pauses a download started while the cancelled one was still stopping`() = runTest {
        downloader.gate = CompletableDeferred()
        val stopped = CompletableDeferred<Unit>().also { downloader.stopGate = it }
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        downloads.cancel(DIY)
        advanceUntilIdle()
        downloads.start(JATENG, VERSION)
        advanceUntilIdle()
        stopped.complete(Unit)
        advanceUntilIdle()

        rides.activityId.value = 7
        advanceUntilIdle()

        assertIs<MapDownload.Paused>(downloads.downloads.value["jawa-tengah"])
    }

    @Test
    fun `map and climb data download as one, a pause between keeps the finished part and resumes the rest`() = runTest {
        val both = listOf(MapPack(DIY_CLIMBS, "elevation-2026-12"), MapPack(DIY, VERSION))
        val total = DIY_CLIMBS.sizeBytes + SIZE
        val downloads = downloads()
        downloader.gate = CompletableDeferred()
        downloads.start(both)
        advanceUntilIdle()
        assertEquals(
            mapOf<String, MapDownload>(DIY_CLIMBS.id to MapDownload.Running(DIY_CLIMBS.sizeBytes / 2, total)),
            downloads.downloads.value,
        )

        // Paused during the first: the second waits with it.
        downloads.pause()
        advanceUntilIdle()
        assertEquals(MapDownload.Paused(0, SIZE), downloads.downloads.value[DIY.id])

        downloads.start(both)
        advanceUntilIdle()
        downloader.gate?.complete(Unit)
        downloader.gate = CompletableDeferred()
        advanceUntilIdle()
        assertEquals("elevation-2026-12", state.installed.value[DIY_CLIMBS.id])
        assertEquals(
            mapOf<String, MapDownload>(DIY.id to MapDownload.Running(DIY_CLIMBS.sizeBytes + HALF, total)),
            downloads.downloads.value,
        )

        downloads.pause()
        advanceUntilIdle()
        assertEquals(mapOf<String, MapDownload>(DIY.id to MapDownload.Paused(HALF, SIZE)), downloads.downloads.value)
    }

    @Test
    fun `both parts together must fit the limit, and both fail`() = runTest {
        val limit = settings.getRideSettings().offlineMapLimit.bytes
        elevation.add("elevation-papua", limit - SIZE)
        val downloads = downloads()
        downloads.start(listOf(MapPack(DIY_CLIMBS, "elevation-2026-12"), MapPack(DIY, VERSION)))
        advanceUntilIdle()

        val failed = MapDownload.Failed(MapPackError.TOTAL_LIMIT)
        assertEquals(mapOf<String, MapDownload>(DIY_CLIMBS.id to failed, DIY.id to failed), downloads.downloads.value)
    }

    @Test
    fun `place names count towards the limit and a full phone keeps its map`() = runTest {
        val limit = settings.getRideSettings().offlineMapLimit.bytes
        maps.add(DIY.id, SIZE)
        places.add("places-papua", limit - SIZE)
        val downloads = downloads()
        downloads.start(DIY_PLACES, PLACES_VERSION)
        advanceUntilIdle()

        assertEquals(MapDownload.Failed(MapPackError.TOTAL_LIMIT), downloads.downloads.value[DIY_PLACES.id])
        assertEquals(listOf(DIY.id), maps.observeAll().first().map { it.name })

        // Only the place file has to fit: the map itself is not fetched again.
        places.add("places-papua", limit - SIZE - DIY_PLACES.sizeBytes)
        downloads.start(DIY_PLACES, PLACES_VERSION)
        advanceUntilIdle()
        assertEquals(PLACES_VERSION, state.installed.value[DIY_PLACES.id])
    }

    @Test
    fun `a map that fits is not refused for its place names, which fail alone`() = runTest {
        val limit = settings.getRideSettings().offlineMapLimit.bytes
        elevation.add("elevation-papua", limit - SIZE)
        val downloads = downloads()
        val gate = CompletableDeferred<Unit>().also { downloader.gate = it }
        downloads.start(listOf(MapPack(DIY, VERSION), MapPack(DIY_PLACES, PLACES_VERSION)))
        advanceUntilIdle()
        val failed = MapDownload.Failed(MapPackError.TOTAL_LIMIT)
        // The total is what is really fetched.
        assertEquals(
            mapOf(DIY.id to MapDownload.Running(HALF, SIZE), DIY_PLACES.id to failed),
            downloads.downloads.value,
        )

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(mapOf(DIY.id to VERSION), state.installed.value)
        assertEquals(mapOf<String, MapDownload>(DIY_PLACES.id to failed), downloads.downloads.value)
    }

    @Test
    fun `a map update that fits is not refused for its place names`() = runTest {
        val limit = settings.getRideSettings().offlineMapLimit.bytes
        maps.add(DIY.id, SIZE)
        state.setInstalled(DIY.id, "maps-old")
        elevation.add("elevation-papua", limit - SIZE)
        val downloads = downloads()
        downloads.start(listOf(MapPack(DIY, VERSION), MapPack(DIY_PLACES, PLACES_VERSION)))
        advanceUntilIdle()

        assertEquals(mapOf(DIY.id to VERSION), state.installed.value)
        assertEquals(
            mapOf<String, MapDownload>(DIY_PLACES.id to MapDownload.Failed(MapPackError.TOTAL_LIMIT)),
            downloads.downloads.value,
        )
    }

    @Test
    fun `when even the map does not fit, all of it fails`() = runTest {
        val limit = settings.getRideSettings().offlineMapLimit.bytes
        elevation.add("elevation-papua", limit - SIZE + 1)
        val downloads = downloads()
        downloads.start(listOf(MapPack(DIY, VERSION), MapPack(DIY_PLACES, PLACES_VERSION)))
        advanceUntilIdle()

        val failed = MapDownload.Failed(MapPackError.TOTAL_LIMIT)
        assertEquals(mapOf<String, MapDownload>(DIY.id to failed, DIY_PLACES.id to failed), downloads.downloads.value)
        assertTrue(state.installed.value.isEmpty())
    }

    @Test
    fun `a refused place file leaves the map installed and is offered again`() = runTest {
        val downloads = downloads()
        val mapGate = CompletableDeferred<Unit>().also { downloader.gate = it }
        downloads.start(listOf(MapPack(DIY, VERSION), MapPack(DIY_PLACES, PLACES_VERSION)))
        advanceUntilIdle()
        val placesGate = CompletableDeferred<Unit>().also { downloader.gate = it }
        mapGate.complete(Unit)
        advanceUntilIdle()
        downloader.failure = MapFileTransfer.Failed(MapPackError.CHECKSUM)
        placesGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(mapOf(DIY.id to VERSION), state.installed.value)
        assertEquals(listOf(DIY.id), maps.observeAll().first().map { it.name })
        assertTrue(places.observeAll().first().isEmpty())
        assertEquals(
            mapOf<String, MapDownload>(DIY_PLACES.id to MapDownload.Failed(MapPackError.CHECKSUM)),
            downloads.downloads.value,
        )
    }

    @Test
    fun `a second download waits for the stopping one, which reports nothing any more`() = runTest {
        downloader.gate = CompletableDeferred()
        val stopped = CompletableDeferred<Unit>().also { downloader.stopGate = it }
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        // Shown at once, so nothing else can be started meanwhile.
        assertEquals(MapDownload.Running(0, SIZE), downloads.downloads.value[DIY.id])
        advanceUntilIdle()
        downloads.cancel(DIY)
        assertTrue(downloads.downloads.value.isEmpty())

        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Running(0, SIZE), downloads.downloads.value[DIY.id])

        stopped.complete(Unit)
        downloader.gate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(VERSION, state.installed.value[DIY.id])
        assertTrue(downloads.downloads.value.isEmpty())
    }

    @Test
    fun `a cancelled region does not come back as paused while its file is still being deleted`() = runTest {
        downloader.gate = CompletableDeferred()
        val stopped = CompletableDeferred<Unit>().also { downloader.stopGate = it }
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        downloads.cancel(DIY)
        advanceUntilIdle()

        downloads.restorePaused(listOf(DIY))
        assertTrue(downloads.downloads.value.isEmpty())
        stopped.complete(Unit)
        advanceUntilIdle()
        assertTrue(downloader.partial.isEmpty())
    }

    @Test
    fun `storage that cannot be written shows a failure and lets the next download start`() = runTest {
        var isBroken = true
        val broken = object : MapPackStateRepository by state {
            override suspend fun setInstalled(regionId: String, version: String?) {
                if (isBroken) throw IOException("disk")
                state.setInstalled(regionId, version)
            }
        }
        val limits = MapLimitCheck(maps, elevation, places, settings)
        val downloads = MapPackDownloads(downloader, broken, network, rides, limits, this)
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.DOWNLOAD_FAILED), downloads.downloads.value[DIY.id])

        isBroken = false
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(VERSION, state.installed.value[DIY.id])
    }

    @Test
    fun `a pause right after the start stops it`() = runTest {
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        downloads.pause()
        advanceUntilIdle()

        assertTrue(state.installed.value.isEmpty())
        assertEquals(MapDownload.Paused(0, SIZE), downloads.downloads.value[DIY.id])
    }

    @Test
    fun `a failing second part keeps the first, cancelling a paused region leaves the running one alone`() = runTest {
        val downloads = downloads()
        downloader.gate = CompletableDeferred()
        downloads.start(listOf(MapPack(DIY_CLIMBS, "elevation-2026-12"), MapPack(DIY, VERSION)))
        advanceUntilIdle()
        val climbsGate = downloader.gate
        val mapGate = CompletableDeferred<Unit>().also { downloader.gate = it }
        climbsGate?.complete(Unit)
        advanceUntilIdle()
        downloader.failure = MapFileTransfer.Failed(MapPackError.DOWNLOAD_FAILED)
        mapGate.complete(Unit)
        advanceUntilIdle()
        assertEquals(setOf(DIY_CLIMBS.id), state.installed.value.keys)
        assertEquals(
            mapOf<String, MapDownload>(DIY.id to MapDownload.Failed(MapPackError.DOWNLOAD_FAILED)),
            downloads.downloads.value,
        )

        downloader.failure = null
        downloads.start(JATENG, VERSION)
        downloads.cancel(DIY)
        advanceUntilIdle()
        assertEquals(VERSION, state.installed.value[JATENG.id])
        assertTrue(downloader.partial.isEmpty())
    }

    private companion object {
        const val PLACES_VERSION = "places-2026-12"
    }
}
