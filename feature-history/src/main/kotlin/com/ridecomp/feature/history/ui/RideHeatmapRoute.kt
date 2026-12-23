package com.ridecomp.feature.history.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.RideHeatmapUiState
import com.ridecomp.feature.history.viewmodel.RideHeatmapViewModel
import com.ridecomp.ui.map.RideHeatmapScreen
import org.koin.androidx.compose.koinViewModel

/** Map of all rides (T27.1), opened from the history list. */
@Composable
fun RideHeatmapRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RideHeatmapViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mapSource by viewModel.mapSource.collectAsStateWithLifecycle()
    RideHeatmapScreen(
        title = stringResource(R.string.heatmap_title),
        rides = state.rides,
        focus = state.focus,
        note = heatmapNote(state),
        mapSource = mapSource,
        regionPaths = state.regionPaths,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun heatmapNote(state: RideHeatmapUiState): String? = when {
    state.isLoading -> stringResource(R.string.heatmap_loading)
    state.isLoadFailed -> stringResource(R.string.heatmap_failed)
    state.rides.isEmpty() -> stringResource(R.string.heatmap_empty)
    state.isLimited -> pluralStringResource(R.plurals.heatmap_limited, state.rideCount, state.rideCount)
    else -> null
}
