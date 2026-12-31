package com.ridecomp.feature.sensors.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.isBatteryLow
import com.ridecomp.core.engine.sensors.isLikelyWatch
import com.ridecomp.core.engine.sensors.sharedNames
import com.ridecomp.core.engine.sensors.shortSensorCode
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ScanBlocker
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.sensors.R
import com.ridecomp.feature.sensors.viewmodel.SensorsUiEvent
import com.ridecomp.feature.sensors.viewmodel.SensorsUiState
import com.ridecomp.feature.sensors.viewmodel.SensorsViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.BannerAction
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.koin.androidx.compose.koinViewModel

/** Permissions a BLE scan needs on this Android version (03-ARCHITECTURE §2). */
private fun blePermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
} else {
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
}

/** Sensors entry point (UI-01, T2.1). The scan stops when the screen is no longer visible (BAT-04). */
@Composable
fun SensorsRoute(
    onOpenWatchGuide: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    tipContent: (@Composable () -> Unit)? = null,
    viewModel: SensorsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Either result re-checks the blocker and starts the scan when it is gone.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.onEvent(SensorsUiEvent.StartScan)
    }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onEvent(SensorsUiEvent.StartScan)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.onEvent(SensorsUiEvent.StopScan)
        viewModel.onEvent(SensorsUiEvent.CloseCheck)
        viewModel.onEvent(SensorsUiEvent.CloseCalibration)
    }
    val fallbackName = stringResource(R.string.sensors_unnamed)
    SensorsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onCheck = { viewModel.onEvent(SensorsUiEvent.Check(it, fallbackName)) },
        onFixBlocker = { blocker ->
            when (blocker) {
                ScanBlocker.NO_PERMISSION -> permissionLauncher.launch(blePermissions())
                ScanBlocker.BLUETOOTH_OFF -> enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }
        },
        onOpenWatchGuide = onOpenWatchGuide,
        modifier = modifier,
        onBack = onBack,
        tipContent = tipContent,
    )
}

/** Stateless Sensors screen (02-DESIGN §3.8, 13-UI-SCREENS #4). */
@Composable
fun SensorsScreen(
    state: SensorsUiState,
    onEvent: (SensorsUiEvent) -> Unit,
    onCheck: (DiscoveredSensor) -> Unit,
    onFixBlocker: (ScanBlocker) -> Unit,
    onOpenWatchGuide: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    tipContent: (@Composable () -> Unit)? = null,
) {
    val sharedNames = remember(state.saved, state.discovered) {
        sharedNames(state.saved.map { it.name } + state.discovered.map { it.name })
    }
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.sensors_title),
        onBack = onBack,
        backLabel = stringResource(R.string.sensors_back),
        banner = { SensorsBanner(state, onFixBlocker, onOpenWatchGuide) },
    ) {
        // On its side the phone is too low for a button that stays.
        val isLow = isLandscape()
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                bottom = RideCompDimens.spacingM,
            ),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        ) {
            tipContent?.let { tip -> item(key = TIP_KEY) { tip() } }
            if (isLow) item(key = SCAN_KEY) { ScanButton(state, onEvent, onFixBlocker) }
            // First while searching: that is what the rider is waiting for.
            discoveredSection(state, sharedNames, onCheck)
            if (state.isLoaded) {
                item(key = SAVED_KEY) {
                    SavedSensors(
                        saved = state.saved,
                        sharedNames = sharedNames,
                        onForget = { onEvent(SensorsUiEvent.AskForget(it)) },
                        onCalibrate = { sensor: SavedSensor -> onEvent(SensorsUiEvent.AskCalibration(sensor)) }
                            .takeIf { state.canCalibrate },
                    )
                }
            }
            item(key = HELP_KEY) { Help(state.isWideScan, onOpenWatchGuide) { onEvent(SensorsUiEvent.WideScan(it)) } }
            item(key = INFO_KEY) {
                Text(
                    text = stringResource(R.string.sensors_ble_info),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                )
            }
        }
        if (!isLow) {
            ScanButton(
                state,
                onEvent,
                onFixBlocker,
                Modifier.padding(
                    start = RideCompDimens.screenPaddingHorizontal,
                    top = RideCompDimens.spacingSm,
                    end = RideCompDimens.screenPaddingHorizontal,
                    bottom = RideCompDimens.screenPaddingBottom,
                ),
            )
        }
    }
    state.checking?.let { checked ->
        SensorCheckSheet(
            checked = checked,
            code = shortSensorCode(checked.sensor.address).takeIf { checked.sensor.name in sharedNames },
            formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) },
            speedUnit = stringResource(
                if (state.unitSystem == UnitSystem.METRIC) R.string.sensors_unit_kmh else R.string.sensors_unit_mph,
            ),
            onSave = { onEvent(SensorsUiEvent.SaveChecked) },
            onRetry = { onCheck(checked.sensor) },
            onClose = { onEvent(SensorsUiEvent.CloseCheck) },
        )
    }
    state.calibration?.let { CalibrationSheet(it, onEvent) }
    state.forgetCandidate?.let { sensor ->
        ConfirmDialog(
            title = stringResource(R.string.sensors_forget_title, sensor.name),
            message = stringResource(R.string.sensors_forget_message),
            confirmLabel = stringResource(R.string.sensors_forget),
            dismissLabel = stringResource(R.string.sensors_cancel),
            onConfirm = { onEvent(SensorsUiEvent.ConfirmForget) },
            onDismiss = { onEvent(SensorsUiEvent.DismissForget) },
        )
    }
}

@Composable
private fun ScanButton(
    state: SensorsUiState,
    onEvent: (SensorsUiEvent) -> Unit,
    onFixBlocker: (ScanBlocker) -> Unit,
    modifier: Modifier = Modifier,
) {
    BigButton(
        text = stringResource(if (state.isScanning) R.string.sensors_stop_scan else R.string.sensors_scan_action),
        onClick = {
            val blocker = state.blocker
            when {
                state.isScanning -> onEvent(SensorsUiEvent.StopScan)
                // Straight to the system question instead of a banner first (novice test, D-86).
                blocker != null -> onFixBlocker(blocker)
                else -> onEvent(SensorsUiEvent.StartScan)
            }
        },
        style = if (state.isScanning) BigButtonStyle.SECONDARY else BigButtonStyle.PRIMARY,
        size = BigButtonSize.SECONDARY,
        modifier = modifier,
    )
}

@Composable
private fun SensorsBanner(state: SensorsUiState, onFixBlocker: (ScanBlocker) -> Unit, onOpenWatchGuide: () -> Unit) {
    val blocker = state.blocker
    when {
        blocker != null -> AlertBanner(
            message = stringResource(blocker.messageRes()),
            severity = AlertSeverity.WARN,
            iconRes = UiR.drawable.ic_bluetooth_off,
            actions = listOf(BannerAction(stringResource(blocker.actionRes())) { onFixBlocker(blocker) }),
        )
        state.unsupportedName != null -> AlertBanner(
            message = stringResource(R.string.sensors_probe_none, state.unsupportedName),
            severity = AlertSeverity.WARN,
            iconRes = UiR.drawable.ic_info,
            actions = listOf(BannerAction(stringResource(R.string.sensors_watch_guide_action), onOpenWatchGuide)),
        )
        state.hasScanFailed -> AlertBanner(
            message = stringResource(R.string.sensors_scan_failed),
            severity = AlertSeverity.WARN,
        )
    }
}

/**
 * The saved sensors, then the kinds the rider does not have yet, so all three kinds always show. Saved
 * sensors connect when a ride starts; scans leave them out, so no live status here (D-60). Without [onCalibrate]
 * a ride holds them.
 */
@Composable
private fun SavedSensors(
    saved: ImmutableList<SavedSensor>,
    sharedNames: Set<String?>,
    onForget: (SavedSensor) -> Unit,
    onCalibrate: ((SavedSensor) -> Unit)?,
) {
    val missing = SensorKind.entries - saved.flatMap { it.kinds }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        SectionHeader(stringResource(R.string.sensors_saved), horizontalPadding = RideCompDimens.none)
        ListCard {
            saved.forEachIndexed { index, sensor ->
                // A GloryFit watch is a watch whatever its name (T12.5b).
                val isWatch = sensor.isGloryFitWatch || isLikelyWatch(sensor.name)
                val kind = sensor.kinds.firstOrNull()
                ListCardRow(
                    title = if (sensor.name in sharedNames) {
                        stringResource(R.string.sensors_subtitle, sensor.name, shortSensorCode(sensor.address))
                    } else {
                        sensor.name
                    },
                    subtitle = savedSubtitle(sensor),
                    hasDivider = missing.isNotEmpty() || index < saved.lastIndex || kind == SensorKind.POWER,
                    leading = { IconTile(if (isWatch) UiR.drawable.ic_watch else kind.iconRes(), tint = kind.tint()) },
                    trailing = {
                        IconSquareButton(
                            iconRes = UiR.drawable.ic_trash,
                            contentDescription = stringResource(R.string.sensors_forget_label, sensor.name),
                            onClick = { onForget(sensor) },
                        )
                    },
                )
                // A trainer has its own way. Whether a meter can do it shows when it is asked.
                if (SensorKind.POWER in sensor.kinds && !sensor.isTrainer) {
                    ListCardRow(
                        title = stringResource(R.string.sensors_zero),
                        subtitle = stringResource(
                            if (onCalibrate == null) R.string.sensors_zero_riding else R.string.sensors_zero_hint,
                        ),
                        onClick = onCalibrate?.let { { it(sensor) } },
                        hasDivider = missing.isNotEmpty() || index < saved.lastIndex,
                        leading = {
                            val colors = RideCompTheme.colors
                            IconTile(
                                UiR.drawable.ic_target,
                                tint = if (onCalibrate == null) colors.textSecondary else colors.warnText,
                            )
                        },
                    )
                }
            }
            missing.forEachIndexed { index, kind ->
                ListCardRow(
                    title = stringResource(kind.labelRes()),
                    subtitle = stringResource(
                        if (kind == SensorKind.POWER) R.string.sensors_no_power else R.string.sensors_no_sensor,
                    ),
                    hasDivider = index < missing.lastIndex,
                    leading = { IconTile(kind.iconRes(), tint = RideCompTheme.colors.textSecondary) },
                )
            }
        }
    }
}

private fun LazyListScope.discoveredSection(
    state: SensorsUiState,
    sharedNames: Set<String?>,
    onCheck: (DiscoveredSensor) -> Unit,
) {
    val found = state.discovered.filter { sensor -> state.saved.none { it.address == sensor.address } }
    if (found.isEmpty() && !state.isScanning && !state.hasFoundNothing) return
    item(key = FOUND_HEADER_KEY) { FoundHeader(state.isScanning, hasFound = found.isNotEmpty()) }
    if (state.hasFoundNothing && found.isEmpty()) item(key = NONE_FOUND_KEY) { NothingFoundCard() }
    items(found, key = { FOUND_KEY_PREFIX + it.address }) { sensor ->
        FoundSensorCard(
            sensor,
            code = shortSensorCode(sensor.address).takeIf { sensor.name in sharedNames },
            onCheck = onCheck,
        )
    }
}

@Composable
private fun FoundHeader(isScanning: Boolean, hasFound: Boolean) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader(
                stringResource(R.string.sensors_found),
                horizontalPadding = RideCompDimens.none,
                modifier = Modifier.weight(1f),
            )
            if (isScanning) {
                Text(
                    text = stringResource(R.string.sensors_scanning),
                    style = RideCompTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = RideCompTheme.colors.accent,
                )
            }
        }
        if (hasFound) {
            Text(
                text = stringResource(R.string.sensors_found_hint),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
    }
}

/** The scan ended without a new sensor: what to do, the likely cause first (T38.3f). */
@Composable
private fun NothingFoundCard() {
    ListCard {
        Text(
            text = stringResource(R.string.sensors_none_title),
            style = RideCompTheme.typography.title,
            color = RideCompTheme.colors.textPrimary,
            modifier = Modifier
                .padding(horizontal = RideCompDimens.cardPaddingHorizontal)
                .padding(top = RideCompDimens.cardPaddingVertical)
                .semantics { heading() },
        )
        NothingFoundStep(UiR.drawable.ic_cadence, R.string.sensors_none_wake, R.string.sensors_none_wake_hint)
        NothingFoundStep(UiR.drawable.ic_phone, R.string.sensors_none_near, R.string.sensors_none_near_hint)
        NothingFoundStep(
            UiR.drawable.ic_bluetooth_off,
            R.string.sensors_none_taken,
            R.string.sensors_none_taken_hint,
            isLast = true,
        )
    }
}

@Composable
private fun NothingFoundStep(
    @DrawableRes iconRes: Int,
    @StringRes title: Int,
    @StringRes hint: Int,
    isLast: Boolean = false,
) {
    ListCardRow(
        title = stringResource(title),
        subtitle = stringResource(hint),
        hasDivider = !isLast,
        leading = { IconTile(iconRes, tint = RideCompTheme.colors.track) },
    )
}

/** At or above this the sensor is near the phone ("sinyal kuat"). */
private const val STRONG_SIGNAL_DBM = -70

/** Card of a found device: type icon, name, details, trailing status/actions (13-UI-SCREENS #4). */
@Composable
private fun SensorCard(
    iconKind: SensorKind?,
    isWatch: Boolean,
    title: String,
    code: String?,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.bg)
            .border(RideCompDimens.borderThin, colors.divider, shape)
            .padding(horizontal = RideCompDimens.cardPaddingHorizontal, vertical = RideCompDimens.cardPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Icon(
            // A watch keeps the colour of what it measures, with a watch shape (T12.3).
            painterResource(if (isWatch) UiR.drawable.ic_watch else iconKind.iconRes()),
            contentDescription = null,
            tint = iconKind.tint(),
            modifier = Modifier.size(RideCompDimens.iconSize),
        )
        Column(modifier = Modifier.weight(1f)) {
            NameWithCode(title, code, RideCompTheme.typography.cardTitle)
            Text(text = subtitle, style = RideCompTheme.typography.caption, color = colors.textSecondary)
        }
        trailing()
    }
}

internal fun SensorKind?.iconRes(): Int = when (this) {
    SensorKind.HEART_RATE -> UiR.drawable.ic_heart
    SensorKind.SPEED_CADENCE -> UiR.drawable.ic_cadence
    SensorKind.POWER -> UiR.drawable.ic_power
    null -> UiR.drawable.ic_nav_sensors
}

@Composable
internal fun SensorKind?.tint(): Color = when (this) {
    SensorKind.HEART_RATE -> RideCompTheme.colors.danger
    SensorKind.SPEED_CADENCE -> RideCompTheme.colors.track
    SensorKind.POWER -> RideCompTheme.colors.warnText
    null -> RideCompTheme.colors.textSecondary
}

@Composable
private fun savedSubtitle(sensor: SavedSensor): String {
    val kinds = watchLabel(isLikelyWatch(sensor.name), kindsLabel(sensor.kinds, sensor.isTrainer))
    val battery = sensor.lastBatteryPercent
    return when {
        // The watch is held by its own app unless that app is closed (one connection only, T12.5b).
        sensor.isGloryFitWatch -> stringResource(R.string.sensors_kind_gloryfit_watch)
        battery == null -> kinds
        else -> {
            val batteryRes = if (sensor.isBatteryLow) R.string.sensors_battery_low else R.string.sensors_battery
            stringResource(R.string.sensors_subtitle, kinds, stringResource(batteryRes, battery))
        }
    }
}

/** "Power · Speed & cadence", or "Smart trainer (ERG)" for an FTMS trainer (T9.1). */
@Composable
private fun kindsLabel(kinds: Set<SensorKind>, isTrainer: Boolean = false): String {
    if (isTrainer) return stringResource(R.string.sensors_kind_trainer)
    return SensorKind.entries.filter { it in kinds }.map { stringResource(it.labelRes()) }
        .ifEmpty { listOf(stringResource(R.string.sensors_kind_unknown)) }
        .joinToString(separator = stringResource(R.string.sensors_kind_separator))
}

/** "Watch · Heart rate" for a watch or band (T12.3), otherwise [kinds] unchanged. */
@Composable
private fun watchLabel(isWatch: Boolean, kinds: String): String = if (isWatch) {
    val separator = stringResource(R.string.sensors_kind_separator)
    stringResource(R.string.sensors_kind_watch) + separator + kinds
} else {
    kinds
}

/**
 * A found device: its live value is looked at before it is saved (T38.3f). No button stands out for a strong signal:
 * in a crowd that is often the sensor of the rider next to you.
 */
@Composable
private fun FoundSensorCard(sensor: DiscoveredSensor, code: String?, onCheck: (DiscoveredSensor) -> Unit) {
    val isStrong = sensor.rssiDbm >= STRONG_SIGNAL_DBM
    // A device from the wide scan does not say what it is (T12.2).
    val isUnknown = sensor.kinds.isEmpty()
    val isWatch = isLikelyWatch(sensor.name)
    val detected = if (isUnknown) {
        stringResource(R.string.sensors_kind_unchecked)
    } else {
        kindsLabel(sensor.kinds, sensor.isTrainer)
    }
    val kinds = watchLabel(isWatch, detected)
    SensorCard(
        iconKind = sensor.kinds.firstOrNull(),
        isWatch = isWatch,
        title = sensor.name ?: stringResource(
            if (isUnknown) R.string.sensors_unnamed_device else R.string.sensors_unnamed,
        ),
        code = code,
        subtitle = stringResource(
            R.string.sensors_subtitle,
            kinds,
            stringResource(if (isStrong) R.string.sensors_signal_strong else R.string.sensors_signal_weak),
        ),
    ) {
        BigButton(
            text = stringResource(R.string.sensors_check),
            onClick = { onCheck(sensor) },
            style = BigButtonStyle.OUTLINE,
            size = BigButtonSize.TERTIARY,
            // As wide as its label (which must not break mid-word), never tiny. BigButton fills
            // the width it gets, so the width is fixed to the label's here (device test of TS.1).
            modifier = Modifier
                .widthIn(min = RideCompDimens.actionButtonMinWidth)
                .width(IntrinsicSize.Max),
        )
    }
}

/** Always here, at every rider level: which heart rate source works and how (T12.3), and the wide scan (T12.2). */
@Composable
private fun Help(isWideScan: Boolean, onOpenWatchGuide: () -> Unit, onWideScan: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        SectionHeader(stringResource(R.string.sensors_help), horizontalPadding = RideCompDimens.none)
        ListCard {
            ListCardRow(
                title = stringResource(R.string.sensors_hr_guide),
                subtitle = stringResource(R.string.sensors_hr_guide_hint),
                onClick = onOpenWatchGuide,
                leading = { IconTile(UiR.drawable.ic_help, tint = RideCompTheme.colors.textSecondary) },
            )
            SwitchRow(
                label = stringResource(R.string.sensors_wide_scan),
                description = stringResource(R.string.sensors_wide_scan_hint),
                isChecked = isWideScan,
                onCheckedChange = onWideScan,
                leading = { IconTile(UiR.drawable.ic_bluetooth, tint = RideCompTheme.colors.textSecondary) },
            )
        }
    }
}

@StringRes
private fun SensorKind.labelRes(): Int = when (this) {
    SensorKind.HEART_RATE -> R.string.sensors_kind_hr
    SensorKind.SPEED_CADENCE -> R.string.sensors_kind_csc
    SensorKind.POWER -> R.string.sensors_kind_power
}

@StringRes
private fun ScanBlocker.messageRes(): Int = when (this) {
    ScanBlocker.NO_PERMISSION -> R.string.sensors_blocker_permission
    ScanBlocker.BLUETOOTH_OFF -> R.string.sensors_blocker_bluetooth
}

@StringRes
private fun ScanBlocker.actionRes(): Int = when (this) {
    ScanBlocker.NO_PERMISSION -> R.string.sensors_blocker_permission_action
    ScanBlocker.BLUETOOTH_OFF -> R.string.sensors_blocker_bluetooth_action
}

private const val SAVED_KEY = "saved"
private const val SCAN_KEY = "scan"
private const val TIP_KEY = "tip"
private const val INFO_KEY = "info"
private const val HELP_KEY = "help"
private const val FOUND_HEADER_KEY = "found_header"
private const val NONE_FOUND_KEY = "none_found"
private const val FOUND_KEY_PREFIX = "found_"

private val previewSaved = SavedSensor("AA:BB", "HRM-Dual", setOf(SensorKind.HEART_RATE), lastBatteryPercent = 12)
private val previewPower = SavedSensor("EE:FF", "Power Meter", setOf(SensorKind.POWER), lastBatteryPercent = 82)
private val previewFound = DiscoveredSensor("CC:DD", "KICKR", setOf(SensorKind.POWER, SensorKind.SPEED_CADENCE), -60)

@ThemePreviews
@Composable
private fun SensorsScreenPreview() {
    RideCompPreview {
        SensorsScreen(
            state = SensorsUiState(
                saved = persistentListOf(previewPower, previewSaved),
                discovered = persistentListOf(previewFound),
                isScanning = true,
                isLoaded = true,
            ),
            onEvent = {},
            onCheck = {},
            onFixBlocker = {},
            onOpenWatchGuide = {},
        )
    }
}

@ThemePreviews
@Composable
private fun SensorsBlockedPreview() {
    RideCompPreview {
        SensorsScreen(
            state = SensorsUiState(blocker = ScanBlocker.BLUETOOTH_OFF, isLoaded = true),
            onEvent = {},
            onCheck = {},
            onFixBlocker = {},
            onOpenWatchGuide = {},
        )
    }
}

@ThemePreviews
@Composable
private fun SensorsCrowdPreview() {
    RideCompPreview {
        SensorsScreen(
            state = SensorsUiState(
                discovered = persistentListOf(
                    previewFound,
                    DiscoveredSensor("C0:4F:2A", "HRM-Dual", setOf(SensorKind.HEART_RATE), -60),
                    DiscoveredSensor("C0:B9:03", "HRM-Dual", setOf(SensorKind.HEART_RATE), -80),
                ),
                isScanning = true,
                isLoaded = true,
            ),
            onEvent = {},
            onCheck = {},
            onFixBlocker = {},
            onOpenWatchGuide = {},
        )
    }
}

@ThemePreviews
@Composable
private fun SensorsNothingFoundPreview() {
    RideCompPreview {
        SensorsScreen(
            state = SensorsUiState(hasFoundNothing = true, isLoaded = true),
            onEvent = {},
            onCheck = {},
            onFixBlocker = {},
            onOpenWatchGuide = {},
        )
    }
}
