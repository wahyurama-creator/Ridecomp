package com.ridecomp.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.ElevationUiState
import com.ridecomp.feature.settings.viewmodel.OfflineMapsUiEvent
import com.ridecomp.feature.settings.viewmodel.OfflineMapsUiState
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.SearchField
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

private const val HALF_TURN = 180f

/**
 * Climb data per province (T27.3b, D-255): search by province or city, the rider's province and stored ones,
 * the others behind a row. With a barometer only a note, and what is stored so it can be deleted.
 */
@Composable
internal fun ElevationSection(state: OfflineMapsUiState, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val elevation = state.elevation
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        SectionHeader(stringResource(R.string.elevation_header), horizontalPadding = RideCompDimens.none)
        if (elevation.hasBarometer) {
            BarometerCard(elevation.stored, onEvent)
        } else {
            Caption(stringResource(R.string.elevation_hint))
            SearchField(
                query = elevation.query,
                onQueryChange = { onEvent(OfflineMapsUiEvent.SearchElevation(it)) },
                hint = stringResource(R.string.elevation_search),
                clearLabel = stringResource(R.string.elevation_search_clear),
            )
            if (elevation.isSearching) {
                Matches(elevation, !state.isDownloading, onEvent)
            } else {
                Provinces(elevation, !state.isDownloading, onEvent)
            }
        }
        // The licence asks for this text word for word (T27.2 EVALUATION.md §7).
        Caption(stringResource(R.string.elevation_source))
    }
}

@Composable
private fun BarometerCard(stored: List<MapRegionState>, onEvent: (OfflineMapsUiEvent) -> Unit) {
    ListCard {
        ListCardRow(
            title = stringResource(R.string.elevation_barometer_title),
            subtitle = stringResource(R.string.elevation_barometer_hint),
            hasDivider = stored.isNotEmpty(),
            hasChevron = false,
            leading = {
                Icon(painterResource(UiR.drawable.ic_info), null, tint = RideCompTheme.colors.textSecondary)
            },
        )
        stored.forEachIndexed { index, region ->
            RegionRow(region, hasDivider = index < stored.lastIndex, canDownload = false, onEvent)
        }
    }
}

@Composable
private fun Matches(elevation: ElevationUiState, canDownload: Boolean, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val matches = remember(elevation.query, elevation.regions) { elevation.matches }
    if (matches.isEmpty()) {
        Caption(stringResource(R.string.elevation_search_none))
        return
    }
    ListCard {
        matches.forEachIndexed { index, match ->
            RegionRow(
                state = match.state,
                hasDivider = index < matches.lastIndex,
                canDownload = canDownload,
                onEvent = onEvent,
                places = match.places.joinToString().ifEmpty { null },
            )
        }
    }
}

@Composable
private fun Provinces(elevation: ElevationUiState, canDownload: Boolean, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val others = elevation.others
    ListCard {
        elevation.top.forEach { RegionRow(it, hasDivider = true, canDownload, onEvent) }
        ListCardRow(
            title = if (elevation.isExpanded) {
                stringResource(R.string.elevation_less)
            } else {
                pluralStringResource(
                    if (elevation.top.isEmpty()) R.plurals.elevation_all else R.plurals.elevation_more,
                    others.size,
                    others.size,
                )
            },
            onClick = { onEvent(OfflineMapsUiEvent.ToggleElevationList) },
            hasDivider = elevation.isExpanded,
            hasChevron = false,
            trailing = {
                Icon(
                    painterResource(UiR.drawable.ic_chevron_down),
                    contentDescription = null,
                    modifier = Modifier.rotate(if (elevation.isExpanded) HALF_TURN else 0f),
                    tint = RideCompTheme.colors.textSecondary,
                )
            },
        )
        if (elevation.isExpanded) {
            others.forEachIndexed { index, region ->
                RegionRow(region, hasDivider = index < others.lastIndex, canDownload, onEvent)
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
}
