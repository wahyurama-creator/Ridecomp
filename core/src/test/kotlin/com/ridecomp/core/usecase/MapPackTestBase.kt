package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionIndex
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeMapPackDownloader
import com.ridecomp.core.testing.FakeMapPackStateRepository
import com.ridecomp.core.testing.FakeMapRegionIndexSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakePlacePackRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRidePositionRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope

/** Province map packs (T11.12): index checks, the region here, the offer and downloads. */
@OptIn(ExperimentalCoroutinesApi::class)
/** Fakes and packs of the map pack tests. */
abstract class MapPackTestBase {
    protected val maps = FakeOfflineMapRepository()
    protected val settings = FakeSettingsRepository()
    protected val state = FakeMapPackStateRepository()
    protected val network = FakeNetworkStatusSource(NetworkStatus(isConnected = true, isUnmetered = true))
    protected val rides = FakeRideController()
    protected val positions = FakeRidePositionRepository()
    protected val elevation = FakeElevationPackRepository()
    protected val places = FakePlacePackRepository()
    protected val downloader = FakeMapPackDownloader(maps, elevation, places)
    protected val index = FakeMapRegionIndexSource(MapRegionIndex(1, VERSION, listOf(JATENG, DIY)))

    protected fun TestScope.downloads() =
        MapPackDownloads(downloader, state, network, rides, MapLimitCheck(maps, elevation, places, settings), this)

    protected fun TestScope.regions(downloads: MapPackDownloads = downloads()) =
        ObserveMapRegionsUseCase(LoadMapRegionIndexUseCase(index), maps, state, positions, downloads, rides)

    protected companion object {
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
        val DIY_PLACES = DIY.copy(
            id = "places-di-yogyakarta",
            files = listOf(
                MapPackFile("places-di-yogyakarta.pmtiles", URL + "places-di-yogyakarta.pmtiles", 900_000L, HASH),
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
