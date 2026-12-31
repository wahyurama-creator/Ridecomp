package com.ridecomp.core.engine.sensors

import com.ridecomp.core.model.LocationFix
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The wheel size measured with GPS on straight roads (T38.5). */
class WheelSizeCheckTest {
    private val random = Random(38)
    private var eastNoiseM = 0.0
    private var northNoiseM = 0.0

    /** GPS error that wanders like a real one: [NOISE_M] wide, over some 20 s. */
    private fun wander(value: Double) = value * KEPT + random.nextGaussian() * NOISE_M * sqrt(1 - KEPT * KEPT)

    /**
     * Rides [seconds] at 8 m/s along [position] (meters east and north after some meters) on a wheel of [realMm],
     * while the app thinks it is [SET_MM].
     */
    private fun ride(
        realMm: Int,
        seconds: Int,
        accuracyM: Double = 5.0,
        restartEveryS: Int = Int.MAX_VALUE,
        position: (Double) -> Pair<Double, Double>,
    ): Int? {
        val check = WheelSizeCheck(SET_MM)
        for (second in 0 until seconds) {
            val riddenM = second * 8.0
            val (east, north) = position(riddenM)
            eastNoiseM = wander(eastNoiseM)
            northNoiseM = wander(northNoiseM)
            val fix = LocationFix(
                timeMs = second * 1_000L,
                latDeg = (north + northNoiseM) / M_PER_DEG,
                lonDeg = (east + eastNoiseM) / M_PER_DEG,
                altitudeM = null,
                accuracyM = accuracyM,
                speedMps = 8.0,
            )
            val run = second / restartEveryS
            val sinceS = run * restartEveryS.toLong()
            // The wheel reports whole turns, counted with the size the app was given.
            val turns = ((riddenM - sinceS * 8.0) * 1_000 / realMm).toInt()
            check.add(fix, WheelCount("W", sinceS * 1_000, second * 1_000L, turns * SET_MM / 1_000.0))
        }
        return check.suggestedMm
    }

    private val straight = { meters: Double -> meters * 0.6 to meters * 0.8 }

    @Test
    fun `a wrong wheel size is found on a straight road`() {
        for (realMm in listOf(1_515, 2_050, 2_131, 2_273)) {
            val found = assertNotNull(ride(realMm, seconds = 1_500, position = straight), "$realMm")
            assertEquals(realMm.toDouble(), found.toDouble(), absoluteTolerance = realMm * 0.004, "$realMm")
        }
    }

    @Test
    fun `a right wheel size is left alone, also a slightly wrong one`() {
        repeat(20) {
            assertNull(ride(SET_MM, seconds = 1_500, position = straight))
            assertNull(ride(SET_MM + 8, seconds = 1_500, position = straight))
        }
    }

    @Test
    fun `a short ride and a poor GPS say nothing`() {
        assertNull(ride(2_273, seconds = 400, position = straight))
        assertNull(ride(2_273, seconds = 1_500, accuracyM = 25.0, position = straight))
    }

    @Test
    fun `bends do not make the wheel look bigger`() {
        // Round and round a circle of 60 m, then a road that swings 40 m to each side.
        assertNull(ride(SET_MM, seconds = 3_000) { 60 * cos(it / 60) to 60 * sin(it / 60) })
        assertNull(ride(SET_MM, seconds = 3_000) { 40 * sin(2 * PI * it / 400) to it * 0.95 })
    }

    @Test
    fun `a sensor that keeps connecting again measures only what it saw whole`() {
        assertNull(ride(2_273, seconds = 1_500, restartEveryS = 20, position = straight))
        assertNotNull(ride(2_273, seconds = 3_000, restartEveryS = 120, position = straight))
    }

    private companion object {
        const val SET_MM = 2_105
        const val NOISE_M = 3.0
        const val KEPT = 0.95
        const val M_PER_DEG = 111_195.0
    }
}
