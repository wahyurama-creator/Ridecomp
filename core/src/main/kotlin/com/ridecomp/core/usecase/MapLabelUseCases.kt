package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapDetailRule
import com.ridecomp.core.engine.map.MapLabels
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.core.repository.PlacePackRepository
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.DeviceCapabilitySource
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * What a map names, read once when it opens (T27.7). Never fails: names are optional, so an error is logged and the
 * map opens with areas only, or without the place files. Nothing stays open or listening afterwards.
 */
public class GetMapLabelsUseCase(
    private val settings: SettingsRepository,
    private val places: PlacePackRepository,
    private val device: DeviceCapabilitySource,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    public suspend operator fun invoke(): MapLabels = withContext(dispatchers.default) {
        val detail = runCatchingCancellable { readDetail() }
            .onFailure { logger.error(TAG, it) { "Map detail not read" } }
            .getOrDefault(MapDetail.OFF)
        MapLabels(detail, if (detail == MapDetail.OFF) emptyList() else readPlaces())
    }

    private suspend fun readDetail(): MapDetail = MapDetailRule.resolve(
        settings.getRideSettings().mapDetail,
        MapDetailRule.nominalRamGb(device.totalRamBytes()),
        device.isPowerSaveOn(),
    )

    private suspend fun readPlaces(): List<PlacePack> = runCatchingCancellable { places.observeAll().first() }
        .onFailure { logger.error(TAG, it) { "Place names not read" } }
        .getOrDefault(emptyList())

    private companion object {
        const val TAG = "MapLabels"
    }
}

/**
 * Settings → Map: what this phone can handle, now. Never fails: without an answer the rider still picks a level, only
 * the advice is missing.
 */
public class GetMapDetailAdviceUseCase(
    private val device: DeviceCapabilitySource,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    public suspend operator fun invoke(): MapDetailAdvice = withContext(dispatchers.default) {
        runCatchingCancellable {
            MapDetailAdvice(MapDetailRule.nominalRamGb(device.totalRamBytes()), device.isPowerSaveOn())
        }
            .onFailure { logger.error(TAG, it) { "Phone memory not read" } }
            .getOrDefault(MapDetailAdvice(ramGb = null))
    }

    private companion object {
        const val TAG = "MapDetailAdvice"
    }
}

/**
 * Stores the rider's [choice][MapDetailChoice], also for a map that is open now. The level it gives tells whether an
 * earlier answer about stutter still counts; automatic depends on the phone, so the caller says it.
 */
public class SetMapDetailUseCase(private val settings: SettingsRepository) {
    public suspend operator fun invoke(choice: MapDetailChoice, detail: MapDetail? = choice.detail) {
        settings.changeMapStutter(choice) { it.chose(detail) }
    }
}
