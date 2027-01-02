package com.ridecomp.feature.sensors

import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.SensorCheck
import com.ridecomp.core.engine.sensors.SensorCheckMetric
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.feature.sensors.ui.hint
import com.ridecomp.feature.sensors.viewmodel.CheckedSensor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the check sheet asks the rider to do (T38.3f). */
class SensorCheckHintTest {
    private fun title(
        kind: SensorKind?,
        metric: SensorCheckMetric?,
        value: Double?,
        isConnected: Boolean = true,
    ): Int? {
        val sensor = DiscoveredSensor("A", "S", setOfNotNull(kind), -60)
        return CheckedSensor(sensor, "S", SensorCheck.Live(sensor, metric, value, isConnected)).hint()?.first
    }

    @Test
    fun `turn the pedals while it is 0, stop once it moves`() {
        val kind = SensorKind.SPEED_CADENCE
        assertEquals(R.string.sensors_check_pedal, title(kind, SensorCheckMetric.CADENCE, 0.0))
        assertEquals(R.string.sensors_check_follows, title(kind, SensorCheckMetric.CADENCE, 64.0))
        assertEquals(R.string.sensors_check_wheel, title(kind, SensorCheckMetric.SPEED, 0.0))
        assertEquals(R.string.sensors_check_pedal_or_wheel, title(kind, metric = null, value = null))
        assertEquals(R.string.sensors_check_pedal, title(SensorKind.POWER, SensorCheckMetric.POWER, 0.0))
    }

    @Test
    fun `heart rate never drops to 0, so it asks to move whatever the value`() {
        assertEquals(R.string.sensors_check_move, title(SensorKind.HEART_RATE, SensorCheckMetric.HEART_RATE, 96.0))
    }

    @Test
    fun `no instructions without a connection or a known kind`() {
        assertEquals(
            R.string.sensors_check_dropped_title,
            title(SensorKind.POWER, SensorCheckMetric.POWER, null, isConnected = false),
        )
        assertNull(title(kind = null, metric = null, value = null))
    }
}
