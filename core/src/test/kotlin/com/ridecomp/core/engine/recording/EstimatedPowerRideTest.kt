package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RiderProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** POWER EST through the whole recorder (T38.3b). */
class EstimatedPowerRideTest {
    private val recorder = RideRecorder(
        RideSettings(isAutoPauseEnabled = false, drinkIntervalMin = null, eatIntervalMin = null),
        AltitudeSource.BAROMETER,
        RiderProfile(weightKg = 71.0),
    )
    private var second = 0
    private var northM = 0.0
    private var altitudeM = 100.0
    private val nowMs get() = RIDE_SIM_START_MS + second * 1_000L

    /** One second at 6 m/s on a road of [gradePercent]; returns POWER EST on the screen. */
    private fun ride(gradePercent: Double, latDeg: Double = -7.0): Int? {
        second++
        northM += SPEED_MPS
        altitudeM += SPEED_MPS * gradePercent / 100
        recorder.onAltitude(altitudeM, nowMs)
        recorder.onLocation(
            LocationFix(nowMs, latDeg + northM * RIDE_SIM_METER_IN_LAT_DEG, 110.0, 100.0, 5.0, SPEED_MPS),
        )
        return recorder.tick(nowMs).live.sensors.estimatedPowerW
    }

    @Test
    fun `the power of a hill comes within seconds`() {
        recorder.handle(RideAction.START, nowMs)
        repeat(60) { ride(gradePercent = 0.0) }
        val flat = assertNotNull(ride(gradePercent = 0.0))
        val hill = (1..60).map { assertNotNull(ride(gradePercent = 5.0)) }
        val top = hill.last()

        assertTrue(top > flat + 200, "flat $flat W, hill $top W")
        assertTrue(hill[5] > (flat + top) / 2, "after 6 s: ${hill[5]} of $top W")
        assertEquals(top.toDouble(), hill[9].toDouble(), absoluteTolerance = 5.0)
    }

    @Test
    fun `rolling without pedalling lowers the average`() {
        recorder.handle(RideAction.START, nowMs)
        repeat(300) { ride(gradePercent = 0.0) }
        val riding = assertNotNull(recorder.tick(nowMs + 1).live.sensors.avgEstimatedPowerW)
        repeat(300) { ride(gradePercent = -5.0) }

        val average = assertNotNull(recorder.tick(nowMs + 1).live.sensors.avgEstimatedPowerW)
        assertEquals(riding / 2.0, average.toDouble(), absoluteTolerance = 3.0)
    }

    @Test
    fun `warm air makes the same change of the barometer a higher climb`() {
        fun climb(latDeg: Double): LiveRide {
            val test = EstimatedPowerRideTest()
            test.recorder.handle(RideAction.START, test.nowMs)
            repeat(300) { test.ride(gradePercent = 5.0, latDeg) }
            return test.recorder.tick(test.nowMs + 1).live
        }
        val warm = climb(latDeg = -7.0)
        val cool = climb(latDeg = 50.0)

        assertEquals(1.046, warm.elevation.ascentM / cool.elevation.ascentM, absoluteTolerance = 0.005)
        assertTrue(assertNotNull(warm.sensors.estimatedPowerW) > assertNotNull(cool.sensors.estimatedPowerW) + 5)
    }

    private companion object {
        const val SPEED_MPS = 6.0
    }
}
