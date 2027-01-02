package com.ridecomp.feature.sensors.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorCheck
import com.ridecomp.core.engine.sensors.ZeroOffsetResult
import com.ridecomp.core.engine.sensors.withScanResult
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.CalibratePowerMeterUseCase
import com.ridecomp.core.usecase.CheckSensorUseCase
import com.ridecomp.core.usecase.ForgetSensorUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.PairSensorUseCase
import com.ridecomp.core.usecase.ScanBlocker
import com.ridecomp.core.usecase.ScanSensorsUseCase
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch

@Immutable
data class SensorsUiState(
    val saved: ImmutableList<SavedSensor> = persistentListOf(),
    val discovered: ImmutableList<DiscoveredSensor> = persistentListOf(),
    val isScanning: Boolean = false,
    /** Why scanning is impossible right now (permission, Bluetooth off). */
    val blocker: ScanBlocker? = null,
    val hasScanFailed: Boolean = false,
    /** The last scan ran to its end and found nothing new (release test: the list just went quiet). */
    val hasFoundNothing: Boolean = false,
    /** Sensor awaiting "forget" confirmation. */
    val forgetCandidate: SavedSensor? = null,
    val isLoaded: Boolean = false,
    /** "Show all Bluetooth devices" (T12.2): unfiltered scan, devices are checked before pairing. */
    val isWideScan: Boolean = false,
    /** The sensor whose live value is shown before it is saved (T38.3f). */
    val checking: CheckedSensor? = null,
    /** The device checked last has nothing RideComp can read (T12.2). */
    val unsupportedName: String? = null,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** The power meter whose zero is being set (T38.6). */
    val calibration: Calibration? = null,
    /** False while a ride holds the sensors. */
    val canCalibrate: Boolean = true,
)

/** Setting the zero of [sensor]: first the steps, then waiting ([isRunning]), then the [result] (T38.6). */
@Immutable
data class Calibration(val sensor: SavedSensor, val isRunning: Boolean = false, val result: ZeroOffsetResult? = null)

/** [sensor] with [name] is being looked at; it is saved only when the rider says it is theirs (T38.3f). */
@Immutable
data class CheckedSensor(
    val sensor: DiscoveredSensor,
    val name: String,
    val check: SensorCheck = SensorCheck.Connecting,
) {
    /** False until a device from the wide scan has said what it measures: nothing to save before that. */
    val isKnown: Boolean get() = sensor.kinds.isNotEmpty()
}

sealed interface SensorsUiEvent {
    data object StartScan : SensorsUiEvent

    data object StopScan : SensorsUiEvent

    /** Connects to see the live value, also again after a failure; [fallbackName] is for a device without a name. */
    data class Check(val sensor: DiscoveredSensor, val fallbackName: String) : SensorsUiEvent

    data object CloseCheck : SensorsUiEvent

    data object SaveChecked : SensorsUiEvent

    /** Shows how to hold the bike before the zero of this power meter is set (T38.6). */
    data class AskCalibration(val sensor: SavedSensor) : SensorsUiEvent

    /** Sets the zero, also again after it did not work. */
    data object StartCalibration : SensorsUiEvent

    data object CloseCalibration : SensorsUiEvent

    data class AskForget(val sensor: SavedSensor) : SensorsUiEvent

    data object ConfirmForget : SensorsUiEvent

    data object DismissForget : SensorsUiEvent

    /** Turns "Show all Bluetooth devices" on or off; a running scan restarts with the new mode (T12.2). */
    data class WideScan(val isOn: Boolean) : SensorsUiEvent
}

/** What can be done with a saved sensor, grouped to keep the constructor short (KT-05). */
data class SavedSensorUseCases(
    val observe: ObserveSavedSensorsUseCase,
    val forget: ForgetSensorUseCase,
    val setZero: CalibratePowerMeterUseCase,
)

/**
 * Sensors screen (T2.1, 02-DESIGN §3.8): paired sensors with battery, a bounded scan (stops by itself after
 * the scan timeout and when the screen leaves — `viewModelScope`), a look at a sensor's live value before it is
 * saved (T38.3f), the zero of a power meter (T38.6), and forgetting.
 */
class SensorsViewModel(
    private val savedSensors: SavedSensorUseCases,
    private val scanSensors: ScanSensorsUseCase,
    private val pairSensor: PairSensorUseCase,
    private val checkSensor: CheckSensorUseCase,
    observeSettings: ObserveRideSettingsUseCase,
) : UdfViewModel<SensorsUiState, SensorsUiEvent, NoEffect>(SensorsUiState()) {
    private var scanJob: Job? = null
    private var checkJob: Job? = null
    private var calibrationJob: Job? = null

    init {
        viewModelScope.launch { observeSettings().collect { updateState { copy(unitSystem = it.unitSystem) } } }
        viewModelScope.launch {
            savedSensors.setZero.isAvailable().collect { updateState { copy(canCalibrate = it) } }
        }
        viewModelScope.launch {
            savedSensors.observe().collect { saved ->
                val pairedAddresses = saved.map { it.address }.toSet()
                updateState {
                    copy(
                        saved = saved.toImmutableList(),
                        discovered = discovered.filterNot { it.address in pairedAddresses }.toImmutableList(),
                        isLoaded = true,
                    )
                }
            }
        }
    }

    override fun onEvent(event: SensorsUiEvent) {
        when (event) {
            SensorsUiEvent.StartScan -> startScan()
            SensorsUiEvent.StopScan -> stopScan()
            is SensorsUiEvent.Check -> check(event.sensor, event.fallbackName)
            SensorsUiEvent.CloseCheck -> closeCheck()
            SensorsUiEvent.SaveChecked -> saveChecked()
            is SensorsUiEvent.AskCalibration -> askCalibration(event.sensor)
            SensorsUiEvent.StartCalibration -> startCalibration()
            SensorsUiEvent.CloseCalibration -> closeCalibration()
            is SensorsUiEvent.AskForget -> updateState { copy(forgetCandidate = event.sensor) }
            SensorsUiEvent.DismissForget -> updateState { copy(forgetCandidate = null) }
            SensorsUiEvent.ConfirmForget -> confirmForget()
            is SensorsUiEvent.WideScan -> setWideScan(event.isOn)
        }
    }

    private fun check(sensor: DiscoveredSensor, fallbackName: String) {
        // The scan would compete with the connection for the radio.
        stopScan()
        checkJob?.cancel()
        val name = sensor.name?.takeIf { it.isNotBlank() } ?: fallbackName
        updateState { copy(checking = CheckedSensor(sensor, name), unsupportedName = null) }
        checkJob = viewModelScope.launch {
            checkSensor(sensor)
                // E.g. the Bluetooth permission was taken away meanwhile.
                .catch { emit(SensorCheck.Unreachable) }
                .collect { check ->
                    updateState {
                        when (check) {
                            SensorCheck.NoSupportedService -> copy(checking = null, unsupportedName = name)
                            is SensorCheck.Live -> copy(checking = CheckedSensor(check.sensor, name, check))
                            SensorCheck.Connecting, SensorCheck.Unreachable ->
                                copy(checking = CheckedSensor(sensor, name, check))
                        }
                    }
                }
        }
    }

    /** Lets the sensor go: whoever it belongs to can connect again. */
    private fun closeCheck() {
        checkJob?.cancel()
        checkJob = null
        updateState { copy(checking = null) }
    }

    private fun saveChecked() {
        val checked = currentState.checking?.takeIf { it.isKnown } ?: return
        closeCheck()
        viewModelScope.launch { pairSensor(checked.sensor, checked.name) }
    }

    private fun askCalibration(sensor: SavedSensor) {
        if (!currentState.canCalibrate) return
        stopScan()
        val blocker = scanSensors.blocker()
        updateState { copy(blocker = blocker, calibration = Calibration(sensor).takeIf { blocker == null }) }
    }

    private fun startCalibration() {
        val sensor = currentState.calibration?.takeIf { !it.isRunning }?.sensor ?: return
        updateState { copy(calibration = Calibration(sensor, isRunning = true)) }
        calibrationJob = viewModelScope.launch {
            val result = savedSensors.setZero(sensor)
            updateState { copy(calibration = Calibration(sensor, result = result)) }
        }
    }

    private fun closeCalibration() {
        calibrationJob?.cancel()
        calibrationJob = null
        updateState { copy(calibration = null) }
    }

    private fun setWideScan(isOn: Boolean) {
        if (isOn == currentState.isWideScan) return
        val wasScanning = scanJob?.isActive == true
        stopScan()
        updateState { copy(isWideScan = isOn, discovered = persistentListOf(), unsupportedName = null) }
        if (wasScanning) startScan()
    }

    private fun startScan() {
        val blocker = scanSensors.blocker()
        updateState { copy(blocker = blocker, hasScanFailed = false, hasFoundNothing = false, unsupportedName = null) }
        if (blocker != null || scanJob?.isActive == true) return
        updateState { copy(isScanning = true, discovered = persistentListOf()) }
        scanJob = viewModelScope.launch {
            scanSensors(isWide = currentState.isWideScan)
                .catch { updateState { copy(hasScanFailed = true) } }
                .onCompletion { cause ->
                    // Cancelled scans are settled by stopScan: a late completion must not end a newer scan.
                    if (cause is CancellationException) return@onCompletion
                    // Failed: no "nothing found" note.
                    updateState { copy(isScanning = false, hasFoundNothing = cause == null && discovered.isEmpty()) }
                }
                .collect { result ->
                    updateState {
                        val paired = saved.map { it.address }.toSet()
                        copy(discovered = discovered.withScanResult(result, paired).toImmutableList())
                    }
                }
        }
    }

    private fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        updateState { copy(isScanning = false) }
    }

    private fun confirmForget() {
        val sensor = currentState.forgetCandidate ?: return
        updateState { copy(forgetCandidate = null) }
        viewModelScope.launch { savedSensors.forget(sensor.address) }
    }
}
