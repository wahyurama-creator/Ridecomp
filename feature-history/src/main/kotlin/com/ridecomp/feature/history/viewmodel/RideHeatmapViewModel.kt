package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.LoadRideHeatmapUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.MapSource
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class RideHeatmapUiState(
    val rides: ImmutableList<ImmutableList<MapPoint>> = persistentListOf(),
    /** Corners the map opens on; kept from the first update, so it never moves away under the rider's fingers. */
    val focus: ImmutableList<MapPoint> = persistentListOf(),
    val rideCount: Int = 0,
    val isLoading: Boolean = true,
    val isLimited: Boolean = false,
    /** Some rides could not be read; the others are on the map. */
    val isLoadFailed: Boolean = false,
    val regionPaths: ImmutableList<String> = persistentListOf(),
) {
    /** Everything was read and no ride has a position. */
    val isEmpty: Boolean get() = !isLoading && !isLoadFailed && rides.isEmpty()
}

/** Map of all rides (T27.1): filled while the rides are read. */
class RideHeatmapViewModel(
    loadHeatmap: LoadRideHeatmapUseCase,
    observeMaps: ObserveOfflineMapsUseCase,
    observeMapTiles: ObserveMapTilesUseCase,
    dispatchers: DispatcherProvider,
) : UdfViewModel<RideHeatmapUiState, Unit, NoEffect>(RideHeatmapUiState()) {
    /** Tiles from the network or the cache; watched only while the screen is shown (D-90, T11.11). */
    val mapSource: StateFlow<MapSource> = observeMapTiles()
        .map { MapSource(isOnline = it.isOnline, isCached = it.hasCache) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MapSource())

    init {
        viewModelScope.launch {
            loadHeatmap().map { heatmap ->
                RideHeatmapUiState(
                    rides = heatmap.lines.map { it.toMapPoints() }.toImmutableList(),
                    focus = heatmap.focus.toMapPoints(),
                    rideCount = heatmap.rideCount,
                    isLoading = !heatmap.isComplete,
                    isLimited = heatmap.isLimited,
                    isLoadFailed = heatmap.hasFailed,
                )
            }.flowOn(dispatchers.default)
                .collect { update ->
                    updateState { update.copy(focus = focus.ifEmpty { update.focus }, regionPaths = regionPaths) }
                }
        }
        viewModelScope.launch {
            observeMaps().collect { maps -> updateState { copy(regionPaths = maps.map { it.path }.toImmutableList()) } }
        }
    }

    override fun onEvent(event: Unit) = Unit

    private fun List<RoutePoint>.toMapPoints() = map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList()

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
