package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapFileTransfer
import com.ridecomp.core.engine.map.MapPack
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionIndex
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeMapPackDownloader
import com.ridecomp.core.testing.FakeMapPackStateRepository
import com.ridecomp.core.testing.FakeMapRegionIndexSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRidePositionRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** Province map packs (T11.12): index checks, the region here, the offer and downloads. */
@OptIn(ExperimentalCoroutinesApi::class)
class MapPackUseCasesTest {
    private val maps = FakeOfflineMapRepository()
    private val settings = FakeSettingsRepository()
    private val state = FakeMapPackStateRepository()
    private val network = FakeNetworkStatusSource(NetworkStatus(isConnected = true, isUnmetered = true))
    private val rides = FakeRideController()
    private val positions = FakeRidePositionRepository()
    private val elevation = FakeElevationPackRepository()
    private val downloader = FakeMapPackDownloader(maps, elevation)
    private val index = FakeMapRegionIndexSource(MapRegionIndex(1, VERSION, listOf(JATENG, DIY)))

    private fun TestScope.downloads() =
        MapPackDownloads(downloader, state, network, rides, MapLimitCheck(maps, elevation, settings), this)

    private fun TestScope.regions(downloads: MapPackDownloads = downloads()) =
        ObserveMapRegionsUseCase(LoadMapRegionIndexUseCase(index), maps, state, positions, downloads)

    @Test
    fun `the index keeps only valid files from our releases and a known schema`() {
        val bad = DIY.copy(id = "evil", files = listOf(DIY_FILE.copy(url = "https://example.com/x.pmtiles")))
        val wrongHash = DIY.copy(id = "hash", files = listOf(DIY_FILE.copy(sha256 = "abc")))
        val badName = DIY.copy(id = "name", files = listOf(DIY_FILE.copy(name = "../x.pmtiles")))

        val checked = MapRegionIndex(1, VERSION, listOf(DIY, bad, wrongHash, badName)).validated()

        assertEquals(listOf("di-yogyakarta"), checked.regions.map { it.id })
        assertTrue(MapRegionIndex(2, VERSION, listOf(DIY)).validated().regions.isEmpty())
    }

    @Test
    fun `the region here is the smallest box holding the last ride's end`() {
        // Yogyakarta lies inside the wide Central Java box too.
        assertEquals("di-yogyakarta", MapRegion.at(listOf(JATENG, DIY), -7.8, 110.37)?.id)
        assertEquals("jawa-tengah", MapRegion.at(listOf(JATENG, DIY), -7.0, 110.4)?.id)
        assertNull(MapRegion.at(listOf(JATENG, DIY), -6.2, 106.8))
    }

    @Test
    fun `the offer follows the last ride, waits for no ride and stops after later`() = runTest {
        val offers = ObserveMapRegionOfferUseCase(regions(), state, rides)
        assertNull(offers().first())

        positions.lastPosition.value = TrailPoint(-7.8, 110.37)
        val offer = offers().first()
        assertEquals("di-yogyakarta", offer?.state?.region?.id)
        assertEquals(MapRegionStatus.NOT_INSTALLED, offer?.state?.status)

        rides.activityId.value = 1
        assertNull(offers().first())
        rides.activityId.value = null

        DismissMapRegionOfferUseCase(state)(requireNotNull(offer))
        assertNull(offers().first())
        // Riding elsewhere offers that region.
        positions.lastPosition.value = TrailPoint(-7.0, 110.4)
        assertEquals("jawa-tengah", offers().first()?.state?.region?.id)
    }

    @Test
    fun `a download installs the region, a new index version offers an update`() = runTest {
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        advanceUntilIdle()

        assertEquals(VERSION, state.installed.value["di-yogyakarta"])
        val installed = regions(downloads)().first().regions.first { it.region.id == "di-yogyakarta" }
        assertEquals(MapRegionStatus.INSTALLED, installed.status)
        assertNull(installed.download)

        index.index =
            MapRegionIndex(1, "maps-2027-02", listOf(DIY.copy(files = listOf(DIY_FILE.copy(sizeBytes = 2 * SIZE)))))
        val outdated = regions(downloads)().first().regions.single()
        assertEquals(MapRegionStatus.UPDATE_AVAILABLE, outdated.status)
        assertEquals(SIZE, outdated.storedBytes)

        DeleteMapRegionUseCase(maps, elevation, state)(DIY)
        assertEquals(MapRegionStatus.NOT_INSTALLED, regions(downloads)().first().regions.single().status)
        assertTrue(state.installed.value.isEmpty())
    }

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
    fun `climb data is offered where the ride started and any pack around it will do`() = runTest {
        index.index = MapRegionIndex(1, VERSION, listOf(JATENG, DIY).map { it.copy(id = "elevation-${it.id}") })
        val downloads = downloads()
        val climbData = ObserveClimbDataUseCase(ObserveElevationRegionsUseCase(regions(downloads)))
        assertNull(climbData(-6.2, 106.8).first())
        val before = climbData(-7.8, 110.37).first()
        assertEquals("elevation-di-yogyakarta" to false, before?.let { it.region.id to it.isStored })

        // Central Java's box holds Yogyakarta too.
        downloads.start(index.index.regions.first(), VERSION)
        advanceUntilIdle()

        val after = climbData(-7.8, 110.37).first()
        assertEquals("elevation-di-yogyakarta" to true, after?.let { it.region.id to it.isStored })
        assertEquals(setOf("elevation-jawa-tengah"), after?.stored)
    }

    @Test
    fun `mobile data needs permission, a ride or no network blocks, a bad file fails`() = runTest {
        val downloads = downloads()
        network.status.value = NetworkStatus(isConnected = true, isUnmetered = false)
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.NEEDS_WIFI), downloads.downloads.value["di-yogyakarta"])

        state.mobileData.value = true
        downloader.failure = MapFileTransfer.Failed(MapPackError.CHECKSUM)
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.CHECKSUM), downloads.downloads.value["di-yogyakarta"])
        assertTrue(state.installed.value.isEmpty())

        network.status.value = NetworkStatus.OFFLINE
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.NO_NETWORK), downloads.downloads.value["di-yogyakarta"])

        network.status.value = NetworkStatus(isConnected = true, isUnmetered = true)
        rides.activityId.value = 3
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.RIDING), downloads.downloads.value["di-yogyakarta"])
    }

    @Test
    fun `a region that does not fit the total limit is refused, stale partial files are cleaned`() = runTest {
        maps.importSize = 990_000_000L
        maps.import("content://x", "jatim", Long.MAX_VALUE)
        val downloads = downloads()

        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.TOTAL_LIMIT), downloads.downloads.value["di-yogyakarta"])

        regions(downloads)().first()
        assertEquals(setOf("jawa-tengah", "di-yogyakarta"), maps.cleanedKeep)
    }

    @Test
    fun `climb data installs next to the map of the same province and shares the limit`() = runTest {
        val downloads = downloads()
        val climbs = ObserveMapRegionsUseCase(
            LoadMapRegionIndexUseCase(
                FakeMapRegionIndexSource(MapRegionIndex(1, "elevation-2026-12", listOf(DIY_CLIMBS))),
            ),
            elevation,
            state,
            positions,
            downloads,
        )
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapRegionStatus.NOT_INSTALLED, climbs().first().regions.single().status)

        downloads.start(DIY_CLIMBS, "elevation-2026-12")
        advanceUntilIdle()
        assertEquals(MapRegionStatus.INSTALLED, climbs().first().regions.single().status)
        assertEquals(listOf("di-yogyakarta"), maps.observeAll().first().map { it.name })

        DeleteMapRegionUseCase(maps, elevation, state)(DIY_CLIMBS)
        assertEquals(MapRegionStatus.NOT_INSTALLED, climbs().first().regions.single().status)
        assertEquals(MapRegionStatus.INSTALLED, regions(downloads)().first().regions.first { it.isMapOf(DIY) }.status)

        elevation.add("elevation-papua", 999_000_000L)
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.TOTAL_LIMIT), downloads.downloads.value["di-yogyakarta"])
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

    private fun MapRegionState.isMapOf(region: MapRegion) = this.region.id == region.id

    private companion object {
        const val VERSION = "maps-2026-11"
        const val SIZE = 21_295_529L
        const val HALF = SIZE / 2
        const val HASH = "6335245d4704321b434bc2043fa93be9f7085c53c091de46baf5f16a49e9774b"
        const val URL = "https://github.com/wahyurama-creator/Ridecomp/releases/download/maps-2026-11/"

        val DIY_FILE = MapPackFile("di-yogyakarta.pmtiles", URL + "di-yogyakarta.pmtiles", SIZE, HASH)
        val DIY = MapRegion("di-yogyakarta", "DI Yogyakarta", MapBounds(109.9, -8.42, 110.84, -7.54), listOf(DIY_FILE))
        val DIY_CLIMBS = DIY.copy(
            id = "elevation-di-yogyakarta",
            files = listOf(
                MapPackFile("elevation-di-yogyakarta.rcel", URL + "elevation-di-yogyakarta.rcel", 1_040_453L, HASH),
            ),
        )
        val JATENG = MapRegion(
            "jawa-tengah",
            "Jawa Tengah",
            MapBounds(108.56, -8.44, 111.87, -4.04),
            listOf(MapPackFile("jawa-tengah.pmtiles", URL + "jawa-tengah.pmtiles", SIZE, HASH)),
        )
    }
}
