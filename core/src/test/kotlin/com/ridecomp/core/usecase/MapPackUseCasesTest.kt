package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapFileTransfer
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.engine.map.MapPackKind
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionIndex
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeMapRegionIndexSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** Province map packs (T11.12): index checks, the region here, the offer and downloads. */
@OptIn(ExperimentalCoroutinesApi::class)
class MapPackUseCasesTest : MapPackTestBase() {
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

        // Its progress shows in Settings → Map.
        val downloads = downloads()
        downloads.start(DIY, VERSION)
        assertNull(ObserveMapRegionOfferUseCase(regions(downloads), state, rides)().first())
        downloads.cancel(DIY)

        DismissMapRegionOfferUseCase(state)(requireNotNull(offer))
        assertNull(offers().first())
        // Riding elsewhere offers that region.
        positions.lastPosition.value = TrailPoint(-7.0, 110.4)
        assertEquals("jawa-tengah", offers().first()?.state?.region?.id)
    }

    @Test
    fun `the region here is not looked up again during a ride`() = runTest(UnconfinedTestDispatcher()) {
        positions.lastPosition.value = TrailPoint(-7.8, 110.37)
        var here: String? = null
        backgroundScope.launch { regions()().collect { here = it.here?.region?.id } }
        assertEquals("di-yogyakarta", here)

        rides.live.value = LiveRide(status = RideStatus.RECORDING)
        positions.lastPosition.value = TrailPoint(-7.0, 110.4)
        assertEquals("di-yogyakarta", here)
        rides.live.value = LiveRide()
        assertEquals("jawa-tengah", here)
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

        DeleteMapRegionUseCase(maps, elevation, places, state)(DIY)
        assertEquals(MapRegionStatus.NOT_INSTALLED, regions(downloads)().first().regions.single().status)
        assertTrue(state.installed.value.isEmpty())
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
            rides,
        )
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapRegionStatus.NOT_INSTALLED, climbs().first().regions.single().status)

        downloads.start(DIY_CLIMBS, "elevation-2026-12")
        advanceUntilIdle()
        assertEquals(MapRegionStatus.INSTALLED, climbs().first().regions.single().status)
        assertEquals(listOf("di-yogyakarta"), maps.observeAll().first().map { it.name })

        DeleteMapRegionUseCase(maps, elevation, places, state)(DIY_CLIMBS)
        assertEquals(MapRegionStatus.NOT_INSTALLED, climbs().first().regions.single().status)
        assertEquals(MapRegionStatus.INSTALLED, regions(downloads)().first().regions.first { it.isMapOf(DIY) }.status)

        elevation.add("elevation-papua", 999_000_000L)
        downloads.start(DIY, VERSION)
        advanceUntilIdle()
        assertEquals(MapDownload.Failed(MapPackError.TOTAL_LIMIT), downloads.downloads.value["di-yogyakarta"])
    }

    @Test
    fun `a file's kind comes from its name`() {
        assertEquals(
            listOf(MapPackKind.MAP, MapPackKind.CLIMBS, MapPackKind.PLACES),
            listOf(DIY, DIY_CLIMBS, DIY_PLACES).map { it.files.single().kind },
        )
        val placeFile = DIY_PLACES.files.single()
        assertEquals("places-di-yogyakarta", placeFile.mapName)
        assertTrue(placeFile.isValid)
        assertFalse(placeFile.copy(name = "places-di-yogyakarta.zip").isValid)
    }

    @Test
    fun `place names are stored, seen and deleted apart from the map`() = runTest {
        index.index = MapRegionIndex(1, "places-2026-12", listOf(DIY_PLACES))
        val downloads = downloads()
        val placeRegions = ObservePlaceRegionsUseCase(
            ObserveMapRegionsUseCase(LoadMapRegionIndexUseCase(index), places, state, positions, downloads, rides),
        )
        maps.add(DIY.id, SIZE)
        downloads.start(DIY_PLACES, "places-2026-12")
        advanceUntilIdle()
        assertEquals(MapRegionStatus.INSTALLED, placeRegions().first().regions.single().status)

        DeleteMapRegionUseCase(maps, elevation, places, state)(DIY_PLACES)
        assertEquals(MapRegionStatus.NOT_INSTALLED, placeRegions().first().regions.single().status)
        assertEquals(listOf(DIY.id), maps.observeAll().first().map { it.name })
    }

    private fun MapRegionState.isMapOf(region: MapRegion) = this.region.id == region.id
}
