package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A ride whose GPS runs slower to save battery (T28.0, 12-FEATURE-SPECS §3.1). */
class SlowGpsRideTest {
    /** A ride at 20 km/h whose battery loses a percent every 5 minutes, until the GPS runs every 5 s. */
    private fun slowedDownRide(): RideSimulator {
        val sim = RideSimulator(RideSettings(drinkIntervalMin = null, eatIntervalMin = null, longRideHours = 24))
        sim.action(RideAction.START)
        repeat(20 * 5 * 2) {
            sim.recorder.onBattery(BatteryStatus(100 - it / 10, isCharging = false), sim.nowMs)
            sim.ride(30, kmh = 20.0)
        }
        assertEquals(5_000L, sim.recorder.desiredGpsIntervalMs(sim.nowMs))
        return sim
    }

    /** Like [RideSimulator.ride] with a fix only every 5 s; returns what the ride screen shows each second. */
    private fun RideSimulator.rideSlowGps(
        seconds: Int,
        kmh: Double,
        isFixDue: Boolean = false,
        reportedKmh: Double = kmh,
    ): List<LiveRide> = (1..seconds).map {
        second++
        northM += kmh / 3.6
        if (it % 5 == 0 || isFixDue) {
            val latDeg = -7.0 + northM * RIDE_SIM_METER_IN_LAT_DEG
            recorder.onLocation(LocationFix(nowMs, latDeg, 110.0, 100.0, 5.0, reportedKmh / 3.6))
        }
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

        assertTrue(sim.live().maxSpeedMps < 50.0 / 3.6)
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
