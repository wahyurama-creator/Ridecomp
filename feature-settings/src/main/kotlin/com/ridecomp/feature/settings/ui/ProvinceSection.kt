package com.ridecomp.feature.settings.ui

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.engine.map.MapRegionMatch
import com.ridecomp.core.engine.map.Province
import com.ridecomp.core.engine.map.ProvinceDownload
import com.ridecomp.core.engine.map.isStored
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.OfflineMapsUiEvent
import com.ridecomp.feature.settings.viewmodel.OfflineMapsUiState
import com.ridecomp.feature.settings.viewmodel.ProvinceEvent
import com.ridecomp.feature.settings.viewmodel.ProvincesUiState
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompDialog
import com.ridecomp.ui.component.SearchField
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

private const val HALF_TURN = 180f

/**
 * Map, climb data and place names per province (T27.4, D-258, T27.7): search by province or city, the rider's
 * province and stored ones, the others behind a row; Wi‑Fi only unless mobile data is allowed.
 */
@Composable
internal fun ProvinceSection(state: OfflineMapsUiState, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val provinces = state.provinces
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        SectionHeader(stringResource(R.string.maps_regions_header), horizontalPadding = RideCompDimens.none)
        SearchField(
            query = provinces.query,
            onQueryChange = { onEvent(ProvinceEvent.Search(it)) },
            hint = stringResource(R.string.elevation_search),
            clearLabel = stringResource(R.string.elevation_search_clear),
        )
        val matches = remember(provinces.query, provinces.all) { provinces.matches }
        if (provinces.isSearching && matches.isEmpty()) Caption(stringResource(R.string.elevation_search_none))
        ListCard {
            if (provinces.isSearching) {
                Matches(matches, !provinces.isDownloading, onEvent)
            } else {
                Provinces(provinces, onEvent)
            }
            // Also while searching: a refused download points to it.
            SwitchRow(
                label = stringResource(R.string.maps_regions_mobile_data),
                description = stringResource(R.string.maps_regions_mobile_data_hint),
                isChecked = state.isMobileDataAllowed,
                onCheckedChange = { onEvent(ProvinceEvent.MobileData(it)) },
            )
        }
        if (provinces.hasBarometer) Caption(stringResource(R.string.elevation_barometer_hint))
        if (provinces.all.any { it.climbs != null }) ElevationSource()
    }
}

/** The download choice and the delete question. */
@Composable
internal fun ProvinceDialogs(state: ProvincesUiState, onEvent: (OfflineMapsUiEvent) -> Unit) {
    state.choice?.let { province ->
        ProvinceDownloadSheet(
            province = province,
            onDownload = { onEvent(ProvinceEvent.Choose(it)) },
            onDismiss = { onEvent(ProvinceEvent.DismissChoice) },
        )
    }
    state.deleteCandidate?.let { province ->
        ConfirmDialog(
            title = stringResource(R.string.province_delete_title, province.name),
            message = stringResource(R.string.province_delete_message),
            confirmLabel = stringResource(R.string.offline_maps_delete),
            dismissLabel = stringResource(R.string.backup_cancel),
            onConfirm = { onEvent(ProvinceEvent.ConfirmDelete) },
            onDismiss = { onEvent(ProvinceEvent.DismissDelete) },
        )
    }
}

@Composable
private fun Matches(matches: List<MapRegionMatch>, canDownload: Boolean, onEvent: (OfflineMapsUiEvent) -> Unit) {
    matches.forEach { match ->
        ProvinceRow(match.province, canDownload, onEvent, places = match.places.joinToString().ifEmpty { null })
    }
}

@Composable
private fun Provinces(state: ProvincesUiState, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val others = state.others
    val canDownload = !state.isDownloading
    state.top.forEach { ProvinceRow(it, canDownload, onEvent) }
    if (others.isEmpty()) return
    ListCardRow(
        title = if (state.isExpanded) {
            stringResource(R.string.elevation_less)
        } else {
            pluralStringResource(
                if (state.top.isEmpty()) R.plurals.elevation_all else R.plurals.elevation_more,
                others.size,
                others.size,
            )
        },
        onClick = { onEvent(ProvinceEvent.ToggleList) },
        hasChevron = false,
        trailing = {
            Icon(
                painterResource(UiR.drawable.ic_chevron_down),
                contentDescription = null,
                modifier = Modifier.rotate(if (state.isExpanded) HALF_TURN else 0f),
                tint = RideCompTheme.colors.textSecondary,
            )
        },
    )
    if (state.isExpanded) others.forEach { ProvinceRow(it, canDownload, onEvent) }
}

@Suppress("SpreadOperator") // getString takes its arguments as a vararg; a row text has at most two.
@Composable
private fun ProvinceRow(
    province: Province,
    canDownload: Boolean,
    onEvent: (OfflineMapsUiEvent) -> Unit,
    /** Cities found in the province. */
    places: String? = null,
) {
    val colors = RideCompTheme.colors
    val context = LocalContext.current
    val resources = LocalResources.current
    val detail = provinceDetail(
        province,
        size = { Formatter.formatShortFileSize(context, it) },
        text = { id, args -> resources.getString(id, *args.toTypedArray()) },
    )
    ListCardRow(
        title = province.name,
        subtitle = listOfNotNull(
            places,
            if (province.isHere) stringResource(R.string.maps_regions_here, detail) else detail,
        ).joinToString("\n"),
        hasChevron = false,
        leading = {
            IconTile(UiR.drawable.ic_map, tint = if (province.stored.isEmpty()) colors.textSecondary else colors.ok)
        },
        trailing = { ProvinceActions(province, canDownload, onEvent) },
        footer = { ProvinceFooter(province, canDownload, onEvent) },
    )
}

/** The progress, or a link to the part that is not here yet. */
@Composable
private fun ProvinceFooter(province: Province, canDownload: Boolean, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val download = province.download
    val missing = province.missing.takeUnless { it.isEmpty() || province.isEmpty }
    if (download is MapDownload.Running) {
        LinearProgressIndicator(
            progress = { download.downloadedBytes.toFloat() / download.totalBytes },
            modifier = Modifier.fillMaxWidth().padding(top = RideCompDimens.spacingS),
            color = RideCompTheme.colors.accent,
            trackColor = RideCompTheme.colors.divider,
        )
    } else if (missing != null && canDownload) {
        val label = if (province.map.isStored) R.string.province_add_climbs else R.string.province_add_map
        LinkText(
            text = stringResource(label, fileSize(missing.sumOf { it.region.sizeBytes })),
            onClick = { onEvent(ProvinceEvent.AddMissing(province)) },
            modifier = Modifier.padding(top = RideCompDimens.spacingXs),
            contentAlignment = Alignment.TopStart,
        )
    }
}

/**
 * Cancel while downloading; otherwise download when something is missing, stopped or outdated, and delete
 * whenever files are on the phone, also those of a stopped download.
 */
@Composable
private fun ProvinceActions(province: Province, canDownload: Boolean, onEvent: (OfflineMapsUiEvent) -> Unit) {
    val colors = RideCompTheme.colors
    if (province.download is MapDownload.Running) {
        IconSquareButton(
            iconRes = UiR.drawable.ic_close,
            contentDescription = stringResource(R.string.maps_regions_cancel, province.name),
            onClick = { onEvent(ProvinceEvent.Cancel(province)) },
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
        if (province.isEmpty || province.unfinished.isNotEmpty()) {
            IconSquareButton(
                iconRes = UiR.drawable.ic_download,
                contentDescription = stringResource(R.string.maps_regions_download, province.name),
                isEnabled = canDownload,
                onClick = { onEvent(ProvinceEvent.Download(province)) },
                tint = colors.accent,
            )
        }
        if (province.stored.isNotEmpty() || province.isCutShort) {
            IconSquareButton(
                iconRes = UiR.drawable.ic_trash,
                contentDescription = stringResource(R.string.province_delete_label, province.name),
                onClick = { onEvent(ProvinceEvent.AskDelete(province)) },
                tint = colors.danger,
            )
        }
    }
}

/**
 * Where the province stands, in one or two lines. [size] writes a file size, [text] a string resource with its
 * arguments: no Compose here, so it can be tested.
 */
internal fun provinceDetail(province: Province, size: (Long) -> String, text: (Int, List<String>) -> String): String {
    val download = province.download
    val hasOnlyPlacesLeft = province.lacksPlaces && province.unfinished.size == 1
    val unfinishedSize = size(province.unfinished.sumOf { it.region.sizeBytes })
    val detail = when (download) {
        is MapDownload.Running -> text(
            R.string.maps_regions_downloading,
            listOf(size(download.downloadedBytes), size(download.totalBytes)),
        )
        is MapDownload.Paused -> text(R.string.maps_regions_paused, listOf(unfinishedSize))
        is MapDownload.Failed -> text(download.error.labelRes(), listOf(unfinishedSize))
        null -> when {
            hasOnlyPlacesLeft -> text(R.string.province_places_missing, listOf(unfinishedSize))
            province.unfinished.isNotEmpty() -> text(R.string.province_update, listOf(unfinishedSize))
            else -> storedDetail(province, size, text)
        }
    }
    return when {
        !hasOnlyPlacesLeft || download is MapDownload.Running -> detail
        // The map itself is fine: say so, whatever happened to its place names.
        download == null -> storedDetail(province, size, text) + "\n" + detail
        else -> storedDetail(province, size, text) + "\n" + text(R.string.province_places_stopped, listOf(detail))
    }
}

private fun storedDetail(province: Province, size: (Long) -> String, text: (Int, List<String>) -> String): String {
    val isMapStored = province.map.isStored
    return when {
        isMapStored && province.climbs.isStored -> text(R.string.province_both_stored, emptyList())
        isMapStored -> text(R.string.province_map_stored, emptyList())
        province.climbs.isStored -> text(R.string.province_climbs_stored, emptyList())
        else -> text(
            if (province.map == null) R.string.province_climbs_only else R.string.maps_regions_not_installed,
            listOf(size(province.sizeOf(if (province.map == null) ProvinceDownload.CLIMBS else ProvinceDownload.MAP))),
        )
    }
}

@Composable
internal fun fileSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

/** What the rider can do about it; the rest is worth another try. */
@StringRes
private fun MapPackError.labelRes(): Int = when (this) {
    MapPackError.TOTAL_LIMIT -> R.string.maps_regions_limit
    MapPackError.NEEDS_WIFI -> R.string.maps_regions_needs_wifi
    MapPackError.NO_NETWORK -> R.string.maps_regions_no_network
    MapPackError.NO_SPACE -> R.string.maps_regions_no_space
    MapPackError.RIDING -> R.string.maps_regions_riding
    MapPackError.DOWNLOAD_FAILED,
    MapPackError.CHECKSUM,
    MapPackError.INVALID_FILE,
    -> R.string.maps_regions_failed
}

/** The data's source in one line; the licence's own text, word for word, on tap (T27.2 EVALUATION.md §7). */
@Composable
private fun ElevationSource() {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.elevation_source_label)
    Row(
        modifier = Modifier
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clickable(role = Role.Button) { isOpen = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Caption(label)
        Icon(
            painterResource(UiR.drawable.ic_info),
            contentDescription = null,
            modifier = Modifier.size(RideCompDimens.spacingM),
            tint = RideCompTheme.colors.textSecondary,
        )
    }
    if (isOpen) {
        RideCompDialog(
            onDismissRequest = { isOpen = false },
            title = label,
            confirmLabel = stringResource(R.string.safety_ok),
            onConfirm = { isOpen = false },
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Caption(stringResource(R.string.elevation_source))
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
}
