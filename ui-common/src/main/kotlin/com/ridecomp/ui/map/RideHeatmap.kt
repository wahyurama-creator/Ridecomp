package com.ridecomp.ui.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ridecomp.ui.R
import com.ridecomp.ui.component.ScreenScaffold
import kotlinx.collections.immutable.ImmutableList

/**
 * Full-screen map with all rides (T27.1), opened on [focus]; [notes] tell what is (not) shown. Same map and controls as
 * [RouteMapDetailScreen]: no GPS, BLE or wakelock (09 §1).
 */
@Composable
fun RideHeatmapScreen(
    title: String,
    rides: ImmutableList<ImmutableList<MapPoint>>,
    focus: ImmutableList<MapPoint>,
    notes: ImmutableList<String>,
    mapSource: MapSource,
    regionPaths: ImmutableList<String>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(
        modifier = modifier,
        title = title,
        onBack = onBack,
        backLabel = stringResource(R.string.map_detail_back),
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            DetailMap(
                lines = DetailLines(heat = rides, focus = focus),
                mapSource = mapSource,
                regionPaths = regionPaths,
                description = title,
                modifier = Modifier.matchParentSize(),
            )
            Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                notes.forEach { MapNote(it) }
                if (!mapSource.hasTiles && regionPaths.isEmpty()) MapNote(stringResource(R.string.map_detail_no_tiles))
            }
        }
    }
}
