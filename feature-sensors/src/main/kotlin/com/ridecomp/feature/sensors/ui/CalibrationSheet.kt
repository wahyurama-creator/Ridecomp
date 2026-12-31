package com.ridecomp.feature.sensors.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.ZeroOffsetResult
import com.ridecomp.feature.sensors.R
import com.ridecomp.feature.sensors.viewmodel.Calibration
import com.ridecomp.feature.sensors.viewmodel.SensorsUiEvent
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.Step
import com.ridecomp.ui.component.StepList
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.thenIf
import kotlinx.collections.immutable.persistentListOf

/** Sets the zero of a power meter: the steps, the wait, and how it ended (T38.6, 13-UI-SCREENS #4). */
@Composable
internal fun CalibrationSheet(calibration: Calibration, onEvent: (SensorsUiEvent) -> Unit) {
    RideCompBottomSheet(onDismissRequest = { onEvent(SensorsUiEvent.CloseCalibration) }) {
        CalibrationContent(calibration, onEvent)
    }
}

@Composable
private fun ColumnScope.CalibrationContent(calibration: Calibration, onEvent: (SensorsUiEvent) -> Unit) {
    val result = calibration.result
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        CalibrationHeader(calibration.sensor.name)
        if (result == null && !calibration.isRunning) {
            StepList(
                steps = persistentListOf(
                    Step(stringResource(R.string.sensors_zero_step_stand)),
                    Step(stringResource(R.string.sensors_zero_step_wake)),
                    Step(stringResource(R.string.sensors_zero_step_still)),
                ),
                modifier = Modifier.padding(top = RideCompDimens.spacingSm),
            )
        } else {
            val (title, text) = result.message()
            CheckHint(
                title,
                text,
                TextAlign.Start,
                // The screen going dark would end it (ON_STOP).
                Modifier.padding(top = RideCompDimens.spacingSm).thenIf(calibration.isRunning) { keepScreenOn() },
            )
        }
    }
    CalibrationButtons(calibration, onEvent)
}

@Composable
private fun CalibrationButtons(calibration: Calibration, onEvent: (SensorsUiEvent) -> Unit) {
    val result = calibration.result
    val canStart = !calibration.isRunning && result !is ZeroOffsetResult.Done && result != ZeroOffsetResult.Unsupported
    Row(
        modifier = Modifier.padding(top = RideCompDimens.spacingM),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        BigButton(
            text = stringResource(if (result == null) R.string.sensors_cancel else R.string.sensors_zero_close),
            onClick = { onEvent(SensorsUiEvent.CloseCalibration) },
            style = if (canStart || result == null) BigButtonStyle.SECONDARY else BigButtonStyle.PRIMARY,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
        if (canStart) {
            BigButton(
                text = stringResource(if (result == null) R.string.sensors_zero_start else R.string.sensors_zero_again),
                onClick = { onEvent(SensorsUiEvent.StartCalibration) },
                size = BigButtonSize.TERTIARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Title and text; null while the meter is being asked. */
@Composable
private fun ZeroOffsetResult?.message(): Pair<String, String> = when (this) {
    null -> texts(R.string.sensors_zero_running, R.string.sensors_zero_running_hint)
    is ZeroOffsetResult.Done -> {
        val hint = offset?.let { stringResource(R.string.sensors_zero_done_offset, it) }
            ?: stringResource(R.string.sensors_zero_done_hint)
        stringResource(R.string.sensors_zero_done) to hint
    }
    ZeroOffsetResult.Refused -> texts(R.string.sensors_zero_refused, R.string.sensors_zero_refused_hint)
    ZeroOffsetResult.NoAnswer -> texts(R.string.sensors_zero_no_answer, R.string.sensors_zero_no_answer_hint)
    ZeroOffsetResult.Unsupported -> texts(R.string.sensors_zero_unsupported, R.string.sensors_zero_unsupported_hint)
}

@Composable
private fun texts(@StringRes title: Int, @StringRes text: Int) = stringResource(title) to stringResource(text)

@Composable
private fun CalibrationHeader(name: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        IconTile(UiR.drawable.ic_power, tint = RideCompTheme.colors.warnText)
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.sensors_zero),
                style = RideCompTheme.typography.title,
                color = RideCompTheme.colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(name, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
        }
    }
}

private val previewMeter = SavedSensor("EE:FF", "Power Meter", setOf(SensorKind.POWER))

@Composable
private fun CalibrationPreview(calibration: Calibration) {
    RideCompPreview { Column { CalibrationContent(calibration, onEvent = {}) } }
}

@ThemePreviews
@Composable
private fun CalibrationStepsPreview() {
    CalibrationPreview(Calibration(previewMeter))
}

@ThemePreviews
@Composable
private fun CalibrationDonePreview() {
    CalibrationPreview(Calibration(previewMeter, result = ZeroOffsetResult.Done(offset = 842)))
}
