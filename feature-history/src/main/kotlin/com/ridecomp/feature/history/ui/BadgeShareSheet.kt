package com.ridecomp.feature.history.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgeShareUiEvent
import com.ridecomp.feature.history.viewmodel.BadgeShareViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.SegmentedTabs
import com.ridecomp.ui.component.SheetAction
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.persistentListOf
import org.koin.androidx.compose.koinViewModel

/** The card of a badge or stamp, to send on (T39.4): the real picture is only made after the tap. */
@Composable
internal fun BadgeShareSheet(
    slot: BadgeSlot,
    onDismiss: () -> Unit,
    bikeNames: Map<String, String> = emptyMap(),
    viewModel: BadgeShareViewModel = koinViewModel(key = slot.id),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RideCompBottomSheet(
        // The view model outlives the sheet: without this it would share by itself when opened again.
        onDismissRequest = {
            viewModel.onEvent(BadgeShareUiEvent.Closed)
            onDismiss()
        },
        closeLabel = stringResource(R.string.badges_close),
        action = SheetAction(
            label = stringResource(R.string.badges_share),
            onClick = { viewModel.onEvent(BadgeShareUiEvent.Share) },
            iconRes = UiR.drawable.ic_share,
            isEnabled = !state.isSharing,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(RideCompDimens.badgeCardPreview),
            contentAlignment = Alignment.Center,
        ) { BadgeCardPreview(slot, state.format, bikeNames) }
        SegmentedTabs(
            tabs = persistentListOf(
                stringResource(R.string.badge_card_story),
                stringResource(R.string.badge_card_square),
            ),
            selectedIndex = state.format.ordinal,
            onSelect = { viewModel.onEvent(BadgeShareUiEvent.FormatPicked(ShareFormat.entries[it])) },
            modifier = Modifier.padding(top = RideCompDimens.spacingM),
        )
        if (state.isFailed) {
            Text(
                text = stringResource(R.string.badge_card_failed),
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.danger,
                modifier = Modifier.padding(top = RideCompDimens.spacingS),
            )
        }
    }
    if (state.isSharing) {
        CardCapture(
            format = state.format,
            density = BADGE_CARD_DENSITY,
            onCaptured = { viewModel.onEvent(BadgeShareUiEvent.Captured(it)) },
            onFailed = { viewModel.onEvent(BadgeShareUiEvent.CaptureFailed) },
        ) { BadgeShareCard(slot, state.format, bikeNames) }
    }
}

/** The card as large as there is room for, drawn in its own dp. */
@Composable
internal fun BadgeCardPreview(
    slot: BadgeSlot,
    format: ShareFormat,
    bikeNames: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(format.widthPx.toFloat() / format.heightPx)
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall)),
    ) {
        val density = Density(constraints.maxWidth.toFloat() / BADGE_CARD_WIDTH_DP, fontScale = 1f)
        CompositionLocalProvider(LocalDensity provides density) { BadgeShareCard(slot, format, bikeNames) }
    }
}
