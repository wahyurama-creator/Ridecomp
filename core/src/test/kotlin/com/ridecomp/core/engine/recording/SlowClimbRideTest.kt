package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import kotlin.random.Random
import kotlin.random.asJavaRandom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Climbs so steep that the rider is almost standing, and a GPS that moves while the rider rests (T10.28). */
class SlowClimbRideTest {
    private var random = Random(SEED).asJavaRandom()
    private val events = mutableListOf<RideEventType>()
    private var recorder = newRecorder(isAutoPauseEnabled = true)
    private var second = 0
    private var northM = 0.0
    private var altitudeM = 100.0
    private var wanderM = 0.0
    private var isBarometerSilent = false
    private val nowMs get() = RIDE_SIM_START_MS + second * 1_000L
    private val totals get() = recorder.totals(nowMs)

    private fun newRecorder(isAutoPauseEnabled: Boolean) = RideRecorder(
        RideSettings(isAutoPauseEnabled = isAutoPauseEnabled, drinkIntervalMin = null, eatIntervalMin = null),
        AltitudeSource.BAROMETER,
    ).also { it.handle(RideAction.START, RIDE_SIM_START_MS) }

    /** One second of the phone: [reportedMps] is its GPS speed, [offsetM] how far the position is off. */
    private fun tick(reportedMps: Double, offsetM: Double = 0.0): LiveRide {
        if (!isBarometerSilent) recorder.onAltitude(altitudeM + random.nextGaussian() * 0.15, nowMs)
        recorder.onLocation(
            LocationFix(
                nowMs,
                -7.0 + (northM + offsetM) * RIDE_SIM_METER_IN_LAT_DEG,
                110.0,
                altitudeM,
                6.0,
                reportedMps,
            ),
        )
        return recorder.tick(nowMs).also { events += it.events.map { event -> event.type } }.live
    }

    /** Rides with a position that wanders a few meters; below [silentBelowMps] the phone reports speed 0. */
    private fun ride(seconds: Int, kmh: Double, gradePercent: Double = 0.0, silentBelowMps: Double = 0.0) {
        repeat(seconds) {
            second++
            val speedMps = kmh / 3.6
            northM += speedMps
            altitudeM += speedMps * gradePercent / 100
            wanderM = wanderM * 0.95 + random.nextGaussian() * 0.8
            val reported = (speedMps + random.nextGaussian() * 0.35).coerceAtLeast(0.0)
            tick(if (reported < silentBelowMps) 0.0 else reported, wanderM)
        }
    }

    private fun rest(seconds: Int): LiveRide = (1..seconds).map {
        second++
        tick(0.0)
    }.last()

    /** Like [rest], while the position wanders on. */
    private fun restWandering(seconds: Int): List<RideStatus> = (1..seconds).map {
        second++
        wanderM = wanderM * 0.95 + random.nextGaussian() * 0.8
        tick(0.0, wanderM).status
    }

    private fun climb(kmh: Double, silentBelowMps: Double = 0.0) =
        ride((CLIMB_M / (kmh / 3.6 * GRADE / 100)).toInt(), kmh, GRADE, silentBelowMps)

    @Test
    fun `a climb slower than walking counts in full`() {
        listOf(2.0, 2.5, 3.0, 4.0).forEach { kmh ->
            val ride = SlowClimbRideTest()
            ride.ride(120, kmh = 18.0)
            val before = ride.totals
            ride.climb(kmh)

            assertEquals(CLIMB_M, ride.totals.ascentM - before.ascentM, 8.0, "climb at $kmh km/h")
            val wayM = CLIMB_M / GRADE * 100
            assertEquals(wayM, ride.totals.distanceM - before.distanceM, wayM * 0.1, "way at $kmh km/h")
            // From 18 to 2 km/h at once looks like a stop: one pause, whose seconds come back.
            assertTrue(ride.events.count { it == RideEventType.AUTO_PAUSE } <= 1, "${ride.events} at $kmh km/h")
        }
    }

    @Test
    fun `a phone that reports 0 below 2 kmh counts the climb too`() {
        listOf(2.5, 3.0, 4.0).forEach { kmh ->
            val ride = SlowClimbRideTest()
            ride.ride(120, kmh = 18.0)
            val before = ride.totals
            ride.climb(kmh, silentBelowMps = 0.6)

            assertEquals(CLIMB_M, ride.totals.ascentM - before.ascentM, 8.0, "climb at $kmh km/h")
            val wayM = CLIMB_M / GRADE * 100
            assertEquals(wayM, ride.totals.distanceM - before.distanceM, wayM * 0.15, "way at $kmh km/h")
        }
    }

    @Test
    fun `the barometer confirms a climb at which the phone reports 0 below 4 kmh`() {
        listOf(2.5, 3.0).forEach { kmh ->
            (1..5).forEach { seed ->
                val ride = SlowClimbRideTest().also { it.random = Random(seed).asJavaRandom() }
                ride.ride(120, kmh = 18.0)
                val before = ride.totals
                ride.climb(kmh, silentBelowMps = 1.1)

                assertEquals(CLIMB_M, ride.totals.ascentM - before.ascentM, 8.0, "climb at $kmh km/h, seed $seed")
                val wayM = CLIMB_M / GRADE * 100
                assertEquals(
                    wayM,
                    ride.totals.distanceM - before.distanceM,
                    wayM * 0.15,
                    "way at $kmh km/h, seed $seed",
                )
            }
        }
    }

    @Test
    fun `a position that drifts away while the rider rests needs a climb to count`() {
        ride(120, kmh = 18.0)
        rest(60)
        val before = totals

        val states = (1..120).map {
            second++
            tick(0.0, offsetM = it * 0.8).status
        }

        assertTrue(states.all { it == RideStatus.AUTO_PAUSED }, "$states")
        assertEquals(before.distanceM, totals.distanceM, 0.5)
    }

    @Test
    fun `height that changes around a resting rider is no ride`() {
        ride(120, kmh = 18.0)
        rest(60)
        val before = totals

        val states = (1..120).map {
            second++
            altitudeM += 0.5
            wanderM = wanderM * 0.95 + random.nextGaussian() * 0.8
            tick(0.0, wanderM).status
        }

        assertTrue(states.all { it == RideStatus.AUTO_PAUSED }, "$states")
        assertEquals(before.distanceM, totals.distanceM, 0.5)
        assertEquals(before.ascentM, totals.ascentM, 2.0)
    }

    @Test
    fun `a stop halfway up a climb pauses as fast as on the flat`() {
        listOf(12.0 to 0.0, 12.0 to 8.0, 8.0 to 12.0).forEach { (kmh, gradePercent) ->
            (1..5).forEach { seed ->
                val ride = SlowClimbRideTest().also { it.random = Random(seed).asJavaRandom() }
                ride.ride(120, kmh = kmh, gradePercent = gradePercent)
                val before = ride.totals

                val states = ride.restWandering(30)

                val pausedAfterS = states.indexOf(RideStatus.AUTO_PAUSED) + 1
                assertTrue(pausedAfterS in 1..12, "paused after $pausedAfterS s at $gradePercent %, seed $seed")
                val movingS = ride.totals.movingS
                assertEquals(before.movingS.toDouble(), movingS.toDouble(), 5.0, "at $gradePercent %, seed $seed")
            }
        }
    }

    @Test
    fun `a barometer that falls silent on a climb says nothing about the rest after it`() {
        ride(120, kmh = 18.0)
        climb(kmh = 4.0)
        isBarometerSilent = true
        rest(60)
        val before = totals

        val states = (1..120).map {
            second++
            tick(0.0, offsetM = it * 0.8).status
        }

        assertTrue(states.all { it == RideStatus.AUTO_PAUSED }, "$states")
        assertEquals(before.distanceM, totals.distanceM, 0.5)
    }

    @Test
    fun `the barometer confirms a climb at which the phone reports a third of the speed`() {
        val kmh = 2.5
        ride(120, kmh = 18.0)
        val before = totals
        repeat((CLIMB_M / (kmh / 3.6 * GRADE / 100)).toInt()) {
            second++
            northM += kmh / 3.6
            altitudeM += kmh / 3.6 * GRADE / 100
            wanderM = wanderM * 0.95 + random.nextGaussian() * 0.8
            tick((kmh / 3.6 / 3 + random.nextGaussian() * 0.05).coerceAtLeast(0.0), wanderM)
        }

        val wayM = CLIMB_M / GRADE * 100
        assertEquals(CLIMB_M, totals.ascentM - before.ascentM, 8.0)
        assertEquals(wayM, totals.distanceM - before.distanceM, wayM * 0.15)
    }

    /** The seconds of standing decide at which second the receiver is found out. */
    @Test
    fun `a phone that always reports 0 loses nothing of the start`() {
        (0..11).forEach { standingS ->
            val ride = SlowClimbRideTest().also { it.recorder = it.newRecorder(isAutoPauseEnabled = false) }
            if (standingS > 0) ride.rest(standingS)
            repeat(60) {
                ride.second++
                ride.northM += 5.0
                ride.tick(0.0)
            }

            assertEquals(60 * 5.0, ride.totals.distanceM, 10.0, "after $standingS s of standing")
        }
    }

    /** 0.14.0 added 161 m here: now and then the phone reports a speed though it stands. */
    @Test
    fun `without auto pause half an hour of rest adds little with a strongly wandering GPS`() {
        val addedM = (1..10).map { seed ->
            val ride = SlowClimbRideTest().also {
                it.random = Random(seed).asJavaRandom()
                it.recorder = it.newRecorder(isAutoPauseEnabled = false)
            }
            ride.ride(120, kmh = 18.0)
            val before = ride.totals
            repeat(1_800) {
                ride.second++
                ride.wanderM = ride.wanderM * 0.97 + ride.random.nextGaussian() * 2.0
                ride.tick((ride.random.nextGaussian() * 0.35).coerceAtLeast(0.0), ride.wanderM)
            }
            ride.totals.distanceM - before.distanceM
        }

        assertTrue(addedM.all { it < 100.0 }, "$addedM")
    }

    @Test
    fun `a rest halfway up a climb loses nothing of it`() {
        ride(120, kmh = 18.0)
        val before = totals
        climb(kmh = 2.5)
        assertEquals(RideStatus.AUTO_PAUSED, rest(90).status)
        val movingS = totals.movingS
        climb(kmh = 2.5)

        assertEquals(2 * CLIMB_M, totals.ascentM - before.ascentM, 16.0)
        assertEquals(CLIMB_M / (2.5 / 3.6 * GRADE / 100), (totals.movingS - movingS).toDouble(), 20.0)
    }

    @Test
    fun `a stop after riding still pauses within seconds`() {
        ride(120, kmh = 18.0)

        assertEquals(RideStatus.AUTO_PAUSED, rest(10).status)
    }

    /** What a real phone did before the ride: 130 m away and back within 24 s, at up to 75 km/h. */
    @Test
    fun `a position that races off and comes back while resting is no ride`() {
        ride(120, kmh = 18.0)
        rest(60)
        val before = totals
        val away = (1..12).map { it * 11.0 } + (11 downTo 0).map { it * 11.0 }
        var previous = 0.0
        val states = away.map { offset ->
            second++
            val speed = kotlin.math.abs(offset - previous) * 1.4
            previous = offset
            tick(speed, offset).status
        }
        rest(20)

        assertTrue(states.all { it == RideStatus.AUTO_PAUSED }, "$states")
        assertEquals(before.distanceM, totals.distanceM, 0.5)
        assertEquals(before.maxSpeedMps, totals.maxSpeedMps, 0.01)
        assertEquals(before.movingS, totals.movingS)
    }

    @Test
    fun `a short jump of the position while resting is no ride`() {
        ride(120, kmh = 18.0)
        rest(60)
        val before = totals
        repeat(5) { round ->
            val offsetM = if (round % 2 == 0) 14.0 else 0.0
            (listOf(3.3, 2.3) + List(20) { 0.4 }).forEach { speedMps ->
                second++
                assertEquals(RideStatus.AUTO_PAUSED, tick(speedMps, offsetM).status)
            }
        }

        assertEquals(before.distanceM, totals.distanceM, 0.5)
    }

    @Test
    fun `a GPS that wakes up late gives back the whole way`() {
        ride(120, kmh = 18.0)
        rest(60)
        val before = totals
        // The phone says 0 for the first seconds and then jumps to the real speed.
        repeat(90) {
            second++
            northM += 9.0
            tick(if (it < 4) 0.0 else 9.0)
        }

        assertEquals(RideStatus.RECORDING, recorder.tick(nowMs + 1).live.status)
        assertEquals(86 * 9.0, totals.distanceM - before.distanceM, 30.0)
    }

    @Test
    fun `a stop after walking the bike adds nothing though the pause shows later`() {
        ride(120, kmh = 18.0)
        ride(60, kmh = 4.0)
        val before = totals

        val live = rest(60)

        assertEquals(RideStatus.AUTO_PAUSED, live.status)
        assertEquals(before.movingS.toDouble(), totals.movingS.toDouble(), 3.0)
        assertEquals(before.distanceM, totals.distanceM, 5.0)
    }

    private companion object {
        const val SEED = 7
        const val CLIMB_M = 100.0
        const val GRADE = 15.0
    }
}
