package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.sensors.CscMeasurement
import com.ridecomp.core.engine.sensors.RevolutionData
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RiderProfile
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The distance of a wheel sensor is what the wheel turned, whatever the radio and the stops do (T38.5). */
class WheelDistanceRideTest {
    private var recorder = recorder(isAutoPauseEnabled = false)
    private var second = 0
    private var turns = 0L
    private var lastTurnS = 0
    private var northM = 0.0
    private var shownM = 0.0
    private var suggestedMm: Int? = null

    private fun recorder(isAutoPauseEnabled: Boolean) = RideRecorder(
        RideSettings(isAutoPauseEnabled = isAutoPauseEnabled, drinkIntervalMin = null, eatIntervalMin = null),
        AltitudeSource.GPS,
        RiderProfile(wheelCircumferenceMm = WHEEL_MM),
    )

    /** Rides on for a second; [isHeard] = the packet arrives. A turning wheel does [perSecond] whole turns. */
    private fun ride(perSecond: Int, isHeard: Boolean = true, hasGps: Boolean = true, wheelM: Double = WHEEL_M) {
        second++
        turns += perSecond
        northM += perSecond * wheelM
        if (perSecond > 0) lastTurnS = second
        if (hasGps) {
            val speed = perSecond * wheelM
            recorder.onLocation(LocationFix(at(second), -7.0 + northM / M_PER_DEG, 110.0, 100.0, 5.0, speed))
        }
        if (isHeard) {
            val wheel = RevolutionData(turns, lastTurnS * TICKS % TICK_RANGE, TICKS)
            recorder.onSensor(SensorReading.SpeedCadence(CscMeasurement(wheel, null), at(second), WHEEL))
        }
        val live = recorder.tick(at(second)).live
        assertTrue(live.distanceM >= shownM, "the distance went back in second $second")
        shownM = live.distanceM
        suggestedMm = live.suggestedWheelMm
    }

    private fun at(second: Int) = START_MS + second * MS

    private fun start() = recorder.handle(RideAction.START, START_MS)

    private fun assertRode(meters: Double) = assertEquals(meters, shownM, absoluteTolerance = 20.0)

    @Test
    fun `forty stops add nothing when the sensor repeats its last count`() {
        start()
        repeat(40) {
            repeat(60) { ride(perSecond = 4) }
            repeat(20) { ride(perSecond = 0) }
        }

        assertRode(40 * 60 * 8.0)
    }

    private fun rideWithSilentStops() {
        start()
        repeat(60) { ride(perSecond = 4) }
        repeat(40) {
            repeat(20) { ride(perSecond = 0, isHeard = false) }
            repeat(60) { ride(perSecond = 4) }
        }
    }

    @Test
    fun `forty stops add nothing when the sensor goes silent`() {
        rideWithSilentStops()

        assertRode(41 * 60 * 8.0)
    }

    @Test
    fun `forty automatic pauses add nothing when the sensor goes silent`() {
        recorder = recorder(isAutoPauseEnabled = true)
        rideWithSilentStops()

        assertRode(41 * 60 * 8.0)
    }

    @Test
    fun `lost packets lose no distance`() {
        val radio = Random(7)
        start()
        repeat(1_800) { ride(perSecond = 3 + it / 60 % 3, isHeard = radio.nextInt(10) >= 3) }

        assertRode(turns * WHEEL_M)
    }

    @Test
    fun `ten silent seconds are ridden once, by GPS or by the wheel`() {
        start()
        repeat(60) { ride(perSecond = 4) }
        repeat(10) { ride(perSecond = 4, isHeard = false) }
        repeat(60) { ride(perSecond = 4) }
        repeat(10) { ride(perSecond = 4, isHeard = false, hasGps = false) }
        repeat(60) { ride(perSecond = 4) }

        assertRode(200 * 8.0)
    }

    @Test
    fun `a sensor that connects again counts from there`() {
        start()
        repeat(60) { ride(perSecond = 4) }
        recorder.onSensor(SensorReading.Connection(SensorKind.SPEED_CADENCE, false, at(second), WHEEL))
        repeat(30) { ride(perSecond = 4, isHeard = false) }
        turns = 0
        recorder.onSensor(SensorReading.Connection(SensorKind.SPEED_CADENCE, true, at(second), WHEEL))
        repeat(60) { ride(perSecond = 4) }

        assertRode(150 * 8.0)
    }

    @Test
    fun `a wheel turned during a pause is not ridden`() {
        start()
        repeat(60) { ride(perSecond = 4) }
        recorder.handle(RideAction.PAUSE, at(second))
        repeat(20) { ride(perSecond = 1) }
        repeat(20) { ride(perSecond = 1, isHeard = false) }
        recorder.handle(RideAction.RESUME, at(second))
        repeat(60) { ride(perSecond = 4) }

        assertRode(120 * 8.0)
    }

    @Test
    fun `the ride says how big the wheel really is`() {
        start()
        repeat(500) { ride(perSecond = 4, wheelM = 2.1) }
        assertNull(suggestedMm)
        repeat(300) { ride(perSecond = 4, wheelM = 2.1) }

        assertEquals(2_100.0, assertNotNull(suggestedMm).toDouble(), absoluteTolerance = 10.0)
        // Until the rider changes it, the distance is the one of the wheel as it is set.
        assertRode(800 * 8.0)
    }

    private companion object {
        const val START_MS = 1_767_225_600_000L
        const val MS = 1_000L
        const val TICKS = 1_024
        const val TICK_RANGE = 65_536
        const val WHEEL_MM = 2_000
        const val WHEEL_M = 2.0
        const val M_PER_DEG = 111_195.0
        const val WHEEL = "WHEEL:1"
    }
}
