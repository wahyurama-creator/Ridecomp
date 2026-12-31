package com.ridecomp.core.usecase

import com.ridecomp.core.config.Units
import com.ridecomp.core.model.RideSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Speed by kilometer and time by cadence for the charts of the ride detail (T27.5). */
class SplitUseCasesTest {
    /** Rides [legs] (meters at m/s) with one sample a second. */
    private fun ride(vararg legs: Pair<Int, Double>): List<RideSample> {
        val samples = mutableListOf(RideSample(0, distanceM = 0.0, speedMps = 0.0))
        legs.forEach { (meters, speed) ->
            repeat((meters / speed).toInt()) {
                val last = samples.last()
                samples += RideSample(last.timeMs + 1_000, distanceM = last.distanceM + speed, speedMps = speed)
            }
        }
        return samples
    }

    private fun splits(samples: List<RideSample>, unitM: Double = Units.METERS_PER_KM): SpeedSplits? =
        SplitCounter(samples.last().distanceM, unitM).apply { samples.forEach(::add) }.result()

    @Test
    fun `each kilometer has its own average and a short fast end is not the fastest`() {
        val splits = assertNotNull(splits(ride(3_000 to 5.0, 3_000 to 10.0, 500 to 12.5)))

        assertEquals(1.0, splits.step)
        assertEquals(listOf(5.0, 5.0, 5.0, 10.0, 10.0, 10.0, 12.5), splits.speedsMps)
        assertEquals(3, splits.fastest)
    }

    @Test
    fun `stops and pauses do not slow a kilometer down`() {
        val before = ride(5_500 to 5.0)
        val end = before.last()
        // 2 minutes standing with samples, then 5 minutes paused without any.
        val standing = (1..120).map { end.copy(timeMs = end.timeMs + it * 1_000, speedMps = 0.0) }
        val after = (1..100).map {
            end.copy(timeMs = end.timeMs + 420_000 + it * 1_000, distanceM = end.distanceM + it * 5.0)
        }

        assertEquals(List(6) { 5.0 }, splits(before + standing + after)?.speedsMps)
    }

    @Test
    fun `distance that jumps or goes back is not a speed`() {
        val start = ride(2_500 to 5.0)
        val end = start.last()
        val jumped = (1..500).map {
            end.copy(timeMs = end.timeMs + it * 1_000, distanceM = end.distanceM + 500 + (it - 1) * 5.0)
        }
        val back = jumped.last().let { it.copy(timeMs = it.timeMs + 1_000, distanceM = it.distanceM - 20) }
        val after = back.copy(timeMs = back.timeMs + 1_000, distanceM = back.distanceM + 5)

        assertEquals(setOf<Double?>(5.0), splits(start + jumped + back + after)?.speedsMps?.toSet())
    }

    @Test
    fun `the bars get longer with the ride, and follow miles`() {
        assertEquals(0.2, splits(ride(1_000 to 5.0))?.step)
        val long = assertNotNull(splits(ride(120_000 to 10.0)))
        assertEquals(5.0 to 24, long.step to long.speedsMps.size)
        assertEquals(
            1.0 to 7,
            splits(ride(10_000 to 10.0), Units.METERS_PER_MILE)?.let {
                it.step to it.speedsMps.size
            },
        )
    }

    @Test
    fun `a kilometer without movement stays empty, and no movement at all gives nothing`() {
        val samples = ride(6_000 to 10.0).filterNot { it.distanceM > 2_000 && it.distanceM < 3_000 }
        assertEquals(listOf(10.0, 10.0, null, 10.0, 10.0, 10.0), splits(samples)?.speedsMps)
        assertNull(splits(listOf(RideSample(0, distanceM = 0.0), RideSample(1_000, distanceM = 0.0))))
    }

    @Test
    fun `cadence time leaves out coasting`() {
        val rpm = List(5) { 0 } + List(3) { 49 } + List(4) { 50 } + List(9) { 89 } + List(2) { 130 }
        val counter = CadenceCounter()
        rpm.forEachIndexed { index, value -> counter.add(RideSample(index * 1_000L, cadenceRpm = value), seconds = 1) }

        assertEquals(listOf(3L, 4L, 0L, 0L, 9L, 0L, 2L), counter.result().map { it.seconds })
        assertEquals(listOf(1 to 49, 50 to 59), counter.result().take(2).map { it.low to it.high })
        assertEquals(emptyList(), CadenceCounter().apply { add(RideSample(0, cadenceRpm = 0), seconds = 1) }.result())
    }
}
