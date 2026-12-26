package com.ridecomp.feature.settings.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapStutterOffer
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.SmallScreenPreviews
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** Over a map that stuttered (T27.7): go to the lighter level, or keep this one. */
@Composable
fun MapStutterCard(offer: MapStutterOffer, onSwitch: () -> Unit, onKeep: () -> Unit, modifier: Modifier = Modifier) {
    val lighter = stringResource(offer.to.nameRes())
    RideCompCard(
        modifier = modifier
            .border(
                RideCompDimens.borderThin,
                RideCompTheme.colors.divider,
                RoundedCornerShape(RideCompDimens.cornerRadiusCard),
            )
            // A tap on the card is not a tap on the map behind it, which would add a point to a drawn route.
            .pointerInput(Unit) {}
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        MapQuestion(
            title = stringResource(R.string.map_stutter_title),
            text = stringResource(
                R.string.map_stutter_text,
                lighter,
                stringResource(R.string.settings_title),
                stringResource(R.string.settings_offline_maps),
            ),
            confirm = stringResource(R.string.map_stutter_switch, lighter),
            onConfirm = onSwitch,
            cancel = stringResource(R.string.map_stutter_keep, stringResource(offer.from.nameRes())),
            onCancel = onKeep,
        )
    }
}

/** A question with two answers. The buttons stay on screen; only the text scrolls (320 dp, large font). */
@Composable
internal fun ColumnScope.MapQuestion(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    cancel: String,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        Text(text = title, style = RideCompTheme.typography.title, color = RideCompTheme.colors.textPrimary)
        Text(text = text, style = RideCompTheme.typography.body, color = RideCompTheme.colors.textSecondary)
    }
    Column(
        modifier = Modifier.padding(top = RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        BigButton(text = confirm, onClick = onConfirm, size = BigButtonSize.TERTIARY)
        BigButton(
            text = cancel,
            onClick = onCancel,
            style = BigButtonStyle.OUTLINE,
            size = BigButtonSize.TERTIARY,
        )
    }
}

@ThemePreviews
@SmallScreenPreviews
@Composable
private fun MapStutterCardPreview() {
    RideCompPreview {
        MapStutterCard(MapStutterOffer(MapDetail.FULL, MapDetail.LIGHT), onSwitch = {}, onKeep = {})
    }
}
