package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.util.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A ride whose GPS runs slower to save battery (T28.0, 12-FEATURE-SPECS §3.1). */
class SlowGpsRideTest {
    /** A ride at 20 km/h whose battery loses a percent every 5 minutes, until the GPS runs every 5 s. */
    private fun slowedDownRide(
        source: AltitudeSource = AltitudeSource.GPS,
        isAutoPauseEnabled: Boolean = true,
    ): RideSimulator {
        val settings = RideSettings(drinkIntervalMin = null, eatIntervalMin = null, longRideHours = 24)
        val sim = RideSimulator(settings.copy(isAutoPauseEnabled = isAutoPauseEnabled), altitudeSource = source)
        sim.action(RideAction.START)
        repeat(20 * 5 * 2) {
            sim.recorder.onBattery(BatteryStatus(100 - it / 10, isCharging = false), sim.nowMs)
            sim.ride(30, kmh = 20.0)
        }
        assertEquals(5_000L, sim.recorder.desiredGpsIntervalMs(sim.nowMs))
        return sim
    }

    private var climbedM = 0.0

    /** How far every second fix lies beside the road. */
    private var sidewaysM = 0.0

    /** Like [RideSimulator.ride] with a fix only every 5 s; returns what the ride screen shows each second. */
    private fun RideSimulator.rideSlowGps(
        seconds: Int,
        kmh: Double,
        isFixDue: Boolean = false,
        reportedKmh: Double? = kmh,
        gradePercent: Double = 0.0,
        wanderM: Double = 0.0,
    ): List<LiveRide> = (1..seconds).map {
        second++
        northM += kmh / 3.6
        if (it % 5 == 0 || isFixDue) {
            val latDeg = -7.0 + (northM + if (it % 10 == 0) wanderM else 0.0) * RIDE_SIM_METER_IN_LAT_DEG
            val lonDeg = 110.0 + (if (it % 10 == 5) sidewaysM else 0.0) * RIDE_SIM_METER_IN_LAT_DEG
            recorder.onLocation(LocationFix(nowMs, latDeg, lonDeg, 100.0, 5.0, reportedKmh?.div(3.6)))
        }
        climbedM += kmh / 3.6 * gradePercent / 100
        recorder.onAltitude(100.0 + climbedM, nowMs)
        recorder.tick(nowMs).live
    }

    @Test
    fun `speed and position stay between two fixes, and a stop is still seen`() {
        val sim = slowedDownRide()
        assertEquals(2, sim.events.count { it == RideEventType.GPS_RATE_CHANGED })

        val riding = sim.rideSlowGps(60, kmh = 20.0)
        assertTrue(riding.all { it.hasGpsFix && (it.speedMps ?: 0.0) > 5.0 })
        assertEquals(5_000L, riding.last().gpsIntervalMs)
        val stopped = sim.rideSlowGps(20, kmh = 0.0)
        assertEquals(RideStatus.AUTO_PAUSED, stopped.last().status)
    }

    @Test
    fun `one slow fix neither pauses the ride nor drops the way to it`() {
        val sim = slowedDownRide()
        val distanceM = sim.rideSlowGps(60, kmh = 20.0).last().distanceM

        val braking = sim.rideSlowGps(4, kmh = 20.0) + sim.rideSlowGps(1, kmh = 0.0, isFixDue = true)

        assertEquals(4 * 20.0 / 3.6, braking.last().distanceM - distanceM, 0.5)
        assertTrue(sim.rideSlowGps(5, kmh = 20.0).none { it.status == RideStatus.AUTO_PAUSED })
    }

    @Test
    fun `one wrong speed is not the maximum`() {
        val sim = slowedDownRide()
        sim.rideSlowGps(60, kmh = 20.0)

        sim.rideSlowGps(5, kmh = 20.0, reportedKmh = 70.0)

        assertTrue(sim.live().maxSpeedMps < 25.0 / 3.6)
        val lap = sim.recorder.handle(RideAction.LAP, sim.nowMs).getOrNull()?.laps?.single()
        assertTrue(requireNotNull(lap).maxSpeedMps < 25.0 / 3.6)
    }

    @Test
    fun `a short descent is the maximum`() {
        val sim = slowedDownRide()
        sim.rideSlowGps(60, kmh = 25.0)

        sim.rideSlowGps(10, kmh = 50.0)

        assertEquals(50.0, sim.live().maxSpeedMps * 3.6, 2.0)
    }

    @Test
    fun `standing still with a wandering position adds no distance`() {
        val sim = slowedDownRide(isAutoPauseEnabled = false)
        sim.rideSlowGps(60, kmh = 20.0)
        val distanceM = sim.rideSlowGps(5, kmh = 0.0).last().distanceM

        assertEquals(distanceM, sim.rideSlowGps(60, kmh = 0.0, wanderM = 9.0).last().distanceM)
    }

    @Test
    fun `rolling on in a queue between two stops counts`() {
        val sim = slowedDownRide(isAutoPauseEnabled = false)
        val distanceM = sim.rideSlowGps(10, kmh = 0.0).last().distanceM

        // 16 m within 5 s, standing at both fixes.
        val rolled = sim.rideSlowGps(5, kmh = 11.52, reportedKmh = 0.0).last().distanceM

        assertEquals(16.0, rolled - distanceM, 0.5)
    }

    @Test
    fun `without a reported speed one wrong position is not the maximum`() {
        val sim = slowedDownRide()
        sim.rideSlowGps(60, kmh = 20.0, reportedKmh = null)

        sim.rideSlowGps(10, kmh = 20.0, reportedKmh = null, wanderM = 40.0)
        sim.rideSlowGps(20, kmh = 20.0, reportedKmh = null)
        sidewaysM = 40.0
        sim.rideSlowGps(10, kmh = 20.0, reportedKmh = null)

        assertTrue(sim.live().maxSpeedMps < 25.0 / 3.6)
    }

    @Test
    fun `the grade of a steady climb stays steady`() {
        val sim = slowedDownRide(AltitudeSource.BAROMETER)
        sim.rideSlowGps(120, kmh = 20.0, gradePercent = 10.0)

        val grades = sim.rideSlowGps(60, kmh = 20.0, gradePercent = 10.0).map { it.elevation.gradePercent ?: 0.0 }

        assertTrue(grades.all { it in 9.0..11.0 }, grades.toString())

        // One wrong speed does not disturb it.
        val after = sim.rideSlowGps(5, kmh = 20.0, reportedKmh = 70.0, gradePercent = 10.0) +
            sim.rideSlowGps(30, kmh = 20.0, gradePercent = 10.0)
        assertTrue(after.all { (it.elevation.gradePercent ?: 0.0) in 8.5..11.5 }, after.toString())
    }

    @Test
    fun `charging returns to 1 Hz without reporting a lost signal`() {
        val sim = slowedDownRide()
        sim.rideSlowGps(60, kmh = 20.0)

        sim.second += 4
        sim.recorder.onBattery(BatteryStatus(80, isCharging = true), sim.nowMs)

        val live = sim.live()
        assertTrue(live.hasGpsFix && live.isGpsIntervalNew)
        assertEquals(GpsConfig.INTERVAL_MS, live.gpsIntervalMs)
    }
}
