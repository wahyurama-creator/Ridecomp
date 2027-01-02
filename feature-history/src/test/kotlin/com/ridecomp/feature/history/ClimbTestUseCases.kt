package com.ridecomp.feature.history

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapPackConfig
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionIndex
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakeElevationPackRepository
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
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.BestEffortsStep
import com.ridecomp.core.usecase.CorrectRideClimbUseCase
import com.ridecomp.core.usecase.EvaluateBestEffortsUseCase
import com.ridecomp.core.usecase.GetActivityKindUseCase
import com.ridecomp.core.usecase.LoadMapRegionIndexUseCase
import com.ridecomp.core.usecase.MapLimitCheck
import com.ridecomp.core.usecase.MapPackDownloads
import com.ridecomp.core.usecase.ObserveClimbDataUseCase
import com.ridecomp.core.usecase.ObserveElevationRegionsUseCase
import com.ridecomp.core.usecase.ObserveMapRegionsUseCase
import com.ridecomp.core.usecase.ReadRideTrackUseCase
import com.ridecomp.core.usecase.RecalculateRideClimbUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/** Climb data of Jawa Tengah only, stored once [elevation] has it. */
internal fun observeClimbData(
    elevation: FakeElevationPackRepository,
    dispatcher: CoroutineDispatcher,
): ObserveClimbDataUseCase {
    val file = MapPackFile(
        "elevation-jawa-tengah.rcel",
        MapPackConfig.ALLOWED_URL_PREFIX + "elevation-2026-12/elevation-jawa-tengah.rcel",
        sizeBytes = 1_000,
        sha256 = "a".repeat(64),
    )
    val region =
        MapRegion("elevation-jawa-tengah", "Jawa Tengah", MapBounds(108.5, -8.3, 111.7, -5.7), listOf(file))
    val state = FakeMapPackStateRepository()
    val maps = FakeOfflineMapRepository()
    val downloads = MapPackDownloads(
        FakeMapPackDownloader(maps, elevation),
        state,
        FakeNetworkStatusSource(),
        FakeRideController(),
        MapLimitCheck(maps, elevation, FakePlacePackRepository(), FakeSettingsRepository()),
        CoroutineScope(dispatcher),
    )
    return ObserveClimbDataUseCase(
        ObserveElevationRegionsUseCase(
            ObserveMapRegionsUseCase(
                LoadMapRegionIndexUseCase(
                    FakeMapRegionIndexSource(MapRegionIndex(1, "elevation-2026-12", listOf(region))),
                ),
                elevation,
                state,
                FakeRidePositionRepository(),
                downloads,
                FakeRideController(),
            ),
        ),
    )
}

internal fun recalculateClimb(
    repository: FakeActivityRepository,
    terrain: FakeTerrainSource,
    dispatcher: CoroutineDispatcher,
): RecalculateRideClimbUseCase {
    val dispatchers = TestDispatcherProvider(dispatcher)
    val efforts = FakeBestEffortRepository(repository)
    val kindOf = GetActivityKindUseCase(FakeActivityProfileRepository())
    return RecalculateRideClimbUseCase(
        repository,
        ReadRideTrackUseCase(repository, dispatchers),
        CorrectRideClimbUseCase(terrain, FakeActivityAnalysisRepository(repository), FakePressureSource()),
        BestEffortsStep(efforts, EvaluateBestEffortsUseCase(efforts, kindOf, dispatchers), kindOf),
        RecordingLogger(),
    )
}
