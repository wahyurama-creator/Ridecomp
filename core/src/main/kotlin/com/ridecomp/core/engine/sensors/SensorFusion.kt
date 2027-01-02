package com.ridecomp.core.engine.sensors

import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.config.Units

/** The three BLE sensor profiles (04-INTEGRATIONS §A). */
public enum class SensorKind { HEART_RATE, SPEED_CADENCE, POWER }

/** Which sensor provides cadence when both do (03-ARCHITECTURE §4.3; default power meter). */
public enum class CadencePriority { POWER_METER, SPEED_CADENCE }

/** Data from the BLE layer, already parsed. [receivedAtMs] uses the same clock as the ride ticks. */
public sealed interface SensorReading {
    public val receivedAtMs: Long

    /** BLE address of the device that sent it: values of two devices must not mix (T38.3). */
    public val address: String?

    public data class HeartRate(
        val measurement: HeartRateMeasurement,
        override val receivedAtMs: Long,
        override val address: String? = null,
    ) : SensorReading

    public data class SpeedCadence(
        val measurement: CscMeasurement,
        override val receivedAtMs: Long,
        override val address: String? = null,
    ) : SensorReading

    public data class Power(
        val measurement: PowerMeasurement,
        override val receivedAtMs: Long,
        override val address: String? = null,
    ) : SensorReading

    /** A smart trainer (FTMS, T9.1): power, cadence and speed directly. */
    public data class Trainer(
        val data: IndoorBikeData,
        override val receivedAtMs: Long,
        override val address: String? = null,
    ) : SensorReading

    public data class Battery(
        val kind: SensorKind,
        val percent: Int,
        override val receivedAtMs: Long,
        override val address: String? = null,
    ) : SensorReading

    public data class Connection(
        val kind: SensorKind,
        val isConnected: Boolean,
        override val receivedAtMs: Long,
        override val address: String? = null,
    ) : SensorReading
}

/** Status of the sensors of one kind for the status bar and alerts (T2.9). */
public data class SensorState(
    /** At least one is connected, so the kind can have values. */
    val isConnected: Boolean,
    /** The lowest one. */
    val batteryPercent: Int?,
    /** At least one was connected and dropped, even when another one still works. */
    val isAnyLost: Boolean = !isConnected,
)

/** Sensor values usable for this second (null = missing or older than 3 s). */
public data class SensorSnapshot(
    val heartRateBpm: Int? = null,
    val cadenceRpm: Int? = null,
    val powerW: Int? = null,
    val wheelSpeedMps: Double? = null,
    /** Of the sensor [wheelSpeedMps] comes from; null for a trainer, which only tells its speed. */
    val wheelCount: WheelCount? = null,
    val hasCadenceSensor: Boolean = false,
    val hasPowerMeter: Boolean = false,
    val states: Map<SensorKind, SensorState> = emptyMap(),
)

/**
 * Merges sensor notifications into one value per second (03-ARCHITECTURE §4.3): a value is used only when
 * it is at most 3 s old; speed = wheel sensor > GPS; cadence = power meter > CSC (configurable); power from
 * the power meter only. Of two sensors that give the same value the one seen first is used, the other steps in
 * while the first is silent (T38.3). Confine to one coroutine (CONC-01).
 */
public class SensorFusion(
    private val wheelCircumferenceM: Double,
    private val cadencePriority: CadencePriority = CadencePriority.POWER_METER,
) {
    /** By address, in the order they were first heard; bounded by the paired sensors. */
    private val devices = linkedMapOf<String?, SensorDevice>()

    public fun onReading(reading: SensorReading) {
        devices.getOrPut(reading.address) { SensorDevice(wheelCircumferenceM) }.onReading(reading)
    }

    public fun snapshot(nowMs: Long): SensorSnapshot {
        val csc = first { it.cscCadenceRpm(nowMs) }
        val pm = first { it.powerCadenceRpm(nowMs) }
        val cadence = when (cadencePriority) {
            CadencePriority.POWER_METER -> pm ?: csc
            CadencePriority.SPEED_CADENCE -> csc ?: pm
        } ?: first { it.trainerCadenceRpm.fresh(nowMs) }
        val wheel = devices.values.firstOrNull { it.wheelSpeedMps(nowMs) != null }
        return SensorSnapshot(
            heartRateBpm = first { it.heartRateBpm.fresh(nowMs) } ?: first { it.trainerHeartRateBpm.fresh(nowMs) },
            cadenceRpm = cadence?.toInt(),
            // A power meter on the bike wins over the trainer's own estimate.
            powerW = first { it.powerW.fresh(nowMs) }
                ?: first { it.trainerPowerW.fresh(nowMs) }
                ?: first { device -> 0.takeIf { device.isResting } },
            wheelSpeedMps = wheel?.wheelSpeedMps(nowMs) ?: first { it.trainerSpeedMps.fresh(nowMs) },
            wheelCount = wheel?.wheelCount,
            hasCadenceSensor = devices.values.any { it.hasCadence },
            hasPowerMeter = devices.values.any { it.hasPower },
            states = SensorKind.entries.mapNotNull { kind -> state(kind)?.let { kind to it } }.toMap(),
        )
    }

    private fun <T : Any> first(value: (SensorDevice) -> T?): T? = devices.values.firstNotNullOfOrNull(value)

    private fun state(kind: SensorKind): SensorState? {
        val links = devices.values.mapNotNull { it.links[kind] }
        val battery = devices.values.mapNotNull { it.batteries[kind] }.minOrNull()
        if (links.isEmpty() && battery == null) return null
        return SensorState(
            isConnected = true in links,
            batteryPercent = battery,
            isAnyLost = links.isEmpty() || false in links,
        )
    }
}

/** What one device sent. Revolution counters of two devices have nothing to do with each other. */
private class SensorDevice(wheelCircumferenceM: Double) {
    private val wheelSpeed = WheelSpeedCalculator(wheelCircumferenceM)
    private val wheelCounter = WheelCounter(wheelCircumferenceM)
    private val cscCadence = CadenceCalculator()
    private val powerCadence = CadenceCalculator()
    private var lastWheelAtMs: Long? = null
    private var lastCscCrankAtMs: Long? = null
    private var lastPowerCrankAtMs: Long? = null
    private var hasTouchedSkin = false

    /**
     * The connected power meter last sent 0 W: some stop sending while the legs rest, so its silence is 0 W too.
     * Silence after any other value is a lost signal and has no value (D-360).
     */
    var isResting = false
        private set
    val links = mutableMapOf<SensorKind, Boolean>()
    val batteries = mutableMapOf<SensorKind, Int>()
    var heartRateBpm: Pair<Int, Long>? = null
        private set
    var powerW: Pair<Int, Long>? = null
        private set
    var trainerPowerW: Pair<Int, Long>? = null
        private set
    var trainerCadenceRpm: Pair<Double, Long>? = null
        private set
    var trainerSpeedMps: Pair<Double, Long>? = null
        private set
    var trainerHeartRateBpm: Pair<Int, Long>? = null
        private set

    val wheelCount: WheelCount? get() = wheelCounter.count
    val hasPower: Boolean get() = powerW != null || trainerPowerW != null
    val hasCadence: Boolean
        get() = lastCscCrankAtMs != null || lastPowerCrankAtMs != null || trainerCadenceRpm != null

    fun wheelSpeedMps(nowMs: Long): Double? = wheelSpeed.current(nowMs)?.takeIf { lastWheelAtMs.isFresh(nowMs) }

    fun cscCadenceRpm(nowMs: Long): Double? = cscCadence.current(nowMs)?.takeIf { lastCscCrankAtMs.isFresh(nowMs) }

    fun powerCadenceRpm(nowMs: Long): Double? =
        powerCadence.current(nowMs)?.takeIf { lastPowerCrankAtMs.isFresh(nowMs) }

    fun onReading(reading: SensorReading) {
        val at = reading.receivedAtMs
        when (reading) {
            is SensorReading.HeartRate -> onHeartRate(reading.measurement, at)
            is SensorReading.SpeedCadence -> {
                reading.measurement.wheel?.let {
                    wheelSpeed.add(it, at)
                    wheelCounter.add(reading.address, it, at)
                    lastWheelAtMs = at
                }
                reading.measurement.crank?.let { cscCadence.add(it, at).also { lastCscCrankAtMs = at } }
            }
            is SensorReading.Power -> {
                powerW = reading.measurement.powerW to at
                isResting = reading.measurement.powerW == 0
                reading.measurement.crank?.let { powerCadence.add(it, at).also { lastPowerCrankAtMs = at } }
            }
            is SensorReading.Trainer -> onTrainer(reading.data, at)
            is SensorReading.Battery -> batteries[reading.kind] = reading.percent
            is SensorReading.Connection -> onConnection(reading)
        }
    }

    /** "Not on the skin" counts once the sensor has reported contact: cheap ones never set it right (T38.3). */
    private fun onHeartRate(measurement: HeartRateMeasurement, at: Long) {
        if (measurement.hasSkinContact == true) hasTouchedSkin = true
        heartRateBpm = (measurement.bpm to at).takeUnless { hasTouchedSkin && measurement.hasSkinContact == false }
    }

    private fun onConnection(reading: SensorReading.Connection) {
        links[reading.kind] = reading.isConnected
        // Counters may restart after a reconnect: never compute a rate across the gap.
        if (!reading.isConnected) {
            when (reading.kind) {
                SensorKind.HEART_RATE -> Unit
                SensorKind.SPEED_CADENCE -> {
                    wheelSpeed.reset()
                    wheelCounter.reset()
                    cscCadence.reset()
                }
                SensorKind.POWER -> {
                    powerCadence.reset()
                    isResting = false
                }
            }
        }
    }

    private fun onTrainer(data: IndoorBikeData, at: Long) {
        data.powerW?.let {
            trainerPowerW = it to at
            isResting = it == 0
        }
        data.cadenceRpm?.let { trainerCadenceRpm = it to at }
        data.speedKmh?.let { trainerSpeedMps = Units.kmhToMps(it) to at }
        data.heartRateBpm?.let { trainerHeartRateBpm = it to at }
    }
}

private fun <T> Pair<T, Long>?.fresh(nowMs: Long): T? = this?.takeIf { it.second.isFresh(nowMs) }?.first

private fun Long?.isFresh(nowMs: Long): Boolean = this != null && nowMs - this <= RecordingConfig.SAMPLE_MAX_AGE_MS

/** Sensor problems shown as ride banners (T2.9, F-14). */
public enum class SensorAlertType { LOST, LOW_BATTERY }

public data class SensorAlert(val kind: SensorKind, val type: SensorAlertType, val batteryPercent: Int? = null)

/**
 * Current sensor alerts, one per sensor at most: a sensor that was connected and dropped is LOST (it is
 * reconnecting); a connected sensor below [SensorLimits.LOW_BATTERY_PERCENT] has LOW_BATTERY. A sensor
 * that never connected during this ride is not reported.
 */
public fun SensorSnapshot.alerts(): List<SensorAlert> = SensorKind.entries.mapNotNull { kind ->
    val state = states[kind]
    val battery = state?.batteryPercent
    when {
        state == null -> null
        state.isAnyLost -> SensorAlert(kind, SensorAlertType.LOST)
        battery != null && battery < SensorLimits.LOW_BATTERY_PERCENT ->
            SensorAlert(kind, SensorAlertType.LOW_BATTERY, battery)
        else -> null
    }
}
