package com.ridecomp.core.usecase

import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.sensors.BleConfig
import com.ridecomp.core.engine.sensors.BleScanner
import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.PowerMeterCalibrator
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorCheck
import com.ridecomp.core.engine.sensors.SensorConnector
import com.ridecomp.core.engine.sensors.SensorFusion
import com.ridecomp.core.engine.sensors.SensorProbe
import com.ridecomp.core.engine.sensors.SensorProbeResult
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.engine.sensors.SensorRepository
import com.ridecomp.core.engine.sensors.TrainerControl
import com.ridecomp.core.engine.sensors.TrainerState
import com.ridecomp.core.engine.sensors.ZeroOffsetResult
import com.ridecomp.core.engine.sensors.sensorCheck
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.RideController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformWhile

/** Paired sensors for the Sensors screen. */
public class ObserveSavedSensorsUseCase(private val repository: SensorRepository) {
    public operator fun invoke(): Flow<List<SavedSensor>> = repository.observeAll()
}

/** Scan state for the UI (02-DESIGN §3.8). */
public enum class ScanBlocker { NO_PERMISSION, BLUETOOTH_OFF }

/** Scans for nearby sensors, bounded by the scan timeout. */
public class ScanSensorsUseCase(private val scanner: BleScanner) {
    /** Why a scan cannot start, or null when it can. */
    public fun blocker(): ScanBlocker? = when {
        !scanner.hasPermission() -> ScanBlocker.NO_PERMISSION
        !scanner.isBluetoothEnabled() -> ScanBlocker.BLUETOOTH_OFF
        else -> null
    }

    /**
     * Raw results (the same device repeats with new RSSI); the caller keeps one entry per address. [isWide]
     * lists every named device in reach (T12.2).
     */
    public operator fun invoke(isWide: Boolean = false): Flow<DiscoveredSensor> = scanner.scan(isWide = isWide)
}

/**
 * Looks at a sensor's live value before it is saved, so the rider sees whether it is theirs (T38.3f). Connects while
 * collected, for at most [BleConfig.LIVE_CHECK_TIMEOUT_MS], and never controls a trainer. A device that did not say
 * what it is (wide scan, T12.2) is asked first. At most one value a second.
 */
public class CheckSensorUseCase(
    private val probe: SensorProbe,
    private val connector: SensorConnector,
    private val clock: Clock,
) {
    public operator fun invoke(sensor: DiscoveredSensor): Flow<SensorCheck> = flow {
        val releaseAtMs = clock.monotonicMs() + BleConfig.LIVE_CHECK_TIMEOUT_MS
        emit(SensorCheck.Connecting)
        val offer = if (sensor.kinds.isEmpty()) {
            probe.probe(sensor.address)
        } else {
            SensorProbeResult.Supported(sensor.kinds, sensor.isTrainer, sensor.isGloryFitWatch)
        }
        when (offer) {
            SensorProbeResult.NoSupportedService -> emit(SensorCheck.NoSupportedService)
            SensorProbeResult.Unreachable -> emit(SensorCheck.Unreachable)
            is SensorProbeResult.Supported -> emitAll(
                live(
                    sensor.copy(
                        kinds = offer.kinds,
                        isTrainer = offer.isTrainer,
                        isGloryFitWatch = offer.isGloryFitWatch,
                    ),
                    releaseAtMs,
                ),
            )
        }
    }

    private fun live(sensor: DiscoveredSensor, releaseAtMs: Long): Flow<SensorCheck> = flow {
        // Only has to follow the wheel: the size of the rider's own wheel does not matter here.
        val fusion = SensorFusion(ProfileDefaults.WHEEL_CIRCUMFERENCE_MM / Units.MM_PER_METER)
        var last: SensorCheck.Live? = null
        val giveUpAtMs = minOf(clock.monotonicMs() + BleConfig.CONNECT_TIMEOUT_MS, releaseAtMs)
        val everySecond = flow<SensorReading?> {
            while (true) {
                delay(Units.MS_PER_SECOND)
                emit(null)
            }
        }
        val readings = connector.readings(listOf(sensor.toSaved(fallbackName = "", nowMs = 0)), canControl = false)
        emitAll(
            merge(readings, everySecond).transformWhile { reading ->
                if (reading != null) {
                    fusion.onReading(reading)
                    return@transformWhile true
                }
                // By the clock: on a busy phone a turn takes longer than its second.
                val nowMs = clock.monotonicMs()
                last = sensorCheck(sensor, fusion.snapshot(clock.nowMs()), last)
                val isTooLong = nowMs >= releaseAtMs
                val live = last
                when {
                    live != null -> emit(if (isTooLong) live.copy(value = null, isConnected = false) else live)
                    nowMs >= giveUpAtMs -> emit(SensorCheck.Unreachable)
                }
                !isTooLong && (live != null || nowMs < giveUpAtMs)
            },
        )
    }
}

/** Pairs = saves a discovered sensor with auto-connect on (§A.5). */
public class PairSensorUseCase(private val repository: SensorRepository, private val clock: Clock) {
    public suspend operator fun invoke(sensor: DiscoveredSensor, fallbackName: String) {
        repository.save(sensor.toSaved(fallbackName, clock.nowMs()))
    }
}

private fun DiscoveredSensor.toSaved(fallbackName: String, nowMs: Long) = SavedSensor(
    address = address,
    name = name?.takeIf { it.isNotBlank() } ?: fallbackName,
    kinds = kinds,
    createdAtMs = nowMs,
    isTrainer = isTrainer,
    isGloryFitWatch = isGloryFitWatch,
)

public class ForgetSensorUseCase(private val repository: SensorRepository) {
    public suspend operator fun invoke(address: String) {
        repository.forget(address)
    }
}

/** Lets a saved power meter set its zero (T38.6), not while a ride holds it. */
public class CalibratePowerMeterUseCase(
    private val calibrator: PowerMeterCalibrator,
    private val controller: RideController,
) {
    public fun isAvailable(): Flow<Boolean> = controller.liveRide.map { !it.isRideInProgress() }.distinctUntilChanged()

    public suspend operator fun invoke(sensor: SavedSensor): ZeroOffsetResult = calibrator.setZero(sensor.address)
}

/** The smart trainer's link and ERG target (T9.1). */
public class ObserveTrainerUseCase(private val control: TrainerControl) {
    public operator fun invoke(): StateFlow<TrainerState> = control.state
}

/** ERG − / + on the ride screen, or a zone button (watts). */
public class SetTrainerTargetUseCase(private val control: TrainerControl) {
    public fun adjust(deltaW: Int) {
        control.adjust(deltaW)
    }

    public fun set(watts: Int) {
        control.setTarget(watts)
    }
}
