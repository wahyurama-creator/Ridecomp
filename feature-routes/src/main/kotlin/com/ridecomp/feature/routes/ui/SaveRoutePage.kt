package com.ridecomp.feature.routes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.engine.route.RouteConfig
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.routes.R
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiState
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.TrackSketch
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.MapSource
import com.ridecomp.ui.map.RouteMap
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A name for the drawn route, a last look at it, then save or share (T31.5). */
@Composable
internal fun SaveRoutePage(
    state: RoutePlannerUiState,
    mapSource: MapSource,
    onEvent: (RoutePlannerUiEvent) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    var name by rememberSaveable { mutableStateOf(state.editedName.orEmpty()) }
    var touchedM by remember { mutableStateOf<Double?>(null) }
    val defaultName =
        stringResource(R.string.planner_default_name, format.distance(state.distanceM), format.distanceUnit)
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.planner_save_title),
        onBack = { onEvent(RoutePlannerUiEvent.Back) },
        backLabel = stringResource(R.string.planner_back),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RideCompDimens.screenPaddingHorizontal),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingM),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(RouteConfig.MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.route_name)) },
                placeholder = { Text(defaultName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            DrawnLine(state, mapSource)
            RouteNumbers(state, format, ChartTouch(touchedM) { touchedM = it }, onOpenOfflineMaps)
            Text(
                text = stringResource(
                    if (state.straight == null) R.string.planner_check else R.string.planner_check_straight,
                ),
                style = RideCompTheme.typography.body,
                color = if (state.straight == null) RideCompTheme.colors.textSecondary else RideCompTheme.colors.warn,
            )
        }
        SaveButtons(state) { event -> onEvent(event(name.ifBlank { defaultName })) }
    }
}

@Composable
private fun DrawnLine(state: RoutePlannerUiState, mapSource: MapSource) {
    val line = remember(state.lines) { state.lines.flatMap { it.points }.toImmutableList() }
    val description = stringResource(R.string.route_map_description)
    if (mapSource.hasTiles || state.regionPaths.isNotEmpty()) {
        RouteMap(
            isOnline = mapSource.isOnline,
            isCached = mapSource.isCached,
            regionPaths = state.regionPaths,
            route = line,
            description = description,
            modifier = Modifier
                .fillMaxWidth()
                .height(RideCompDimens.routeMapHeight)
                .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard)),
        )
    } else {
        TrackSketch(points = line, description = description, hasEndpoints = true)
    }
}

@Composable
private fun SaveButtons(state: RoutePlannerUiState, onStore: ((String) -> RoutePlannerUiEvent) -> Unit) {
    Column(
        modifier = Modifier.padding(RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        if (state.isStoreFailed) {
            Text(
                text = stringResource(R.string.planner_store_failed),
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.warn,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val isReady = state.canStore && !state.isStoring
        val isSearching = state.distanceM == null || state.isMeasuring
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            BigButton(
                text = stringResource(R.string.planner_share),
                onClick = { onStore(RoutePlannerUiEvent::Share) },
                isEnabled = isReady,
                style = BigButtonStyle.SECONDARY,
                size = BigButtonSize.TERTIARY,
                modifier = Modifier.weight(1f),
            )
            BigButton(
                text = stringResource(if (isSearching) R.string.planner_searching else R.string.planner_save_route),
                onClick = { onStore(RoutePlannerUiEvent::Save) },
                isEnabled = isReady,
                size = BigButtonSize.TERTIARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SaveRoutePagePreview() {
    RideCompPreview {
        SaveRoutePage(
            state = RoutePlannerUiState(
                points = persistentListOf(MapPoint(0.0, 0.0), MapPoint(0.01, 0.0)),
                distanceM = 1_200.0,
                canStore = true,
            ),
            mapSource = MapSource(),
            onEvent = {},
            onOpenOfflineMaps = {},
        )
    }
}
