package com.ridecomp.feature.history.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.share.ShareCardConfig
import com.ridecomp.core.model.MonthTotals
import com.ridecomp.core.model.RideHighlight
import com.ridecomp.core.model.YearSummary
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.YearInRideUiEvent
import com.ridecomp.feature.history.viewmodel.YearInRideUiState
import com.ridecomp.feature.history.viewmodel.YearInRideViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.TopBarBack
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass
import java.time.Instant
import org.koin.androidx.compose.koinViewModel

/** "Year in Ride" recap (T22.3, mockup T22.0): totals, best month, longest ride and PRs of a year. */
@Composable
fun YearInRideRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: YearInRideViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    YearInRideScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack, modifier = modifier)
}

@Composable
fun YearInRideScreen(
    state: YearInRideUiState,
    onEvent: (YearInRideUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    ScreenScaffold(modifier = modifier) {
        YearHeader(state = state, onEvent = onEvent, onBack = onBack)
        when {
            state.isLoadFailed -> EmptyState(message = stringResource(R.string.year_in_ride_load_failed))
            state.summary.rideCount > 0 -> Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
                    .padding(bottom = RideCompDimens.screenPaddingBottom),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
            ) {
                YearRecap(state.summary, format, Modifier.height(RideCompDimens.chartHeightLarge))
                ShareButton(state, onEvent)
            }
            !state.isLoading -> EmptyState(message = stringResource(R.string.year_in_ride_empty, state.summary.year))
        }
    }
    if (state.isSharing) {
        ShareCardCapture(
            summary = state.summary,
            format = format,
            onCaptured = { onEvent(YearInRideUiEvent.Captured(it)) },
            onFailed = { onEvent(YearInRideUiEvent.ShareFailed) },
        )
    }
}

@Composable
private fun ShareButton(state: YearInRideUiState, onEvent: (YearInRideUiEvent) -> Unit) {
    BigButton(
        text = stringResource(R.string.year_in_ride_share),
        onClick = { onEvent(YearInRideUiEvent.Share) },
        isEnabled = !state.isSharing,
        style = BigButtonStyle.SECONDARY,
        iconRes = UiR.drawable.ic_share,
    )
    if (state.isShareFailed) {
        Text(
            text = stringResource(R.string.year_in_ride_share_failed),
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.danger,
        )
    }
}

/**
 * Draws the recap once at its real pixel size into a graphics layer that is never shown, then hands the
 * bitmap to the ViewModel for PNG encoding off the main thread (same pattern as the ride share card).
 * The density is fixed, so every phone and font size makes the same picture.
 */
@Composable
private fun ShareCardCapture(
    summary: YearSummary,
    format: UnitFormatter,
    onCaptured: (ImageBitmap) -> Unit,
    onFailed: () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    CompositionLocalProvider(LocalDensity provides Density(SHARE_DENSITY, fontScale = 1f)) {
        val size = with(LocalDensity.current) { ShareCardConfig.SQUARE_SIZE_PX.toDp() }
        Box(modifier = Modifier.size(0.dp).clipToBounds()) {
            Column(
                modifier = Modifier
                    .requiredSize(size, size)
                    // Before the background, or the picture is transparent.
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() } }
                    .background(RideCompTheme.colors.bg)
                    .padding(RideCompDimens.spacingL),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
            ) {
                Text(
                    text = stringResource(R.string.year_in_ride_card_title, summary.year),
                    style = RideCompTheme.typography.title,
                    color = RideCompTheme.colors.textPrimary,
                )
                YearRecap(summary, format, Modifier.weight(1f))
            }
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        // A capture this large can run out of memory on a low-end phone (BAT/MEM budget); shown, never a crash.
        runCatchingCancellable { layer.toImageBitmap() }.fold(onCaptured) { onFailed() }
    }
}

/** Back, title and the year on one line; narrow screens put the year below. */
@Composable
private fun YearHeader(state: YearInRideUiState, onEvent: (YearInRideUiEvent) -> Unit, onBack: () -> Unit) {
    val title = stringResource(R.string.year_in_ride_title)
    val padding = Modifier
        .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
        .padding(top = RideCompDimens.screenPaddingTop, bottom = RideCompDimens.blockGap)
    if (RideCompTheme.widthClass == WindowWidthClass.COMPACT) {
        Column(modifier = padding) {
            TopBarBack(title = title, onBack = onBack, backLabel = title)
            YearSelector(state, onEvent)
        }
    } else {
        Row(modifier = padding, verticalAlignment = Alignment.CenterVertically) {
            TopBarBack(title = title, onBack = onBack, backLabel = title, modifier = Modifier.weight(1f))
            YearSelector(state, onEvent)
        }
    }
}

@Composable
private fun YearSelector(state: YearInRideUiState, onEvent: (YearInRideUiEvent) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        YearArrow(R.string.year_in_ride_previous_year, UiR.drawable.ic_arrow_back, isEnabled = true) {
            onEvent(YearInRideUiEvent.PreviousYear)
        }
        Text(
            text = state.summary.year.toString(),
            style = RideCompTheme.typography.title,
            color = RideCompTheme.colors.textPrimary,
        )
        YearArrow(R.string.year_in_ride_next_year, UiR.drawable.ic_chevron_right, state.hasNextYear) {
            onEvent(YearInRideUiEvent.NextYear)
        }
    }
}

@Composable
private fun YearArrow(@StringRes labelRes: Int, @DrawableRes iconRes: Int, isEnabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = isEnabled, modifier = Modifier.size(RideCompDimens.touchTargetMin)) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = stringResource(labelRes),
            tint = if (isEnabled) RideCompTheme.colors.textPrimary else RideCompTheme.colors.disabled,
            modifier = Modifier.size(RideCompDimens.iconSize),
        )
    }
}

/** 1080 px drawn as 540 dp. */
private const val SHARE_DENSITY = 2f

@ThemePreviews
@Composable
private fun YearInRideScreenPreview() {
    RideCompPreview {
        YearInRideScreen(
            state = YearInRideUiState(
                summary = YearSummary(
                    year = 2026,
                    rideCount = 42,
                    totalDistanceM = 1_200_000.0,
                    totalMovingS = 180_000,
                    totalAscentM = 15_000.0,
                    months = List(12) { MonthTotals(month = it + 1, distanceM = (it % 6 + 1) * 50_000.0) },
                    bestMonth = MonthTotals(month = 6, distanceM = 300_000.0, movingS = 40_000, ascentM = 4_000.0),
                    longestRide = RideHighlight(1, "Gowes Pagi", Instant.now().toEpochMilli(), 120_000.0),
                    prCount = 5,
                ),
                isLoading = false,
            ),
            onEvent = {},
            onBack = {},
        )
    }
}
