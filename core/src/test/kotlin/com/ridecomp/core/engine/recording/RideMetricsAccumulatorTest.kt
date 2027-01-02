package com.ridecomp.core.engine.recording

import com.ridecomp.core.model.LocationFix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RideMetricsAccumulatorTest {
    private fun fix(timeMs: Long, speedMps: Double, accuracyM: Double) = LocationFix(
        timeMs = timeMs,
        latDeg = 0.0,
        lonDeg = 0.0,
        altitudeM = null,
        accuracyM = accuracyM,
        speedMps = speedMps,
    )

    @Test
    fun `an accurate fix smooths speed faster than a marginal one`() {
        val accurate = RideMetricsAccumulator()
        val marginal = RideMetricsAccumulator()

        accurate.onFix(fix(0L, speedMps = 0.0, accuracyM = 3.0)) { CountingMode.COUNT }
        accurate.onFix(fix(1_000L, speedMps = 10.0, accuracyM = 3.0)) { CountingMode.COUNT }

        marginal.onFix(fix(0L, speedMps = 0.0, accuracyM = 29.0)) { CountingMode.COUNT }
        marginal.onFix(fix(1_000L, speedMps = 10.0, accuracyM = 29.0)) { CountingMode.COUNT }

        val accurateSpeed = requireNotNull(accurate.currentSpeedMps(1_000L))
        val marginalSpeed = requireNotNull(marginal.currentSpeedMps(1_000L))
        assertTrue(10.0 - accurateSpeed < 10.0 - marginalSpeed)
    }

    @Test
    fun `an impossible reported speed is replaced by the speed between the positions`() {
        listOf(Double.NaN, -1.0, 90.0, Double.POSITIVE_INFINITY).forEach { wrong ->
            val metrics = RideMetricsAccumulator()
            for (second in 0..20) {
                val fix = fix(second * 1_000L, speedMps = if (second == 10) wrong else 8.0, accuracyM = 3.0)
                metrics.onFix(fix.copy(latDeg = second * 8.0 / M_PER_DEG)) { CountingMode.COUNT }
            }

            assertEquals(8.0, metrics.maxSpeedMps, absoluteTolerance = 0.1, "$wrong")
        }
    }

    private companion object {
        const val M_PER_DEG = 111_195.0
    }
}
