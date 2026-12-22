package com.ridecomp.feature.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.ridecomp.ui.component.Badge
import com.ridecomp.ui.component.BadgeTone
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.StatGrid
import com.ridecomp.ui.component.StatItem
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.Instant
import java.time.Month
import java.time.format.TextStyle
import kotlinx.collections.immutable.persistentListOf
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
    ScreenScaffold(modifier = modifier, title = stringResource(R.string.year_in_ride_title), onBack = onBack) {
        YearSelector(year = state.summary.year, onEvent = onEvent)
        if (state.isLoadFailed) {
            EmptyState(message = stringResource(R.string.year_in_ride_load_failed))
        } else if (state.summary.rideCount == 0) {
            EmptyState(message = stringResource(R.string.year_in_ride_empty))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
                TotalsCard(state.summary, format)
                state.summary.bestMonth?.let { BestMonthCard(it, format) }
                state.summary.longestRide?.let { LongestRideCard(it, format) }
                BigButton(
                    text = stringResource(R.string.year_in_ride_share),
                    onClick = { onEvent(YearInRideUiEvent.Share) },
                    isEnabled = !state.isSharing,
                    style = BigButtonStyle.SECONDARY,
                )
            }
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

/**
 * Draws the recap card once at its real pixel size into a graphics layer that is never shown, then hands the
 * bitmap to the ViewModel for PNG encoding off the main thread (same pattern as the ride share card).
 */
@Composable
private fun ShareCardCapture(
    summary: YearSummary,
    format: UnitFormatter,
    onCaptured: (androidx.compose.ui.graphics.ImageBitmap) -> Unit,
    onFailed: () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val size = with(density) { ShareCardConfig.SQUARE_SIZE_PX.toDp() }
    Box(modifier = Modifier.size(0.dp).clipToBounds()) {
        Column(
            modifier = Modifier
                .requiredSize(size, size)
                .background(RideCompTheme.colors.bg)
                .padding(RideCompDimens.screenPaddingHorizontal)
                .drawWithContent { layer.record { this@drawWithContent.drawContent() } },
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        ) {
            Text(
                text = stringResource(R.string.year_in_ride_card_title, summary.year),
                style = RideCompTheme.typography.screenTitle,
                color = RideCompTheme.colors.textPrimary,
            )
            TotalsCard(summary, format)
            summary.bestMonth?.let { BestMonthCard(it, format) }
            summary.longestRide?.let { LongestRideCard(it, format) }
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        // A capture this large can run out of memory on a low-end phone (BAT/MEM budget); shown, never a crash.
        runCatchingCancellable { layer.toImageBitmap() }.fold(onCaptured) { onFailed() }
    }
}

@Composable
private fun YearSelector(year: Int, onEvent: (YearInRideUiEvent) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BigButton(
            text = stringResource(R.string.year_in_ride_previous_year),
            onClick = { onEvent(YearInRideUiEvent.PreviousYear) },
            modifier = Modifier.weight(1f),
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.COMPACT,
        )
        Text(
            text = year.toString(),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = RideCompTheme.typography.screenTitle,
            color = RideCompTheme.colors.textPrimary,
        )
        BigButton(
            text = stringResource(R.string.year_in_ride_next_year),
            onClick = { onEvent(YearInRideUiEvent.NextYear) },
            modifier = Modifier.weight(1f),
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.COMPACT,
        )
    }
}

@Composable
private fun TotalsCard(summary: YearSummary, format: UnitFormatter) {
    RideCompCard {
        StatGrid(
            items = persistentListOf(
                StatItem(
                    label = stringResource(R.string.year_in_ride_distance),
                    value = format.distance(summary.totalDistanceM),
                    unit = format.distanceUnit,
                ),
                StatItem(
                    label = stringResource(R.string.year_in_ride_time),
                    value = format.duration(summary.totalMovingS * MS_PER_S),
                ),
                StatItem(
                    label = stringResource(R.string.year_in_ride_climbing),
                    value = format.elevation(summary.totalAscentM),
                    unit = format.elevationUnit,
                ),
                StatItem(label = stringResource(R.string.year_in_ride_rides), value = summary.rideCount.toString()),
                StatItem(label = stringResource(R.string.year_in_ride_prs), value = summary.prCount.toString()),
            ),
        )
    }
}

@Composable
private fun BestMonthCard(month: MonthTotals, format: UnitFormatter) {
    val locale = LocalConfiguration.current.locales[0]
    RideCompCard {
        Badge(text = stringResource(R.string.year_in_ride_best_month), tone = BadgeTone.OK)
        Text(
            text = Month.of(month.month).getDisplayName(TextStyle.FULL, locale),
            style = RideCompTheme.typography.cardTitle,
            color = RideCompTheme.colors.textPrimary,
        )
        StatGrid(
            items = persistentListOf(
                StatItem(
                    label = stringResource(R.string.year_in_ride_distance),
                    value = format.distance(month.distanceM),
                    unit = format.distanceUnit,
                ),
                StatItem(
                    label = stringResource(R.string.year_in_ride_climbing),
                    value = format.elevation(month.ascentM),
                    unit = format.elevationUnit,
                ),
            ),
            columns = BEST_MONTH_STAT_COLUMNS,
        )
    }
}

@Composable
private fun LongestRideCard(ride: RideHighlight, format: UnitFormatter) {
    RideCompCard {
        Badge(text = stringResource(R.string.year_in_ride_longest_ride), tone = BadgeTone.ACCENT)
        Text(text = ride.name, style = RideCompTheme.typography.cardTitle, color = RideCompTheme.colors.textPrimary)
        Text(
            text = stringResource(
                R.string.year_in_ride_distance_value,
                format.distance(ride.distanceM),
                format.distanceUnit,
            ),
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textSecondary,
        )
    }
}

private const val MS_PER_S = 1_000L
private const val BEST_MONTH_STAT_COLUMNS = 2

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
