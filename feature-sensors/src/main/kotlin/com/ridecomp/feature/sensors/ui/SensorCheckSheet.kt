package com.ridecomp.feature.sensors.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.SensorCheck
import com.ridecomp.core.engine.sensors.SensorCheckMetric
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.sensors.R
import com.ridecomp.feature.sensors.viewmodel.CheckedSensor
import com.ridecomp.ui.component.Badge
import com.ridecomp.ui.component.BadgeTone
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlin.math.roundToInt

/** "Is this one mine?": the live value of a sensor before it is saved (T38.3f, 13-UI-SCREENS #4). */
@Composable
internal fun SensorCheckSheet(
    checked: CheckedSensor,
    code: String?,
    formatter: UnitFormatter,
    speedUnit: String,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    RideCompBottomSheet(onDismissRequest = onClose) {
        SensorCheckContent(checked, code, formatter, speedUnit, onSave, onRetry, onClose)
    }
}

@Composable
private fun ColumnScope.SensorCheckContent(
    checked: CheckedSensor,
    code: String?,
    formatter: UnitFormatter,
    speedUnit: String,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val check = checked.check
    val isUnreachable = check == SensorCheck.Unreachable
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        CheckHeader(checked, code)
        if (isUnreachable) {
            CheckHint(
                stringResource(R.string.sensors_check_taken),
                stringResource(R.string.sensors_check_taken_hint),
                TextAlign.Start,
                Modifier.padding(top = RideCompDimens.spacingSm),
            )
        } else {
            LiveValue(check as? SensorCheck.Live, checked.expectedMetric(), formatter, speedUnit)
            checked.hint()?.let { (title, text) ->
                CheckHint(stringResource(title), stringResource(text), TextAlign.Center)
            }
        }
    }
    Row(
        modifier = Modifier.padding(top = RideCompDimens.spacingM),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        BigButton(
            text = stringResource(if (isUnreachable) R.string.sensors_check_other else R.string.sensors_check_not_mine),
            onClick = onClose,
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
        BigButton(
            text = stringResource(if (isUnreachable) R.string.sensors_check_retry else R.string.sensors_check_save),
            onClick = if (isUnreachable) onRetry else onSave,
            isEnabled = isUnreachable || checked.isKnown,
            // Stands out once there is a value to judge by.
            style = if (isUnreachable || check.isMoving()) BigButtonStyle.PRIMARY else BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CheckHeader(checked: CheckedSensor, code: String?) {
    val colors = RideCompTheme.colors
    val kind = checked.sensor.kinds.firstOrNull()
    val status = when (val check = checked.check) {
        is SensorCheck.Live ->
            if (check.isConnected) R.string.sensors_check_connected else R.string.sensors_check_dropped
        SensorCheck.Connecting -> R.string.sensors_check_connecting
        SensorCheck.Unreachable, SensorCheck.NoSupportedService -> R.string.sensors_check_failed
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        IconTile(
            kind.iconRes(),
            tint = if (checked.check == SensorCheck.Unreachable) colors.textSecondary else kind.tint(),
        )
        Column(Modifier.weight(1f)) {
            NameWithCode(checked.name, code, RideCompTheme.typography.title, Modifier.semantics { heading() })
            Text(stringResource(status), style = RideCompTheme.typography.caption, color = colors.textSecondary)
        }
    }
}

/** The name, and the code that tells it apart from another device with the same name. */
@Composable
internal fun NameWithCode(name: String, code: String?, style: TextStyle, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        Text(
            name,
            style = style,
            color = RideCompTheme.colors.textPrimary,
            modifier = Modifier.weight(1f, fill = false),
        )
        code?.let { Badge(it, tone = BadgeTone.CODE) }
    }
}

@Composable
private fun LiveValue(
    live: SensorCheck.Live?,
    metric: SensorCheckMetric?,
    formatter: UnitFormatter,
    speedUnit: String,
) {
    val colors = RideCompTheme.colors
    val value = live?.value
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = RideCompDimens.spacingM)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS, Alignment.CenterHorizontally),
    ) {
        Text(
            text = if (metric == SensorCheckMetric.SPEED) {
                formatter.speed(value)
            } else {
                formatter.integer(value?.roundToInt())
            },
            style = RideCompTheme.typography.hugeNumber,
            color = if (value == null) colors.textSecondary else colors.textPrimary,
            modifier = Modifier.alignByBaseline(),
        )
        metric?.let {
            Text(
                text = it.unit(speedUnit),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textSecondary,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

@Composable
internal fun CheckHint(title: String, text: String, align: TextAlign, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(top = RideCompDimens.spacingSm),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Text(
            text = title,
            style = RideCompTheme.typography.cardTitle,
            color = colors.textPrimary,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = text,
            style = RideCompTheme.typography.body,
            color = colors.textSecondary,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SensorCheckMetric.unit(speedUnit: String): String = when (this) {
    SensorCheckMetric.HEART_RATE -> stringResource(R.string.sensors_unit_bpm)
    SensorCheckMetric.CADENCE -> stringResource(R.string.sensors_unit_rpm)
    SensorCheckMetric.SPEED -> speedUnit
    SensorCheckMetric.POWER -> stringResource(R.string.sensors_unit_watt)
}

/** What it measures, also before it is connected; null while speed and cadence are both possible. */
private fun CheckedSensor.expectedMetric(): SensorCheckMetric? = (check as? SensorCheck.Live)?.metric ?: when {
    SensorKind.POWER in sensor.kinds -> SensorCheckMetric.POWER
    SensorKind.HEART_RATE in sensor.kinds && SensorKind.SPEED_CADENCE !in sensor.kinds -> SensorCheckMetric.HEART_RATE
    else -> null
}

private fun SensorCheck.isMoving(): Boolean = this is SensorCheck.Live && (value ?: 0.0) > 0

/** Title and text: what to do so the value proves whose sensor this is. Nothing for a device not identified yet. */
internal fun CheckedSensor.hint(): Pair<Int, Int>? {
    val check = check
    val metric = expectedMetric()
    return when {
        !isKnown -> null
        check is SensorCheck.Live && !check.isConnected ->
            R.string.sensors_check_dropped_title to R.string.sensors_check_dropped_hint
        metric == SensorCheckMetric.HEART_RATE -> R.string.sensors_check_move to R.string.sensors_check_move_hint
        check.isMoving() -> R.string.sensors_check_follows to R.string.sensors_check_stop
        else -> when (metric) {
            SensorCheckMetric.SPEED -> R.string.sensors_check_wheel
            null -> R.string.sensors_check_pedal_or_wheel
            else -> R.string.sensors_check_pedal
        } to R.string.sensors_check_rises
    }
}

private val previewStrap = DiscoveredSensor("C0:4F:2A", "HRM-Dual", setOf(SensorKind.HEART_RATE), -60)
private val previewCadence = DiscoveredSensor("C0:7C:1E", "Cadence S3", setOf(SensorKind.SPEED_CADENCE), -60)

@Composable
private fun CheckPreview(sensor: DiscoveredSensor, check: SensorCheck) {
    RideCompPreview {
        Column {
            SensorCheckContent(
                checked = CheckedSensor(sensor, sensor.name.orEmpty(), check),
                code = "4F2A",
                formatter = UnitFormatter(UnitSystem.METRIC),
                speedUnit = "km/h",
                onSave = {},
                onRetry = {},
                onClose = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun CadenceCheckPreview() {
    CheckPreview(previewCadence, SensorCheck.Live(previewCadence, SensorCheckMetric.CADENCE, 64.0, isConnected = true))
}

@ThemePreviews
@Composable
private fun UnreachableCheckPreview() {
    CheckPreview(previewStrap, SensorCheck.Unreachable)
}
