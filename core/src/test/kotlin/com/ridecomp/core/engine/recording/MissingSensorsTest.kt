package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RiderProfile
import kotlin.test.Test
import kotlin.test.assertEquals

/** Saved sensors that never connected are named once, 30 seconds into the ride (T38.3f). */
class MissingSensorsTest {
    private val strap = SavedSensor("A", "HRM-Dual", setOf(SensorKind.HEART_RATE))
    private val cadence = SavedSensor("B", "Cadence S3", setOf(SensorKind.SPEED_CADENCE))
    private val recorder = recorder(strap, cadence)

    private fun recorder(vararg saved: SavedSensor, isGpsEnabled: Boolean = true) = RideRecorder(
        RideSettings(),
        AltitudeSource.GPS,
        RiderProfile(),
        context = RideContext(isGpsEnabled = isGpsEnabled),
    ).apply {
        handle(RideAction.START, START_MS)
        expectSensors(saved.toList(), START_MS)
    }

    private fun missing(second: Int) = recorder.tick(START_MS + second * 1_000L).live.missingSensors

    private fun link(kind: SensorKind, isConnected: Boolean, second: Int) =
        recorder.onSensor(SensorReading.Connection(kind, isConnected, START_MS + second * 1_000L, "$kind"))

    @Test
    fun `named after 30 seconds, gone as soon as they connect`() {
        link(SensorKind.HEART_RATE, isConnected = true, second = 2)

        assertEquals(emptyList(), missing(29))
        assertEquals(listOf(SensorKind.SPEED_CADENCE), missing(30))

        link(SensorKind.SPEED_CADENCE, isConnected = true, second = 40)
        assertEquals(emptyList(), missing(41))
    }

    @Test
    fun `a sensor that connected and dropped is lost, not missing`() {
        link(SensorKind.HEART_RATE, isConnected = true, second = 2)
        link(SensorKind.HEART_RATE, isConnected = false, second = 5)

        assertEquals(listOf(SensorKind.SPEED_CADENCE), missing(30))
    }

    @Test
    fun `closing it lasts for the whole ride`() {
        assertEquals(2, missing(30).size)

        recorder.handle(RideAction.DISMISS_MISSING_SENSORS, START_MS + 31_000)

        assertEquals(emptyList(), missing(32))
        assertEquals(emptyList(), missing(600))
    }

    @Test
    fun `without saved sensors there is nothing to name`() {
        recorder.expectSensors(emptyList(), START_MS)

        assertEquals(emptyList(), missing(60))
    }

    @Test
    fun `the trainer at home is not missed on an outdoor ride`() {
        val trainer = SavedSensor("C", "KICKR", setOf(SensorKind.POWER, SensorKind.SPEED_CADENCE), isTrainer = true)
        val later = START_MS + 60_000L

        assertEquals(emptyList(), recorder(trainer).tick(later).live.missingSensors)
        assertEquals(listOf(SensorKind.HEART_RATE), recorder(trainer, strap).tick(later).live.missingSensors)
        assertEquals(
            listOf(SensorKind.SPEED_CADENCE, SensorKind.POWER),
            recorder(trainer, isGpsEnabled = false).tick(later).live.missingSensors,
        )
    }

    private companion object {
        const val START_MS = 1_000_000L
    }
}
