package com.ridecomp.feature.routes.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.usecase.GetRoutePointsUseCase
import com.ridecomp.core.util.downsample
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

@Immutable
data class RouteShapeUiState(val points: ImmutableList<MapPoint> = persistentListOf())

/** The small line of a route in the list, loaded once per row; few points, as hundreds of rows may be read. */
class RouteShapeViewModel(routeId: Long, getPoints: GetRoutePointsUseCase) :
    UdfViewModel<RouteShapeUiState, Unit, NoEffect>(RouteShapeUiState()) {
    init {
        viewModelScope.launch {
            val points = getPoints(routeId).downsample(MAX_POINTS).map {
                MapPoint(it.latDeg, it.lonDeg)
            }.toImmutableList()
            updateState { copy(points = points) }
        }
    }

    override fun onEvent(event: Unit) = Unit

    private companion object {
        const val MAX_POINTS = 100
    }
}
