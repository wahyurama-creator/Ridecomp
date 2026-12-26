package com.ridecomp.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.map.Province
import com.ridecomp.core.engine.map.ProvinceDownload
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** Map with climb data, or one of them (T27.4, D-258): shown when a province has nothing on the phone yet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProvinceDownloadSheet(province: Province, onDownload: (ProvinceDownload) -> Unit, onDismiss: () -> Unit) {
    RideCompBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        ProvinceDownloadContent(province, onDownload)
    }
}

@Composable
private fun ColumnScope.ProvinceDownloadContent(province: Province, onDownload: (ProvinceDownload) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(ProvinceDownload.MAP_AND_CLIMBS) }
    Text(
        text = stringResource(R.string.province_choice_title, province.name),
        style = RideCompTheme.typography.title,
        color = RideCompTheme.colors.textPrimary,
    )
    Text(
        text = stringResource(R.string.province_choice_text),
        style = RideCompTheme.typography.caption,
        color = RideCompTheme.colors.textSecondary,
    )
    // The button stays on screen; only the choices scroll (320 dp, large font).
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .selectableGroup()
            .padding(vertical = RideCompDimens.spacingSm),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        ProvinceDownload.entries.forEach { what ->
            ChoiceCard(what, province.sizeOf(what), isSelected = what == selected) { selected = what }
        }
    }
    BigButton(
        text = stringResource(R.string.province_choice_download, fileSize(province.sizeOf(selected))),
        onClick = { onDownload(selected) },
        iconRes = UiR.drawable.ic_download,
    )
}

@Composable
private fun ChoiceCard(what: ProvinceDownload, sizeBytes: Long, isSelected: Boolean, onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(shape)
            .background(colors.surfaceRaised)
            .border(RideCompDimens.borderSelected, if (isSelected) colors.accent else colors.surfaceRaised, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.accent,
                unselectedColor = colors.textSecondary,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(what.titleRes()),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            Text(stringResource(what.hintRes()), style = RideCompTheme.typography.caption, color = colors.textSecondary)
        }
        Text(fileSize(sizeBytes), style = RideCompTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1)
    }
}

internal fun Province.sizeOf(what: ProvinceDownload): Long = partsFor(what).sumOf { it.region.sizeBytes }

@StringRes
private fun ProvinceDownload.titleRes(): Int = when (this) {
    ProvinceDownload.MAP_AND_CLIMBS -> R.string.province_choice_both
    ProvinceDownload.MAP -> R.string.province_choice_map
    ProvinceDownload.CLIMBS -> R.string.province_choice_climbs
}

@StringRes
private fun ProvinceDownload.hintRes(): Int = when (this) {
    ProvinceDownload.MAP_AND_CLIMBS -> R.string.province_choice_both_hint
    ProvinceDownload.MAP -> R.string.province_choice_map_hint
    ProvinceDownload.CLIMBS -> R.string.province_choice_climbs_hint
}

@ThemePreviews
@Composable
private fun ProvinceDownloadPreview() {
    fun part(name: String, sizeBytes: Long) = MapRegionState(
        MapRegion(name, "Bali", MapBounds(0.0, 0.0, 1.0, 1.0), listOf(MapPackFile(name, "", sizeBytes, ""))),
        MapRegionStatus.NOT_INSTALLED,
        download = null,
        isHere = true,
    )
    RideCompPreview {
        Column {
            ProvinceDownloadContent(
                Province("bali", "Bali", emptyList(), true, part("bali", 16_000_000), part("climbs", 1_000_000), null),
                onDownload = {},
            )
        }
    }
}
