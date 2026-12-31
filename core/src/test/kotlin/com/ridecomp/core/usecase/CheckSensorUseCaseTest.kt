package com.ridecomp.core.usecase

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.sensors.BleConfig
import com.ridecomp.core.engine.sensors.CscMeasurement
import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.HeartRateMeasurement
import com.ridecomp.core.engine.sensors.PowerMeasurement
import com.ridecomp.core.engine.sensors.RevolutionData
import com.ridecomp.core.engine.sensors.SensorCheck
import com.ridecomp.core.engine.sensors.SensorCheckMetric
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorProbe
import com.ridecomp.core.engine.sensors.SensorProbeResult
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.source.Clock
import com.ridecomp.core.testing.FakeSensorConnector
import com.ridecomp.core.testing.FakeSensorProbe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Looking at a sensor's live value before it is saved (T38.3f). */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckSensorUseCaseTest {
    private val connector = FakeSensorConnector()
    private val probe = FakeSensorProbe()
    private val strap = DiscoveredSensor("C0:4F:2A", "HRM-Dual", setOf(SensorKind.HEART_RATE), -60)
    private val cadence = DiscoveredSensor("C0:7C:1E", "Cadence S3", setOf(SensorKind.SPEED_CADENCE), -60)
    private val seen = mutableListOf<SensorCheck>()

    private fun TestScope.check(
        sensor: DiscoveredSensor,
        probe: SensorProbe = this@CheckSensorUseCaseTest.probe,
        /** Real time per second of waiting: a busy phone is late every second. */
        slowness: Double = 1.0,
    ): Job {
        val clock = object : Clock {
            override fun nowMs() = (currentTime * slowness).toLong()

            override fun monotonicMs() = nowMs()
        }
        val job = backgroundScope.launch { CheckSensorUseCase(probe, connector, clock)(sensor).collect { seen += it } }
        runCurrent()
        return job
    }

    private fun TestScope.link(sensor: DiscoveredSensor, isConnected: Boolean = true) = sensor.kinds.forEach {
        connector.readingsFlow.tryEmit(SensorReading.Connection(it, isConnected, currentTime, sensor.address))
    }

    private fun TestScope.second() {
        advanceTimeBy(Units.MS_PER_SECOND)
        runCurrent()
    }

    private fun live() = assertIs<SensorCheck.Live>(seen.last())

    @Test
    fun `the heart rate shows once connected, and closing lets the sensor go`() = runTest {
        val job = check(strap)
        assertEquals(listOf<SensorCheck>(SensorCheck.Connecting), seen)

        link(strap)
        connector.readingsFlow.tryEmit(
            SensorReading.HeartRate(HeartRateMeasurement(96, emptyList()), currentTime, strap.address),
        )
        second()

        assertEquals(SensorCheck.Live(strap, SensorCheckMetric.HEART_RATE, 96.0, isConnected = true), live())
        job.cancel()
        runCurrent()
        assertEquals(0, connector.activeCollectors)
        assertTrue(probe.probed.isEmpty())
    }

    @Test
    fun `it only listens, a trainer of somebody else is not taken over`() = runTest {
        check(strap)

        assertFalse(connector.lastCanControl)
    }

    @Test
    fun `cadence follows the pedals and goes back to 0 when they stop`() = runTest {
        check(cadence)
        link(cadence)
        second()
        // Not known yet whether it measures the wheel or the pedals.
        assertEquals(SensorCheck.Live(cadence, metric = null, value = null, isConnected = true), live())

        // 60 rpm: one turn a second.
        for (turn in 1..5) {
            crank(turn, turn * TICKS)
            second()
        }
        assertEquals(SensorCheckMetric.CADENCE, live().metric)
        assertEquals(60.0, live().value)

        repeat(5) {
            crank(5, 5 * TICKS)
            second()
        }
        assertEquals(0.0, live().value)
    }

    private fun TestScope.crank(revolutions: Int, ticks: Int) = connector.readingsFlow.tryEmit(
        SensorReading.SpeedCadence(
            CscMeasurement(wheel = null, crank = RevolutionData(revolutions.toLong(), ticks, TICKS)),
            currentTime,
            cadence.address,
        ),
    )

    @Test
    fun `a speed sensor shows speed, a power meter watts`() = runTest {
        check(cadence)
        link(cadence)
        for (turn in 1..5) {
            connector.readingsFlow.tryEmit(
                SensorReading.SpeedCadence(
                    CscMeasurement(wheel = RevolutionData(turn.toLong(), turn * TICKS, TICKS), crank = null),
                    currentTime,
                    cadence.address,
                ),
            )
            second()
        }
        assertEquals(SensorCheckMetric.SPEED, live().metric)
        assertTrue((live().value ?: 0.0) > 0)

        val meter = DiscoveredSensor("C0:01", "Meter", setOf(SensorKind.POWER, SensorKind.SPEED_CADENCE), -60)
        check(meter)
        link(meter)
        connector.readingsFlow.tryEmit(
            SensorReading.Power(PowerMeasurement(142, null, null, null), currentTime, meter.address),
        )
        second()
        assertEquals(SensorCheck.Live(meter, SensorCheckMetric.POWER, 142.0, isConnected = true), live())
    }

    @Test
    fun `no connection within the connect timeout is unreachable and stops trying`() = runTest {
        check(strap)

        advanceTimeBy(BleConfig.CONNECT_TIMEOUT_MS - 1)
        assertEquals<SensorCheck>(SensorCheck.Connecting, seen.last())
        second()

        assertEquals<SensorCheck>(SensorCheck.Unreachable, seen.last())
        assertEquals(0, connector.activeCollectors)
    }

    @Test
    fun `the sensor is let go after a minute`() = runTest {
        check(strap)
        link(strap)
        connector.readingsFlow.tryEmit(
            SensorReading.HeartRate(HeartRateMeasurement(96, emptyList()), currentTime, strap.address),
        )
        advanceTimeBy(BleConfig.LIVE_CHECK_TIMEOUT_MS - 1)
        assertTrue(live().isConnected)
        second()

        assertEquals(SensorCheck.Live(strap, SensorCheckMetric.HEART_RATE, null, isConnected = false), live())
        assertEquals(0, connector.activeCollectors)
    }

    @Test
    fun `the minute is a minute on a busy phone too`() = runTest {
        check(strap, slowness = 1.25)
        link(strap)

        advanceTimeBy(47_001)
        assertTrue(live().isConnected)
        second()

        assertFalse(live().isConnected)
        assertEquals(0, connector.activeCollectors)
    }

    @Test
    fun `asking what a device is counts for the minute`() = runTest {
        val watch = strap.copy(kinds = emptySet())
        val slowProbe = object : SensorProbe {
            override suspend fun probe(address: String): SensorProbeResult {
                delay(15_000)
                return SensorProbeResult.Supported(strap.kinds, isTrainer = false)
            }
        }
        check(watch, slowProbe)
        advanceTimeBy(15_001)
        link(strap)

        advanceTimeBy(43_999)
        assertTrue(live().isConnected)
        advanceTimeBy(1_001)
        assertFalse(live().isConnected)
    }

    @Test
    fun `a sensor that drops out shows no value and may come back`() = runTest {
        check(strap)
        link(strap)
        second()
        link(strap, isConnected = false)
        second()
        assertFalse(live().isConnected)
        assertNull(live().value)

        link(strap)
        second()
        assertTrue(live().isConnected)
    }

    @Test
    fun `a device that does not say what it is is asked first`() = runTest {
        val watch = DiscoveredSensor("EE:FF", "Watch", emptySet(), -60)
        probe.results["EE:FF"] =
            SensorProbeResult.Supported(setOf(SensorKind.HEART_RATE), isTrainer = false, isGloryFitWatch = true)
        check(watch)
        val known = watch.copy(kinds = setOf(SensorKind.HEART_RATE), isGloryFitWatch = true)
        link(known)
        second()

        assertEquals(known, live().sensor)
        assertTrue(connector.lastSensors.single().isGloryFitWatch)

        probe.results["EE:FF"] = SensorProbeResult.NoSupportedService
        check(watch)
        assertEquals<SensorCheck>(SensorCheck.NoSupportedService, seen.last())
        check(watch.copy(address = "00:00"))
        assertEquals<SensorCheck>(SensorCheck.Unreachable, seen.last())
    }

    private companion object {
        const val TICKS = 1_024
    }
}
