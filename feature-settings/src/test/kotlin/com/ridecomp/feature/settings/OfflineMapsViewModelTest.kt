package com.ridecomp.feature.settings

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapCacheLimit
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapImportError
import com.ridecomp.core.engine.map.MapPackConfig
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionIndex
import com.ridecomp.core.engine.map.OnlineMapMode
import com.ridecomp.core.engine.map.ProvinceDownload
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.testing.FakeDeviceCapabilitySource
import com.ridecomp.core.testing.FakeElevationPackRepository
import com.ridecomp.core.testing.FakeMapCacheSource
import com.ridecomp.core.testing.FakeMapPackDownloader
import com.ridecomp.core.testing.FakeMapPackStateRepository
import com.ridecomp.core.testing.FakeMapRegionIndexSource
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakePlacePackRepository
import com.ridecomp.core.testing.FakePressureSource
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeRidePositionRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.ClearMapCacheUseCase
import com.ridecomp.core.usecase.DeleteMapRegionUseCase
import com.ridecomp.core.usecase.DeleteOfflineMapUseCase
import com.ridecomp.core.usecase.GetFreeStorageUseCase
import com.ridecomp.core.usecase.GetMapCacheInfoUseCase
import com.ridecomp.core.usecase.GetMapDetailAdviceUseCase
import com.ridecomp.core.usecase.HasBarometerUseCase
import com.ridecomp.core.usecase.ImportOfflineMapUseCase
import com.ridecomp.core.usecase.LoadMapRegionIndexUseCase
import com.ridecomp.core.usecase.MapLimitCheck
import com.ridecomp.core.usecase.MapPackDownloads
import com.ridecomp.core.usecase.ObserveElevationRegionsUseCase
import com.ridecomp.core.usecase.ObserveMapMobileDataUseCase
import com.ridecomp.core.usecase.ObserveMapRegionsUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.core.usecase.ObservePlaceRegionsUseCase
import com.ridecomp.core.usecase.ObserveProvincesUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SaveRideSettingsUseCase
import com.ridecomp.core.usecase.SetMapCacheLimitUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.core.usecase.SetMapMobileDataUseCase
import com.ridecomp.feature.settings.ui.provinceDetail
import com.ridecomp.feature.settings.viewmodel.OfflineMapRegionUseCases
import com.ridecomp.feature.settings.viewmodel.OfflineMapsUiEvent
import com.ridecomp.feature.settings.viewmodel.OfflineMapsUseCases
import com.ridecomp.feature.settings.viewmodel.OfflineMapsViewModel
import com.ridecomp.feature.settings.viewmodel.ProvinceEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineMapsViewModelTest {
    private val repository = FakeOfflineMapRepository(freeSpace = 5_000)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val settings = FakeSettingsRepository()
    private val cache = FakeMapCacheSource(size = CACHE_BYTES)
    private val device = FakeDeviceCapabilitySource(ramBytes = 3L shl 30)

    private fun viewModel() = OfflineMapsViewModel(
        OfflineMapsUseCases(
            ObserveOfflineMapsUseCase(repository),
            ImportOfflineMapUseCase(repository, elevation, places, settings),
            DeleteOfflineMapUseCase(repository),
            GetFreeStorageUseCase(repository),
            ObserveRideSettingsUseCase(settings),
            SaveRideSettingsUseCase(settings),
            GetMapCacheInfoUseCase(cache, settings),
            SetMapCacheLimitUseCase(settings),
            ClearMapCacheUseCase(cache, settings),
            GetMapDetailAdviceUseCase(device, TestDispatcherProvider(UnconfinedTestDispatcher()), RecordingLogger()),
            regionUseCases(),
        ),
    )

    private val packState = FakeMapPackStateRepository()
    private val positions = FakeRidePositionRepository()
    private val index = FakeMapRegionIndexSource(MapRegionIndex(1, VERSION, listOf(DIY)))
    private val rides = FakeRideController()
    private val elevation = FakeElevationPackRepository()
    private val places = FakePlacePackRepository()
    private val placeIndex = FakeMapRegionIndexSource()
    private val climbIndex = FakeMapRegionIndexSource(MapRegionIndex(1, CLIMB_VERSION, listOf(BALI_CLIMBS, DIY_CLIMBS)))
    private val downloader = FakeMapPackDownloader(repository, elevation, places)

    private fun regionUseCases(): OfflineMapRegionUseCases {
        val downloads = MapPackDownloads(
            downloader,
            packState,
            FakeNetworkStatusSource(),
            rides,
            MapLimitCheck(repository, elevation, places, settings),
            CoroutineScope(Dispatchers.Unconfined),
        )
        return OfflineMapRegionUseCases(
            ObserveProvincesUseCase(
                ObserveMapRegionsUseCase(LoadMapRegionIndexUseCase(index), repository, packState, positions, downloads),
                ObserveElevationRegionsUseCase(
                    ObserveMapRegionsUseCase(
                        LoadMapRegionIndexUseCase(climbIndex),
                        elevation,
                        packState,
                        positions,
                        downloads,
                    ),
                ),
                ObservePlaceRegionsUseCase(
                    ObserveMapRegionsUseCase(
                        LoadMapRegionIndexUseCase(placeIndex),
                        places,
                        packState,
                        positions,
                        downloads,
                    ),
                ),
            ),
            downloads,
            DeleteMapRegionUseCase(repository, elevation, places, packState),
            ObserveMapMobileDataUseCase(packState),
            SetMapMobileDataUseCase(packState),
            HasBarometerUseCase(FakePressureSource()),
        )
    }

    @Test
    fun `a province asks what to download, hides from the imported list and is deleted after asking`() = runTest {
        positions.lastPosition.value = TrailPoint(-7.8, 110.37)
        val viewModel = viewModel()
        fun provinces() = viewModel.uiState.value.provinces
        assertEquals(listOf("di-yogyakarta"), provinces().top.map { it.id })
        assertEquals(listOf("bali"), provinces().others.map { it.id })

        viewModel.onEvent(ProvinceEvent.Download(provinces().top.single()))
        assertEquals("di-yogyakarta", provinces().choice?.id)
        viewModel.onEvent(ProvinceEvent.Choose(ProvinceDownload.MAP_AND_CLIMBS))

        assertNull(provinces().choice)
        assertEquals(mapOf(DIY.id to VERSION, DIY_CLIMBS.id to CLIMB_VERSION), packState.installed.value)
        assertEquals(DIY.sizeBytes + DIY_CLIMBS.sizeBytes, viewModel.uiState.value.usedBytes)
        assertTrue(viewModel.uiState.value.importedMaps.isEmpty())

        viewModel.onEvent(ProvinceEvent.AskDelete(provinces().top.single()))
        assertEquals("di-yogyakarta", provinces().deleteCandidate?.id)
        viewModel.onEvent(ProvinceEvent.ConfirmDelete)
        assertTrue(provinces().all.all { it.stored.isEmpty() })
        assertEquals(0L, viewModel.uiState.value.usedBytes)

        viewModel.onEvent(ProvinceEvent.MobileData(true))
        assertTrue(viewModel.uiState.value.isMobileDataAllowed)
    }

    @Test
    fun `a map from before gets only its place names, deleting takes all three`() = runTest {
        placeIndex.index = MapRegionIndex(1, PLACES_VERSION, listOf(DIY_PLACES))
        repository.add(DIY.id, DIY.sizeBytes)
        elevation.add(DIY_CLIMBS.id, DIY_CLIMBS.sizeBytes)
        packState.installed.value = mapOf(DIY.id to VERSION, DIY_CLIMBS.id to CLIMB_VERSION)
        val viewModel = viewModel()
        fun province() = viewModel.uiState.value.provinces.top.single()
        assertTrue(province().lacksPlaces)

        viewModel.onEvent(ProvinceEvent.Download(province()))
        assertNull(viewModel.uiState.value.provinces.choice)
        assertEquals(PLACES_VERSION, packState.installed.value[DIY_PLACES.id])
        assertEquals(
            DIY.sizeBytes + DIY_CLIMBS.sizeBytes + DIY_PLACES.sizeBytes,
            viewModel.uiState.value.usedBytes,
        )

        viewModel.onEvent(ProvinceEvent.AskDelete(province()))
        viewModel.onEvent(ProvinceEvent.ConfirmDelete)
        assertTrue(packState.installed.value.isEmpty())
        assertTrue(places.packs.value.isEmpty() && elevation.packs.value.isEmpty())
        assertTrue(viewModel.uiState.value.maps.isEmpty())
    }

    @Test
    fun `deleting a province also takes a place file too damaged to be listed`() = runTest {
        placeIndex.index = MapRegionIndex(1, PLACES_VERSION, listOf(DIY_PLACES))
        repository.add(DIY.id, DIY.sizeBytes)
        packState.installed.value = mapOf(DIY.id to VERSION, DIY_PLACES.id to PLACES_VERSION)
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.provinces.top.single().lacksPlaces)

        viewModel.onEvent(ProvinceEvent.AskDelete(viewModel.uiState.value.provinces.top.single()))
        viewModel.onEvent(ProvinceEvent.ConfirmDelete)

        assertEquals(listOf(DIY_PLACES.id), places.deleted)
        assertTrue(packState.installed.value.isEmpty())
        assertTrue(viewModel.uiState.value.maps.isEmpty())
    }

    @Test
    fun `a map that fits without its place names is stored and the row says what is missing`() = runTest {
        placeIndex.index = MapRegionIndex(1, PLACES_VERSION, listOf(DIY_PLACES))
        elevation.add("elevation-papua", settings.getRideSettings().offlineMapLimit.bytes - DIY.sizeBytes)
        val viewModel = viewModel()
        fun province() = viewModel.uiState.value.provinces.all.single { it.id == "di-yogyakarta" }

        viewModel.onEvent(ProvinceEvent.Download(province()))
        viewModel.onEvent(ProvinceEvent.Choose(ProvinceDownload.MAP))

        assertEquals(listOf(DIY.id), viewModel.uiState.value.maps.map { it.name })
        val names = mapOf(
            R.string.province_map_stored to "map stored",
            R.string.province_places_stopped to "place names",
            R.string.maps_regions_limit to "over the limit",
        )
        val row =
            provinceDetail(province(), Long::toString) { id, args -> (listOf(names[id]) + args).joinToString(" ") }
        assertEquals("map stored\nplace names over the limit ${DIY_PLACES.sizeBytes}", row)
    }

    @Test
    fun `climb data alone, then the map is added from a city search`() = runTest {
        val viewModel = viewModel()
        fun match() = viewModel.uiState.value.provinces.matches.single().province
        viewModel.onEvent(ProvinceEvent.Search("jogja"))

        viewModel.onEvent(ProvinceEvent.Download(match()))
        viewModel.onEvent(ProvinceEvent.Choose(ProvinceDownload.CLIMBS))
        assertEquals(setOf(DIY_CLIMBS.id), packState.installed.value.keys)
        assertEquals(listOf(DIY), match().missing.map { it.region })

        viewModel.onEvent(ProvinceEvent.AddMissing(match()))
        assertEquals(setOf(DIY_CLIMBS.id, DIY.id), packState.installed.value.keys)
        viewModel.onEvent(ProvinceEvent.Search(""))
        assertEquals(listOf("di-yogyakarta"), viewModel.uiState.value.provinces.top.map { it.id })
    }

    @Test
    fun `a pick that is too big asks again and the smaller one leaves no error behind`() = runTest {
        val limit = settings.getRideSettings().offlineMapLimit.bytes
        elevation.add("elevation-papua", limit - DIY.sizeBytes)
        val viewModel = viewModel()
        fun province() = viewModel.uiState.value.provinces.all.single { it.id == "di-yogyakarta" }

        viewModel.onEvent(ProvinceEvent.Download(province()))
        viewModel.onEvent(ProvinceEvent.Choose(ProvinceDownload.MAP_AND_CLIMBS))
        assertEquals(MapDownload.Failed(MapPackError.TOTAL_LIMIT), province().download)

        viewModel.onEvent(ProvinceEvent.Download(province()))
        assertEquals("di-yogyakarta", viewModel.uiState.value.provinces.choice?.id)
        viewModel.onEvent(ProvinceEvent.Choose(ProvinceDownload.MAP))
        assertNull(province().download)
        assertEquals(listOf(DIY_CLIMBS), province().missing.map { it.region })
    }

    @Test
    fun `the map cache shows its size, its limit is saved and clearing asks first`() = runTest {
        settings.setMapCacheFilled(true)
        val viewModel = viewModel()
        assertEquals(CACHE_BYTES, viewModel.uiState.value.cacheBytes)
        assertTrue(viewModel.uiState.value.hasCachedTiles)
        assertEquals(MapCacheLimit.MEDIUM, viewModel.uiState.value.cacheLimit)

        viewModel.onEvent(OfflineMapsUiEvent.CacheLimit(MapCacheLimit.SMALL))
        assertEquals(MapCacheLimit.SMALL, settings.getRideSettings().mapCacheLimit)
        assertEquals(MapCacheLimit.SMALL, viewModel.uiState.value.cacheLimit)

        viewModel.onEvent(OfflineMapsUiEvent.AskClearCache)
        assertTrue(viewModel.uiState.value.isClearCacheAsked)
        assertEquals(0, cache.clears)
        viewModel.onEvent(OfflineMapsUiEvent.ConfirmClearCache)

        assertEquals(1, cache.clears)
        assertEquals(0L, viewModel.uiState.value.cacheBytes)
        assertFalse(viewModel.uiState.value.hasCachedTiles)
        assertFalse(settings.mapCacheFilled.value)
    }

    @Test
    fun `the online map mode is saved`() = runTest {
        val viewModel = viewModel()
        assertEquals(OnlineMapMode.ALWAYS, viewModel.uiState.value.onlineMapMode)

        viewModel.onEvent(OfflineMapsUiEvent.OnlineMode(OnlineMapMode.WIFI_ONLY))

        assertEquals(OnlineMapMode.WIFI_ONLY, settings.getRideSettings().onlineMapMode)
        assertEquals(OnlineMapMode.WIFI_ONLY, viewModel.uiState.value.onlineMapMode)
    }

    @Test
    fun `the map detail row follows the setting and the phone`() = runTest {
        val viewModel = viewModel()
        assertEquals(MapDetailAdvice(ramGb = 3), viewModel.uiState.value.mapDetailAdvice)
        assertEquals(MapDetailChoice.AUTO, viewModel.uiState.value.mapDetail)

        SetMapDetailUseCase(settings)(MapDetailChoice.FULL)
        device.isPowerSave = true
        viewModel.onEvent(OfflineMapsUiEvent.Resumed)

        assertEquals(MapDetailChoice.FULL, viewModel.uiState.value.mapDetail)
        assertEquals(MapDetailAdvice(ramGb = 3, isPowerSaveOn = true), viewModel.uiState.value.mapDetailAdvice)
    }

    @Test
    fun `import adds a region, delete needs confirmation`() {
        repository.names["content://jateng"] = "jawa-tengah.pmtiles"
        val viewModel = viewModel()

        viewModel.onEvent(OfflineMapsUiEvent.Import("content://jateng", "map"))
        val map = viewModel.uiState.value.maps.single()
        assertEquals("jawa-tengah", map.name)
        assertEquals(5_000L, viewModel.uiState.value.freeBytes)

        viewModel.onEvent(OfflineMapsUiEvent.AskDelete(map))
        viewModel.onEvent(OfflineMapsUiEvent.DismissDelete)
        assertEquals(1, viewModel.uiState.value.maps.size)
        viewModel.onEvent(OfflineMapsUiEvent.AskDelete(map))
        viewModel.onEvent(OfflineMapsUiEvent.ConfirmDelete)
        assertTrue(viewModel.uiState.value.maps.isEmpty())
    }

    @Test
    fun `a refused file shows its reason until acknowledged`() {
        repository.failure = MapImportError.NOT_VECTOR
        val viewModel = viewModel()

        viewModel.onEvent(OfflineMapsUiEvent.Import("content://x", "map"))
        assertEquals(MapImportError.NOT_VECTOR, viewModel.uiState.value.error)
        viewModel.onEvent(OfflineMapsUiEvent.ErrorShown)
        assertNull(viewModel.uiState.value.error)
    }

    private companion object {
        const val CACHE_BYTES = 42_000_000L
        const val VERSION = "maps-2026-11"
        const val PLACES_VERSION = "places-2026-12"
        const val CLIMB_VERSION = "elevation-2026-12"
        val BALI_CLIMBS = climbs("bali", "Bali", MapBounds(114.4, -9.1, 115.8, -7.4), "Kota Denpasar")
        val DIY_CLIMBS = climbs("di-yogyakarta", "DI Yogyakarta", MapBounds(109.9, -8.42, 110.84, -7.54), "Jogja")

        fun climbs(id: String, name: String, bounds: MapBounds, place: String): MapRegion {
            val file = "elevation-$id.rcel"
            val url = MapPackConfig.ALLOWED_URL_PREFIX + "$CLIMB_VERSION/$file"
            return MapRegion(
                "elevation-$id",
                name,
                bounds,
                listOf(MapPackFile(file, url, 1_000_000L, "a".repeat(MapPackConfig.SHA256_HEX_LENGTH))),
                listOf(place),
            )
        }
        val DIY_PLACES = MapRegion(
            "places-di-yogyakarta",
            "DI Yogyakarta",
            MapBounds(109.9, -8.42, 110.84, -7.54),
            listOf(
                MapPackFile(
                    "places-di-yogyakarta.pmtiles",
                    MapPackConfig.ALLOWED_URL_PREFIX + "$PLACES_VERSION/places-di-yogyakarta.pmtiles",
                    900_000L,
                    "a".repeat(MapPackConfig.SHA256_HEX_LENGTH),
                ),
            ),
        )
        val DIY = MapRegion(
            "di-yogyakarta",
            "DI Yogyakarta",
            MapBounds(109.9, -8.42, 110.84, -7.54),
            listOf(
                MapPackFile(
                    "di-yogyakarta.pmtiles",
                    MapPackConfig.ALLOWED_URL_PREFIX + "maps-2026-11/di-yogyakarta.pmtiles",
                    21_295_529L,
                    "6335245d4704321b434bc2043fa93be9f7085c53c091de46baf5f16a49e9774b",
                ),
            ),
        )
    }
}
