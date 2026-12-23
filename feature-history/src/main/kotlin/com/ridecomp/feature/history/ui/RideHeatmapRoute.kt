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
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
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
        notes = heatmapNotes(state),
        mapSource = mapSource,
        regionPaths = state.regionPaths,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun heatmapNotes(state: RideHeatmapUiState): ImmutableList<String> = listOfNotNull(
    if (state.isLoading) stringResource(R.string.heatmap_loading) else null,
    if (state.isLoadFailed) stringResource(R.string.heatmap_failed) else null,
    if (state.isEmpty) stringResource(R.string.heatmap_empty) else null,
    if (state.isLimited) {
        pluralStringResource(R.plurals.heatmap_limited, state.rideCount, state.rideCount)
    } else {
        null
    },
).toImmutableList()
