package com.ridecomp.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** From least to most, after the automatic one. */
private val CHOICES = listOf(
    MapDetailChoice.AUTO,
    MapDetailChoice.OFF,
    MapDetailChoice.LIGHT,
    MapDetailChoice.MEDIUM,
    MapDetailChoice.FULL,
)

/** How much the maps name (T27.7): what suits this phone, and the levels the rider may pick anyway. */
@Composable
internal fun MapDetailSection(
    selected: MapDetailChoice,
    advice: MapDetailAdvice,
    onSelect: (MapDetailChoice) -> Unit,
) {
    val colors = RideCompTheme.colors
    val suited = stringResource(advice.detail.nameRes())
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        SectionHeader(stringResource(R.string.map_detail_header), horizontalPadding = RideCompDimens.none)
        Text(
            text = stringResource(R.string.map_detail_advice, advice.ramGb, suited),
            style = RideCompTheme.typography.body,
            color = colors.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
                .background(colors.accentTint)
                .padding(RideCompDimens.spacingM),
        )
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            CHOICES.forEach { choice ->
                RadioCard(
                    title = stringResource(choice.detail?.nameRes() ?: R.string.map_detail_auto),
                    hint = choice.detail?.let { stringResource(it.hintRes()) } ?: autoHint(advice.detail, suited),
                    isSelected = choice == selected,
                    onClick = { onSelect(choice) },
                    warning = if (advice.isAbove(choice)) stringResource(R.string.map_detail_heavy) else null,
                )
            }
        }
    }
}

/** Battery saver is only worth a word where it changes something. */
@Composable
private fun autoHint(suitedDetail: MapDetail, suited: String): String = stringResource(
    if (suitedDetail == MapDetail.OFF) R.string.map_detail_auto_hint else R.string.map_detail_auto_hint_saver,
    suited,
)

@StringRes
private fun MapDetail.nameRes(): Int = when (this) {
    MapDetail.OFF -> R.string.map_detail_off
    MapDetail.LIGHT -> R.string.map_detail_light
    MapDetail.MEDIUM -> R.string.map_detail_medium
    MapDetail.FULL -> R.string.map_detail_full
}

@StringRes
private fun MapDetail.hintRes(): Int = when (this) {
    MapDetail.OFF -> R.string.map_detail_off_hint
    MapDetail.LIGHT -> R.string.map_detail_light_hint
    MapDetail.MEDIUM -> R.string.map_detail_medium_hint
    MapDetail.FULL -> R.string.map_detail_full_hint
}

@ThemePreviews
@Composable
private fun MapDetailPreview() {
    RideCompPreview {
        MapDetailSection(MapDetailChoice.AUTO, MapDetailAdvice(ramGb = 4, MapDetail.LIGHT), onSelect = {})
    }
}
