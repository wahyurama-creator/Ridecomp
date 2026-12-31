package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.sensors.CscMeasurement
import com.ridecomp.core.engine.sensors.PowerMeasurement
import com.ridecomp.core.engine.sensors.RevolutionData
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.RiderProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whole rides with a sensor that drops out, two sensors of a kind or wrong values (T38.3). */
class SensorDropoutRideTest {
    private fun recorder() = RideRecorder(
        RideSettings(isAutoPauseEnabled = false, drinkIntervalMin = null, eatIntervalMin = null),
        AltitudeSource.GPS,
        RiderProfile(weightKg = 70.0, wheelCircumferenceMm = 2_000, ftpW = 220),
    )

    private fun at(second: Int) = START_MS + second * MS

    private fun fix(second: Int, speedMps: Double? = SPEED_MPS) =
        LocationFix(at(second), -7.0 + second * SPEED_MPS / M_PER_DEG, 110.0, 100.0, 5.0, speedMps)

    private fun RideRecorder.power(second: Int, watts: Int) =
        onSensor(SensorReading.Power(PowerMeasurement(watts, null, null, null), at(second), POWER_METER))

    private fun RideRecorder.link(second: Int, isConnected: Boolean) =
        onSensor(SensorReading.Connection(SensorKind.POWER, isConnected, at(second), POWER_METER))

    /** 5 minutes at 200 W, coasting in the last one, with the power meter gone in seconds 100..159. */
    private fun RideRecorder.second(second: Int): RecorderOutput {
        if (second == DROP.first) link(second, isConnected = false)
        if (second == DROP.last + 1) link(second, isConnected = true)
        onLocation(fix(second))
        if (second !in DROP) power(second, if (second <= COAST_FROM) 200 else 0)
        return tick(at(second))
    }

    private fun assertRode(totals: RideTotals) {
        // 180 s at 200 W and 60 s at 0 W; the last value before the loss is used 3 s more.
        assertEquals(150.0, assertNotNull(totals.avgPowerW).toDouble(), absoluteTolerance = 1.0)
        assertEquals(200, totals.maxPowerW)
        assertNull(totals.estAvgPowerW)
    }

    @Test
    fun `a power dropout is left out and coasting stays 0 W`() {
        val recorder = recorder()
        recorder.handle(RideAction.START, START_MS)

        for (second in 1..RIDE_S) {
            val output = recorder.second(second)
            if (second in DROP.first + STALE_S..DROP.last) {
                val live = output.live.sensors
                assertEquals(listOf(null, null, null), listOf(live.powerW, live.power3sW, live.power10sW), "$second")
                assertEquals(listOf(null, null), listOf(live.powerZone, live.wattsPerKg), "$second")
                assertEquals(200, live.avgPowerW, "$second")
                assertNull(output.seconds.single().sample.powerW)
                assertNull(output.seconds.single().sample.estPowerW)
            }
        }

        assertRode(recorder.totals(at(RIDE_S)))
    }

    @Test
    fun `a crash during the dropout gives the same totals`() {
        val before = recorder()
        before.handle(RideAction.START, START_MS)
        val stored = (1..CRASH_S).flatMap { before.second(it).seconds }.map { it.sample }
        val whole = recorder().also { recorder ->
            recorder.handle(RideAction.START, START_MS)
            (1..RIDE_S).forEach { recorder.second(it) }
        }.totals(at(RIDE_S))

        val after = recovered(stored)
        (CRASH_S + 1..RIDE_S).forEach { after.second(it) }

        val totals = after.totals(at(RIDE_S))
        assertRode(totals)
        assertEquals(whole.avgPowerW, totals.avgPowerW)
        assertEquals(whole.normalizedPowerW, totals.normalizedPowerW)
    }

    @Test
    fun `a ride recovered without its power meter does not switch to the estimate`() {
        val before = recorder()
        before.handle(RideAction.START, START_MS)
        val stored = (1..CRASH_S).flatMap { before.second(it).seconds }.map { it.sample }

        val after = recovered(stored)
        after.onLocation(fix(CRASH_S + 1))
        val output = after.tick(at(CRASH_S + 1))

        assertNull(output.seconds.single().sample.estPowerW)
        assertTrue(output.live.sensors.snapshot.hasPowerMeter)
        assertEquals(200, output.live.sensors.avgPowerW)
    }

    private fun recovered(stored: List<RideSample>) = recorder().also { recorder ->
        val totals = RecoveredTotals(distanceM = CRASH_S * SPEED_MPS, movingMs = CRASH_S * MS)
        recorder.restore(START_MS, totals, RideStatus.RECORDING, at(CRASH_S))
        stored.forEach { recorder.replay(it, START_MS) }
    }

    /** One minute at 8 m/s with the wheel counters that [revolutions] gives for a second. */
    private fun wheelRide(revolutions: (Int) -> List<Long>): RideTotals {
        val recorder = recorder()
        recorder.handle(RideAction.START, START_MS)
        for (second in 1..60) {
            recorder.onLocation(fix(second))
            revolutions(second).forEachIndexed { device, count ->
                val wheel = RevolutionData(count, second * TICKS, TICKS)
                recorder.onSensor(SensorReading.SpeedCadence(CscMeasurement(wheel, null), at(second), "WHEEL:$device"))
            }
            recorder.tick(at(second))
        }
        return recorder.totals(at(60))
    }

    @Test
    fun `two wheel sensors do not add up to a journey around the world`() {
        val totals = wheelRide { listOf(100L + it * 4, 900_000L + it * 4) }

        assertEquals(480.0, totals.distanceM, absoluteTolerance = 20.0)
        assertEquals(SPEED_MPS, totals.maxSpeedMps, absoluteTolerance = 0.5)
    }

    @Test
    fun `a wheel counter that goes back or restarts adds no distance`() {
        val back = wheelRide { listOf(1_000L + it * 4 - if (it >= 30) 5 else 0) }
        val restart = wheelRide { listOf(if (it < 30) 5_000L + it * 4 else it * 4L) }

        listOf(back, restart).forEach {
            assertEquals(480.0, it.distanceM, absoluteTolerance = 20.0)
            assertEquals(SPEED_MPS, it.maxSpeedMps, absoluteTolerance = 0.5)
        }
    }

    @Test
    fun `a broken GPS speed does not end the ride`() {
        val recorder = recorder()
        recorder.handle(RideAction.START, START_MS)
        for (second in 1..30) {
            recorder.onLocation(fix(second, if (second == 15) Double.NaN else SPEED_MPS))
            recorder.tick(at(second))
        }

        assertEquals(SPEED_MPS, recorder.totals(at(30)).maxSpeedMps, absoluteTolerance = 0.1)
    }

    private companion object {
        const val START_MS = 1_767_225_600_000L
        const val MS = 1_000L
        const val TICKS = 1_024
        const val SPEED_MPS = 8.0
        const val M_PER_DEG = 111_195.0
        const val POWER_METER = "AA:01"
        const val RIDE_S = 300
        const val COAST_FROM = 240
        const val CRASH_S = 130
        const val STALE_S = 3
        val DROP = 100..159
    }
}
