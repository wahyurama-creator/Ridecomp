package com.ridecomp.core.engine.recording

import com.ridecomp.core.model.RideSample
import kotlin.test.Test
import kotlin.test.assertEquals

/** Seconds between two fixes of a slow GPS (T28.0). */
class SampleSpreaderTest {
    private val spreader = SampleSpreader()

    private fun sample(second: Int, distanceM: Double, latDeg: Double? = distanceM) =
        RideSample(timeMs = second * 1_000L, latDeg = latDeg, lonDeg = 110.0, distanceM = distanceM)

    @Test
    fun `the way between two fixes is spread over the seconds`() {
        assertEquals(1, spreader.add(sample(0, 0.0), isHeld = false).size)
        (1..4).forEach { assertEquals(emptyList(), spreader.add(sample(it, 0.0), isHeld = true)) }

        val ready = spreader.add(sample(5, 50.0), isHeld = false)

        assertEquals(listOf(10.0, 20.0, 30.0, 40.0, 50.0), ready.map { it.distanceM })
        assertEquals(listOf(10.0, 20.0, 30.0, 40.0, 50.0), ready.map { it.latDeg })
        assertEquals(listOf(1_000L, 2_000L, 3_000L, 4_000L, 5_000L), ready.map { it.timeMs })
    }

    @Test
    fun `the distance of a wheel sensor stays as it was measured`() {
        spreader.add(sample(0, 0.0), isHeld = false)
        // Standing for a second, then rolling.
        spreader.add(sample(1, 0.0), isHeld = true)
        spreader.add(sample(2, 3.0, latDeg = 0.0), isHeld = true)

        val ready = spreader.add(sample(3, 9.0), isHeld = false)

        assertEquals(listOf(0.0, 3.0, 9.0), ready.map { it.distanceM })
        assertEquals(listOf<Double?>(3.0, 6.0, 9.0), ready.map { it.latDeg })
    }

    @Test
    fun `a missed fix is bridged, a lost signal is not`() {
        spreader.add(sample(0, 0.0), isHeld = false)
        (1..9).forEach { spreader.add(sample(it, 0.0, latDeg = if (it < 8) 0.0 else null), isHeld = true) }
        val bridged = spreader.add(sample(10, 100.0), isHeld = false)
        assertEquals((1..10).map { it * 10.0 }, bridged.map { it.distanceM })
        assertEquals((1..10).map { it * 10.0 }, bridged.map { it.latDeg })

        val lost = (11..21).flatMap { spreader.add(sample(it, 100.0, latDeg = null), isHeld = true) }
        assertEquals(List(11) { 100.0 }, lost.map { it.distanceM })
        // From then on nothing waits until the signal is back.
        assertEquals(1, spreader.add(sample(22, 100.0, latDeg = null), isHeld = true).size)
        assertEquals(1, spreader.add(sample(23, 300.0), isHeld = false).size)
        assertEquals(0, spreader.add(sample(24, 300.0), isHeld = true).size)
    }

    @Test
    fun `a pause stores the waiting seconds as they are`() {
        spreader.add(sample(0, 7.0), isHeld = false)
        spreader.add(sample(1, 7.0), isHeld = true)
        assertEquals(listOf(7.0), spreader.release().map { it.distanceM })

        // After the pause the first waiting second is the start, not the one from before it.
        (100..101).forEach { spreader.add(sample(it, 7.0), isHeld = true) }
        assertEquals(listOf(7.0, 12.0, 17.0), spreader.add(sample(102, 17.0), isHeld = false).map { it.distanceM })
    }
}
