package com.ridecomp.feature.history.ui

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.usecase.ClimbData
import com.ridecomp.core.usecase.ClimbRecalculation
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiState
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** Under the elevation numbers: where the climb comes from, and how to work it out from the terrain (T27.3c). */
@Composable
internal fun ClimbFooter(
    state: ActivityDetailUiState,
    format: UnitFormatter,
    onRecalculate: () -> Unit,
    onOpenMaps: () -> Unit,
) {
    val gps = state.activity?.gpsClimb
    val data = state.climbData
    val isDataShort = state.climbResult == ClimbRecalculation.OUTSIDE_DATA
    val text = when {
        gps != null -> stringResource(
            R.string.detail_ascent_terrain,
            "${format.elevation(gps.ascentM)} ${format.elevationUnit}",
            "${format.elevation(gps.descentM)} ${format.elevationUnit}",
        )
        !state.isAscentEstimated -> return
        isDataShort -> stringResource(R.string.detail_climb_outside)
        state.climbResult == ClimbRecalculation.FAILED -> stringResource(R.string.detail_climb_failed)
        else -> stringResource(R.string.detail_ascent_estimated)
    }
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
        when {
            gps != null || data == null -> Unit
            state.isClimbCalculating ->
                ClimbAction(stringResource(R.string.detail_climb_calculating), UiR.drawable.ic_mountain, null)
            isDataShort -> ClimbAction(
                stringResource(R.string.detail_climb_download),
                UiR.drawable.ic_download,
                onOpenMaps,
                stringResource(R.string.detail_climb_download_more),
            )
            data.isStored ->
                ClimbAction(stringResource(R.string.detail_climb_recalculate), UiR.drawable.ic_mountain, onRecalculate)
            else -> ClimbAction(
                stringResource(R.string.detail_climb_download),
                UiR.drawable.ic_download,
                onOpenMaps,
                stringResource(
                    R.string.detail_climb_download_here,
                    data.region.name,
                    Formatter.formatShortFileSize(LocalContext.current, data.region.sizeBytes),
                ),
            )
        }
    }
}

/** An outlined action inside the card; null [onClick] = busy. */
@Composable
private fun ClimbAction(title: String, iconRes: Int, onClick: (() -> Unit)?, subtitle: String? = null) {
    val colors = RideCompTheme.colors
    val isEnabled = onClick != null
    Surface(
        onClick = onClick ?: {},
        enabled = isEnabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .semantics { role = Role.Button },
        shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall),
        color = Color.Transparent,
        border = BorderStroke(RideCompDimens.borderThin, if (isEnabled) colors.accent else colors.divider),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (isEnabled) colors.accent else colors.textSecondary,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
            Column {
                Text(
                    text = title,
                    style = RideCompTheme.typography.bodyStrong,
                    color = if (isEnabled) colors.textPrimary else colors.textSecondary,
                )
                subtitle?.let {
                    Text(text = it, style = RideCompTheme.typography.caption, color = colors.textSecondary)
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun ClimbFooterPreview() {
    val file = MapPackFile("elevation-jawa-tengah.rcel", "", sizeBytes = 8_800_000, sha256 = "")
    val region = MapRegion("elevation-jawa-tengah", "Jawa Tengah", MapBounds(108.5, -8.3, 111.7, -5.7), listOf(file))
    val state = ActivityDetailUiState(isAscentEstimated = true, climbData = ClimbData(region, false, emptySet()))
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
            listOf(
                state,
                state.copy(climbData = ClimbData(region, true, emptySet())),
                state.copy(isClimbCalculating = true),
                state.copy(climbResult = ClimbRecalculation.OUTSIDE_DATA),
            ).forEach { ClimbFooter(it, UnitFormatter(it.unitSystem), onRecalculate = {}, onOpenMaps = {}) }
        }
    }
}
