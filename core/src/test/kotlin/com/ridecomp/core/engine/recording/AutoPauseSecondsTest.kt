package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.sensors.PowerMeasurement
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RiderProfile
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The seconds around an automatic pause: setting off counts, standing does not (T38.3e). */
class AutoPauseSecondsTest {
    private class Rider(val recorder: RideRecorder = recorder()) {
        var second = 0
        var northM = 0.0
        val stored = mutableListOf<RideSample>()
        val events = mutableListOf<RideEvent>()
        val nowMs get() = RIDE_SIM_START_MS + second * 1_000L

        fun action(action: RideAction) = keep(requireNotNull(recorder.handle(action, nowMs).getOrThrow()))

        /** One second at [mps] with [watts] on the pedals; [hasFix] false = no signal. */
        fun second(mps: Double, watts: Int, hasFix: Boolean = true): RecorderOutput {
            second++
            northM += mps
            if (hasFix) {
                recorder.onLocation(
                    LocationFix(nowMs, -7.0 + northM * RIDE_SIM_METER_IN_LAT_DEG, 110.0, 100.0, 5.0, mps),
                )
            }
            recorder.onSensor(SensorReading.Power(PowerMeasurement(watts, null, null, null), nowMs, "POWER"))
            return keep(recorder.tick(nowMs))
        }

        /** Sets off hard, rides on, brakes: 70 seconds and an average of [LEG_W]. */
        fun leg() {
            (1..8).forEach { second(it.toDouble(), 300) }
            repeat(60) { second(8.0, 150) }
            second(5.0, 0)
            second(2.0, 0)
        }

        fun stand(seconds: Int) = repeat(seconds) { second(0.0, 0) }

        private fun keep(output: RecorderOutput) = output.also {
            stored += it.seconds.map { second -> second.sample }
            events += it.events
        }

        private fun <T, E> com.ridecomp.core.util.Outcome<T, E>.getOrThrow(): T =
            (this as com.ridecomp.core.util.Outcome.Success).value
    }

    private fun stopAndGo(stops: Int = 20) = Rider().apply {
        action(RideAction.START)
        repeat(stops) {
            leg()
            stand(30)
        }
        leg()
    }

    @Test
    fun `setting off counts and standing does not`() {
        val rider = stopAndGo()
        val totals = rider.recorder.totals(rider.nowMs)

        assertEquals(LEG_W, assertNotNull(totals.avgPowerW).toDouble(), absoluteTolerance = LEG_W * 0.02)
        // 21 legs of 70 s: less than a second off for every stop.
        assertEquals(1_470.0, totals.movingS.toDouble(), absoluteTolerance = 20.0)
        assertEquals(rider.northM, totals.distanceM, absoluteTolerance = rider.northM * 0.003)
    }

    @Test
    fun `the seconds stored are the seconds counted`() {
        val rider = stopAndGo()
        val totals = rider.recorder.totals(rider.nowMs)
        val stops = rider.events.count { it.type == RideEventType.AUTO_PAUSE }

        assertEquals(20, stops)
        assertTrue(abs(rider.stored.size - totals.movingS) <= 1, "${rider.stored.size} of ${totals.movingS} s")
        assertEquals(totals.distanceM, rider.stored.last().distanceM, absoluteTolerance = 0.001)
        assertTrue(rider.stored.zipWithNext().all { (a, b) -> a.timeMs < b.timeMs && a.distanceM <= b.distanceM })
        // Nothing arrives at once: at most the meters of one second, also in the first one after a stop.
        assertTrue(rider.stored.zipWithNext().all { (a, b) -> b.distanceM - a.distanceM < 8.5 })
        val timer = rider.events.filter { it.type in TIMER }.sortedBy { it.timeMs }
        timer.zipWithNext().filter { it.first.type == RideEventType.AUTO_PAUSE }.forEach { (pause, resume) ->
            assertEquals(RideEventType.AUTO_RESUME, resume.type)
            assertTrue(rider.stored.none { it.timeMs > pause.timeMs && it.timeMs <= resume.timeMs })
        }
    }

    @Test
    fun `a crash while standing gives the same averages`() {
        val whole = stopAndGo(stops = 3)
        val before = Rider().apply {
            action(RideAction.START)
            repeat(2) {
                leg()
                stand(30)
            }
            leg()
            stand(3)
        }
        val totals = before.recorder.totals(before.nowMs)

        val after = Rider(recorder()).apply {
            second = before.second
            northM = before.northM
            recorder.restore(
                RIDE_SIM_START_MS,
                RecoveredTotals(distanceM = totals.distanceM, movingMs = totals.movingS * 1_000),
                RideStatus.RECORDING,
                nowMs,
            )
            before.stored.forEach { recorder.replay(it, RIDE_SIM_START_MS) }
            stand(27)
            leg()
        }

        val expected = whole.recorder.totals(whole.nowMs)
        val actual = after.recorder.totals(after.nowMs)
        assertEquals(expected.avgPowerW, actual.avgPowerW)
        assertEquals(expected.normalizedPowerW, actual.normalizedPowerW)
        assertEquals(expected.calories, actual.calories)
    }

    @Test
    fun `a crawl that is no stop loses no second`() {
        val rider = Rider().apply {
            action(RideAction.START)
            leg()
            repeat(4) { second(0.3, 250) }
            leg()
        }

        assertEquals(144, rider.stored.size)
        assertEquals((1..144).toList(), rider.stored.map { ((it.timeMs - RIDE_SIM_START_MS) / 1_000).toInt() })
    }

    @Test
    fun `rolling a little and stopping again stores nothing`() {
        val rider = Rider().apply {
            action(RideAction.START)
            leg()
            stand(30)
        }
        val before = rider.stored.size

        rider.second(1.5, 80)
        rider.second(1.5, 80)
        rider.stand(30)

        assertEquals(RideStatus.AUTO_PAUSED, rider.recorder.currentStatus)
        assertEquals(before, rider.stored.size)
        assertEquals(before, rider.recorder.totals(rider.nowMs).movingS.toInt(), "moving time")
    }

    @Test
    fun `without signal at a stop the seconds are not held back for long`() {
        val rider = Rider().apply {
            action(RideAction.START)
            leg()
            stand(3)
            repeat(300) { second(0.0, 0, hasFix = false) }
        }

        assertTrue(rider.stored.size >= 373 - 60, "${rider.stored.size} stored")
    }

    @Test
    fun `pausing by hand while standing keeps the seconds so far`() {
        val rider = Rider().apply {
            action(RideAction.START)
            leg()
            stand(4)
            action(RideAction.PAUSE)
        }

        assertEquals(74, rider.stored.size)
        assertEquals(74, rider.recorder.totals(rider.nowMs).movingS)
    }

    @Test
    fun `pausing by hand while setting off starts over`() {
        val rider = Rider().apply {
            action(RideAction.START)
            leg()
            stand(30)
        }
        val before = rider.recorder.totals(rider.nowMs)
        val stored = rider.stored.size
        // Two seconds of moving, not yet a resume, then a pause by hand and minutes later on again.
        rider.second(2.0, 200)
        rider.second(2.0, 200)
        rider.action(RideAction.PAUSE)
        rider.stand(120)
        rider.action(RideAction.RESUME)
        rider.leg()

        val after = rider.recorder.totals(rider.nowMs)
        assertEquals(70.0, (rider.stored.size - stored).toDouble(), absoluteTolerance = 1.0)
        assertEquals(70.0, (after.movingS - before.movingS).toDouble(), absoluteTolerance = 1.0)
        assertTrue(rider.stored.zipWithNext().all { (a, b) -> a.timeMs < b.timeMs && a.distanceM <= b.distanceM })
        val pause = rider.events.last { it.type == RideEventType.AUTO_PAUSE }.timeMs
        val resume = rider.events.last { it.type == RideEventType.RESUME }.timeMs
        assertTrue(rider.stored.none { it.timeMs in pause + 1..resume }, "stored during the pause")
    }

    @Test
    fun `the power on the screen follows the pedals while standing`() {
        val rider = Rider().apply {
            action(RideAction.START)
            leg()
            repeat(10) { second(0.0, 0) }
        }

        assertEquals(0, rider.second(0.0, 0).live.sensors.power3sW)
    }

    private companion object {
        /** 8 s at 300 W, 60 s at 150 W and 2 s of braking. */
        const val LEG_W = (8 * 300 + 60 * 150) / 70.0
        val TIMER = setOf(
            RideEventType.START,
            RideEventType.AUTO_PAUSE,
            RideEventType.AUTO_RESUME,
            RideEventType.PAUSE,
        )

        fun recorder() = RideRecorder(
            RideSettings(drinkIntervalMin = null, eatIntervalMin = null),
            AltitudeSource.GPS,
            RiderProfile(weightKg = 70.0),
        )
    }
}
