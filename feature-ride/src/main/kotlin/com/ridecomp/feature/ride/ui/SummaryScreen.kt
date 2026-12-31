package com.ridecomp.feature.ride.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.Bike
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.viewmodel.SummaryEffect
import com.ridecomp.feature.ride.viewmodel.SummaryUiEvent
import com.ridecomp.feature.ride.viewmodel.SummaryUiState
import com.ridecomp.feature.ride.viewmodel.SummaryViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.StatGrid
import com.ridecomp.ui.component.StatItem
import com.ridecomp.ui.component.TrackSketch
import com.ridecomp.ui.component.ValueWithUnit
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.isLandscape
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel

/** Summary after finishing (T1.12, 13-UI-SCREENS #10): name, totals, SIMPAN, Lanjutkan or Buang. */
@Composable
fun SummaryRoute(
    onSaved: (activityId: Long) -> Unit,
    onContinued: () -> Unit,
    onDiscarded: () -> Unit,
    modifier: Modifier = Modifier,
    newRecordsContent: (@Composable (activityId: Long) -> Unit)? = null,
    viewModel: SummaryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is SummaryEffect.Saved -> onSaved(effect.activityId)
            SummaryEffect.Continued -> onContinued()
            SummaryEffect.Discarded -> onDiscarded()
        }
    }
    SummaryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        newRecordsContent = newRecordsContent,
        modifier = modifier,
    )
}

/** [newRecordsContent] is the "new records" card of the training feature, provided by the app (ARCH-02). */
@Composable
fun SummaryScreen(
    state: SummaryUiState,
    onEvent: (SummaryUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    newRecordsContent: (@Composable (activityId: Long) -> Unit)? = null,
) {
    var isDiscardDialogShown by remember { mutableStateOf(false) }
    val formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    // On its side the phone is too low for buttons that stay.
    val isLow = isLandscape()
    val buttons: @Composable () -> Unit = { SummaryButtons(state, onEvent) { isDiscardDialogShown = true } }
    ScreenScaffold(modifier = modifier.imePadding(), title = stringResource(R.string.summary_title)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RideCompDimens.screenPaddingHorizontal),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            // Also while the line loads, so the page below does not jump.
            if (state.points == null || state.points.size > 1) {
                TrackSketch(
                    points = state.points ?: persistentListOf(),
                    description = stringResource(R.string.summary_track),
                    lineColor = RideCompTheme.colors.accent,
                )
            }
            ValueWithUnit(
                formatter.distance(state.live.distanceM),
                formatter.distanceUnit,
                style = RideCompTheme.typography.display,
            )
            StatGrid(summaryStats(state.live, formatter))
            state.activityId?.let { id -> newRecordsContent?.invoke(id) }
            val measuredMm = state.live.suggestedWheelMm
            if (measuredMm != null && state.bike != null) {
                WheelSizeCard(state.bike.wheelCircumferenceMm, measuredMm) {
                    onEvent(SummaryUiEvent.UseMeasuredWheel)
                }
            }
            RideCompTextField(
                label = stringResource(R.string.summary_name),
                value = state.name,
                onValueChange = { onEvent(SummaryUiEvent.NameChanged(it)) },
            )
            Text(
                text = stringResource(R.string.summary_export_hint),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
            if (isLow) buttons()
        }
        if (!isLow) {
            Box(Modifier.padding(horizontal = RideCompDimens.screenPaddingHorizontal)) { buttons() }
        }
    }
    if (isDiscardDialogShown) {
        ConfirmDialog(
            title = stringResource(R.string.ride_discard_title),
            message = stringResource(R.string.ride_discard_message),
            confirmLabel = stringResource(R.string.ride_discard),
            dismissLabel = stringResource(R.string.ride_cancel),
            onConfirm = {
                isDiscardDialogShown = false
                onEvent(SummaryUiEvent.Discard)
            },
            onDismiss = { isDiscardDialogShown = false },
        )
    }
}

/** The bike's wheel ([setMm]) is not as big as GPS says (T38.5). Nothing changes unless the rider wants it to. */
@Composable
private fun WheelSizeCard(setMm: Int, measuredMm: Int, onUse: () -> Unit) {
    val colors = RideCompTheme.colors
    val isUsed = setMm == measuredMm
    // Of the real distance, not of the one on the screen.
    val offPercent = abs(1 - setMm.toDouble() / measuredMm) * Units.PERCENT
    RideCompCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            IconTile(
                if (isUsed) UiR.drawable.ic_check else UiR.drawable.ic_cadence,
                tint = if (isUsed) colors.ok else colors.track,
            )
            Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
                Text(
                    text = if (isUsed) {
                        stringResource(R.string.summary_wheel_used, measuredMm)
                    } else {
                        stringResource(R.string.summary_wheel_title)
                    },
                    style = RideCompTheme.typography.cardTitle,
                    color = colors.textPrimary,
                )
                Text(
                    text = when {
                        isUsed -> stringResource(R.string.summary_wheel_used_text)
                        measuredMm > setMm ->
                            stringResource(R.string.summary_wheel_short, measuredMm, setMm, offPercent)
                        else -> stringResource(R.string.summary_wheel_long, measuredMm, setMm, offPercent)
                    },
                    style = RideCompTheme.typography.body,
                    color = colors.textTertiary,
                )
            }
        }
        if (!isUsed) {
            BigButton(
                text = stringResource(R.string.summary_wheel_use, measuredMm),
                onClick = onUse,
                style = BigButtonStyle.RAISED,
            )
        }
    }
}

@Composable
private fun SummaryButtons(state: SummaryUiState, onEvent: (SummaryUiEvent) -> Unit, onDiscard: () -> Unit) {
    val isReady = !state.isWorking && state.activityId != null
    Column(modifier = Modifier.padding(vertical = RideCompDimens.spacingSm)) {
        if (state.hasContinueFailed) {
            Text(
                text = stringResource(R.string.summary_continue_failed),
                modifier = Modifier.padding(bottom = RideCompDimens.spacingSm),
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.danger,
            )
        }
        BigButton(
            text = stringResource(R.string.summary_save),
            onClick = { onEvent(SummaryUiEvent.Save) },
            isEnabled = isReady,
            size = BigButtonSize.SECONDARY,
        )
        BigButton(
            text = stringResource(R.string.summary_continue),
            onClick = { onEvent(SummaryUiEvent.Continue) },
            modifier = Modifier.padding(top = RideCompDimens.spacingSm),
            style = BigButtonStyle.SECONDARY,
            isEnabled = isReady,
            iconRes = UiR.drawable.ic_play,
        )
        if (!state.live.isReopened) {
            BigButton(
                text = stringResource(R.string.ride_discard),
                onClick = onDiscard,
                style = BigButtonStyle.TEXT_DANGER,
                isEnabled = !state.isWorking,
            )
        }
    }
}

/**
 * The statistics under the distance of 13-UI-SCREENS #10. Without a power meter the estimate is labelled EST and is
 * never written to the FIT power field (CLAUDE.md).
 */
@Composable
private fun summaryStats(live: LiveRide, f: UnitFormatter): ImmutableList<StatItem> {
    val sensors = live.sensors
    val hasPowerMeter = sensors.snapshot.hasPowerMeter
    return listOfNotNull(
        StatItem(stringResource(R.string.summary_moving), f.duration(live.movingMs)),
        StatItem(
            stringResource(R.string.summary_ascent),
            f.elevation(live.elevation.ascentM),
            unit = f.elevationUnit,
        ),
        StatItem(
            stringResource(R.string.summary_avg_speed),
            f.speed(live.avgSpeedMps.takeIf { live.movingMs > 0 }),
            unit = f.speedUnit,
        ),
        StatItem(stringResource(R.string.summary_max_speed), f.speed(live.maxSpeedMps), unit = f.speedUnit),
        // Sensor values only when the ride has them: no "--" cells for riders without sensors (D-86).
        sensors.avgHeartRateBpm?.let { bpm ->
            val unit = stringResource(R.string.unit_bpm)
            StatItem(
                stringResource(R.string.summary_hr),
                f.integer(bpm),
                stringResource(R.string.summary_max, f.integer(sensors.maxHeartRateBpm), unit),
                unit = unit,
            )
        },
        sensors.avgCadenceRpm?.let { rpm ->
            StatItem(
                stringResource(R.string.summary_cadence),
                f.integer(rpm),
                unit = stringResource(R.string.unit_rpm),
            )
        },
        StatItem(
            stringResource(if (hasPowerMeter) R.string.summary_power else R.string.summary_power_estimate),
            f.integer(if (hasPowerMeter) sensors.avgPowerW else sensors.avgEstimatedPowerW),
            isLabelWarn = !hasPowerMeter,
            unit = stringResource(R.string.unit_watt),
        ),
        StatItem(
            stringResource(R.string.summary_calories),
            f.integer(sensors.calories),
            unit = stringResource(R.string.unit_kcal),
        ),
        live.lap?.number?.let { laps -> StatItem(stringResource(R.string.summary_laps), f.integer(laps)) },
    ).toImmutableList()
}

@ThemePreviews
@Composable
private fun SummaryScreenPreview() {
    val state = SummaryUiState(
        live = LiveRide(suggestedWheelMm = 2_131),
        name = "Gowes Pagi",
        activityId = 1,
        bike = Bike(profileId = 1),
    )
    RideCompPreview { SummaryScreen(state = state, onEvent = {}) }
}
