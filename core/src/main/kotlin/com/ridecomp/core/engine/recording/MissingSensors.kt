package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.sensors.BleConfig
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorSnapshot

/**
 * Saved sensors that never connected in this ride (T38.3f), by kind: with a cadence sensor on each of two bikes only
 * one connects, and that is enough.
 */
internal class MissingSensors {
    private var expected: Set<SensorKind> = emptySet()
    private var sinceMs = 0L
    private var isDismissed = false

    fun expect(kinds: Set<SensorKind>, nowMs: Long) {
        expected = kinds
        sinceMs = nowMs
    }

    fun dismiss() {
        isDismissed = true
    }

    fun at(nowMs: Long, sensors: SensorSnapshot): List<SensorKind> =
        if (isDismissed || nowMs - sinceMs < BleConfig.MISSING_SENSOR_NOTICE_MS) {
            emptyList()
        } else {
            SensorKind.entries.filter { it in expected && it !in sensors.states }
        }
}
