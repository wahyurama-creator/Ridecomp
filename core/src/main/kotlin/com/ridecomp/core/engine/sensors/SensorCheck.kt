package com.ridecomp.core.engine.sensors

/** The value a sensor is recognised by: it moves when the rider does. */
public enum class SensorCheckMetric { HEART_RATE, CADENCE, SPEED, POWER }

/** A sensor being looked at before it is saved: is this one mine? (T38.3f) */
public sealed interface SensorCheck {
    public data object Connecting : SensorCheck

    /**
     * [sensor] with the kinds it really offers. [value] in bpm, rpm, m/s or watts, null while there is none;
     * [metric] is null until a speed/cadence sensor shows which of the two it measures. Not [isConnected] =
     * dropped out, or let go after [BleConfig.LIVE_CHECK_TIMEOUT_MS].
     */
    public data class Live(
        val sensor: DiscoveredSensor,
        val metric: SensorCheckMetric?,
        val value: Double?,
        val isConnected: Boolean,
    ) : SensorCheck

    /** No connection: out of reach, or held by another phone or cycling computer. */
    public data object Unreachable : SensorCheck

    /** Connected, but nothing RideComp can read (T12.2). */
    public data object NoSupportedService : SensorCheck
}

/** What [sensor] shows now, or null while it has not connected yet; [last] is what it showed a second ago. */
internal fun sensorCheck(sensor: DiscoveredSensor, now: SensorSnapshot, last: SensorCheck.Live?): SensorCheck.Live? {
    if (now.states.isEmpty()) return null
    val metric = now.checkMetric(sensor.kinds) ?: last?.metric
    val value = when (metric) {
        SensorCheckMetric.HEART_RATE -> now.heartRateBpm?.toDouble()
        SensorCheckMetric.CADENCE -> now.cadenceRpm?.toDouble()
        SensorCheckMetric.SPEED -> now.wheelSpeedMps
        SensorCheckMetric.POWER -> now.powerW?.toDouble()
        null -> null
    }
    val isConnected = now.states.values.any { it.isConnected }
    return SensorCheck.Live(sensor, metric, value.takeIf { isConnected }, isConnected)
}

private fun SensorSnapshot.checkMetric(kinds: Set<SensorKind>): SensorCheckMetric? = when {
    SensorKind.POWER in kinds -> SensorCheckMetric.POWER
    SensorKind.SPEED_CADENCE !in kinds -> SensorCheckMetric.HEART_RATE
    hasCadenceSensor -> SensorCheckMetric.CADENCE
    wheelSpeedMps != null -> SensorCheckMetric.SPEED
    else -> null
}
