package com.ridecomp.core.engine.efforts

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.recording.RIDE_SIM_METER_IN_LAT_DEG
import com.ridecomp.core.engine.recording.RIDE_SIM_START_MS
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.recording.RideRecorder
import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideTotals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Best efforts of rides the recorder paused by itself: the first meters after the stop arrive at once (T38.3d). */
class PausedRideEffortsTest {
    private val recorder =
        RideRecorder(RideSettings(drinkIntervalMin = null, eatIntervalMin = null), AltitudeSource.GPS)
    private val track = RideTrack()
    private var nowMs = RIDE_SIM_START_MS
    private var northM = 0.0

    /** Rides [seconds] at [mps]; the GPS reports as often as the recorder asks for. */
    private fun ride(seconds: Int, mps: Double) = repeat(seconds) {
        nowMs += 1_000
        northM += mps
        if (nowMs % recorder.desiredGpsIntervalMs(nowMs) == 0L) {
            recorder.onLocation(LocationFix(nowMs, -7.0 + northM * RIDE_SIM_METER_IN_LAT_DEG, 110.0, 100.0, 5.0, mps))
        }
        recorder.tick(nowMs).seconds.forEach { track.add(it.sample) }
    }

    private fun efforts() = BestEffortCalculator.calculate(track, RideTotals()).associateBy { it.key }

    @Test
    fun `a long coffee stop is not riding time`() {
        recorder.handle(RideAction.START, nowMs)
        ride(seconds = 1_000, mps = 8.0)
        ride(seconds = 1_200, mps = 0.0)
        ride(seconds = 1_000, mps = 8.0)

        val tenKm = efforts().getValue(BestEffortKey.FASTEST_10_KM).value

        // 10 km at 8 m/s, plus the few seconds before the recorder saw the stop.
        assertEquals(1_250.0, tenKm, absoluteTolerance = 10.0)
    }

    @Test
    fun `starting again after a red light is no speed record`() {
        recorder.handle(RideAction.START, nowMs)
        repeat(10) {
            ride(seconds = 60, mps = 8.0)
            ride(seconds = 30, mps = 0.0)
        }
        ride(seconds = 25, mps = 8.0)

        val efforts = efforts()

        listOf(BestEffortKey.SPEED_30_S, BestEffortKey.SPEED_1_MIN, BestEffortKey.SPEED_5_MIN).forEach {
            val speed = efforts.getValue(it).value
            assertTrue(speed <= 8.0 * 1.001, "$it $speed m/s")
        }
    }
}
