package com.ridecomp.feature.ride.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.engine.sensors.SensorAlert
import com.ridecomp.core.engine.sensors.SensorAlertType
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.feature.ride.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** One banner per sensor problem (T2.9). Lost = warning while it reconnects; low battery = info. */
@Composable
internal fun SensorBanners(alerts: List<SensorAlert>) {
    alerts.forEach { alert ->
        val sensorName = stringResource(alert.kind.nameRes())
        when (alert.type) {
            SensorAlertType.LOST -> SensorNotice(
                title = stringResource(R.string.ride_sensor_lost_title, sensorName),
                message = stringResource(R.string.ride_sensor_lost),
            )
            SensorAlertType.LOW_BATTERY -> AlertBanner(
                message = stringResource(R.string.ride_sensor_battery_low, sensorName, alert.batteryPercent ?: 0),
                severity = AlertSeverity.INFO,
                iconRes = UiR.drawable.ic_battery,
            )
        }
    }
}

/** Saved sensors that have not connected yet, all in one notice (T38.3f). */
@Composable
internal fun MissingSensorsNotice(missing: List<SensorKind>, isBluetoothOff: Boolean, onClose: () -> Unit) {
    if (missing.isEmpty()) return
    val names = missing.map { kind ->
        stringResource(
            when (kind) {
                SensorKind.HEART_RATE -> R.string.ride_sensor_missing_hr
                SensorKind.SPEED_CADENCE -> R.string.ride_sensor_missing_csc
                SensorKind.POWER -> R.string.ride_sensor_missing_power
            },
        )
    }.joinToString()
    // Turning the pedals wakes the sensors on the bike; a heart rate sensor has nothing to turn.
    val isOnBody = missing.all { it == SensorKind.HEART_RATE }
    SensorNotice(
        title = stringResource(R.string.ride_sensor_missing),
        message = when {
            isBluetoothOff -> stringResource(R.string.ride_sensor_missing_bluetooth)
            isOnBody -> stringResource(R.string.ride_sensor_missing_strap, names)
            else -> stringResource(R.string.ride_sensor_missing_pedal, names)
        },
        onClose = onClose,
    )
}

/** Quiet warning about a sensor: dark with a yellow edge, so the numbers stay the brightest thing (D-362). */
@Composable
private fun SensorNotice(title: String, message: String, onClose: (() -> Unit)? = null) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingXs)
            .clip(shape)
            .background(colors.warnTint)
            .border(RideCompDimens.borderSelected, colors.warn, shape)
            .padding(RideCompDimens.spacingSm)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Box(
            modifier = Modifier
                .size(RideCompDimens.iconTileSize)
                .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
                .background(colors.warn),
            contentAlignment = Alignment.Center,
        ) {
            // Decorative: the text says the same.
            Icon(painterResource(UiR.drawable.ic_bluetooth_off), contentDescription = null, tint = colors.onWarn)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = RideCompTheme.typography.title, color = colors.textPrimary)
            Text(message, style = RideCompTheme.typography.body, color = colors.warnText)
        }
        onClose?.let {
            IconSquareButton(
                iconRes = UiR.drawable.ic_close,
                contentDescription = stringResource(R.string.ride_sensor_missing_close),
                onClick = it,
                containerColor = Color.Transparent,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SensorNoticesPreview() {
    RideCompPreview {
        Column {
            MissingSensorsNotice(listOf(SensorKind.SPEED_CADENCE), isBluetoothOff = false) {}
            MissingSensorsNotice(listOf(SensorKind.HEART_RATE), isBluetoothOff = false) {}
            MissingSensorsNotice(listOf(SensorKind.HEART_RATE), isBluetoothOff = true) {}
            SensorBanners(listOf(SensorAlert(SensorKind.HEART_RATE, SensorAlertType.LOST)))
        }
    }
}
