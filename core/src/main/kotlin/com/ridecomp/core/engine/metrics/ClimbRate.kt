package com.ridecomp.core.engine.metrics

import com.ridecomp.core.config.ElevationConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.util.RingBuffer

/**
 * The grade for POWER EST: how fast the barometer rises over the last [ElevationConfig.CLIMB_RATE_WINDOW_MS],
 * against the speed (T38.3b). The grade on the screen is calmer but comes 7 to 10 s late, so the power of a hill
 * was counted at the speed after it. Absolute height does not matter here. Bounded (MEM-05).
 */
public class ClimbRate {
    private class Reading(val timeMs: Long, val altitudeM: Double)

    private val readings = RingBuffer<Reading>(ElevationConfig.CLIMB_RATE_BUFFER_SIZE)

    /** A new barometer height; some phones report far more often than asked. */
    public fun add(altitudeM: Double, timeMs: Long) {
        val sinceLastMs = readings.newestOrNull()?.let { timeMs - it.timeMs } ?: Long.MAX_VALUE
        // The clock was set back.
        if (sinceLastMs < 0) readings.clear()
        if (sinceLastMs in 0 until ElevationConfig.CLIMB_RATE_STEP_MS) return
        readings.add(Reading(timeMs, altitudeM))
    }

    /** Null without a barometer, without enough fresh readings and when standing. */
    public fun gradePercent(nowMs: Long, speedMps: Double?): Double? {
        val recent = readings.toList().filter { nowMs - it.timeMs < ElevationConfig.CLIMB_RATE_WINDOW_MS }
        if (speedMps == null || speedMps <= 0.0 || recent.size < ElevationConfig.CLIMB_RATE_MIN_READINGS) return null
        val limit = ElevationConfig.GRADE_LIMIT_PERCENT
        return (slopeMps(recent) / speedMps * Units.PERCENT).coerceIn(-limit, limit)
    }

    /** Least squares: every reading counts, so noise weighs less than between the first and the last one. */
    private fun slopeMps(recent: List<Reading>): Double {
        val firstMs = recent.first().timeMs
        val times = recent.map { (it.timeMs - firstMs).toDouble() / Units.MS_PER_SECOND }
        val meanTime = times.average()
        val meanM = recent.sumOf { it.altitudeM } / recent.size
        val spread = times.sumOf { (it - meanTime) * (it - meanTime) }
        return recent.indices.sumOf { (times[it] - meanTime) * (recent[it].altitudeM - meanM) } / spread
    }
}
