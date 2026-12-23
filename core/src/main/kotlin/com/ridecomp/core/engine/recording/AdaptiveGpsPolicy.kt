package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.AdaptiveGpsConfig

/**
 * Slows the GPS down in steps when the battery would not last a long ride (12-FEATURE-SPECS §3.1, T28.0). The rider
 * says how long the ride is planned to take; without that this never does anything.
 *
 * - The use of battery is measured on this ride, between two moments the level drops: the level is a whole percent,
 *   so only then is it known exactly.
 * - One step at a time, then the use is measured anew, because the step changes it.
 * - Charging returns to the normal rate at once.
 */
public class AdaptiveGpsPolicy(targetHours: Int?, isFollowingRoute: Boolean = false) {
    private val intervalsMs = AdaptiveGpsConfig.INTERVALS_MS
        .filter { !isFollowingRoute || it <= AdaptiveGpsConfig.ROUTE_MAX_INTERVAL_MS }
    private val targetMs: Long? = targetHours?.let { it * AdaptiveGpsConfig.MS_PER_HOUR }
    private val drops = ArrayDeque<Drop>()
    private var lastPercent: Int? = null
    private var step = 0

    /** GPS interval to use while riding. */
    public val intervalMs: Long get() = intervalsMs[step]

    /** The moment the level reached [percent]. */
    private class Drop(val percent: Int, val timeMs: Long)

    /**
     * New battery reading, [elapsedMs] into the ride. A long break ([isOnBreak]) uses little battery, so it is left out
     * of the measurement. Returns true when [intervalMs] changed.
     */
    public fun update(status: BatteryStatus, elapsedMs: Long, nowMs: Long, isOnBreak: Boolean = false): Boolean {
        val target = targetMs ?: return false
        val previous = lastPercent
        lastPercent = status.percent
        val next = when {
            status.isCharging -> 0.also { drops.clear() }
            isOnBreak -> step.also { drops.clear() }
            // The gauge corrected itself upwards: what was measured before no longer fits.
            previous != null && status.percent > previous -> step.also { drops.clear() }
            previous == null || status.percent == previous -> step
            else -> onDrop(Drop(status.percent, nowMs), target - elapsedMs)
        }
        val isChanged = next != step
        step = next
        return isChanged
    }

    /** The step to use after the level dropped, with [plannedMs] of the ride left. */
    private fun onDrop(drop: Drop, plannedMs: Long): Int {
        drops.addLast(drop)
        // Keeps the newest drop that is old enough, so a slow battery is still measured over a full window.
        while (drops.size > 2 && drop.timeMs - drops[1].timeMs >= AdaptiveGpsConfig.MAX_MEASURE_MS) drops.removeFirst()
        val first = drops.first()
        val measuredMs = drop.timeMs - first.timeMs
        if (measuredMs < AdaptiveGpsConfig.MIN_MEASURE_MS) return step
        val leftPercent = (drop.percent - AdaptiveGpsConfig.RESERVE_PERCENT).coerceAtLeast(0)
        val lifeMs = measuredMs.toDouble() * leftPercent / (first.percent - drop.percent)
        val ratio = lifeMs / plannedMs.coerceAtLeast(AdaptiveGpsConfig.MIN_REMAINING_MS)
        val next = when {
            ratio < AdaptiveGpsConfig.SLOWER_BELOW -> step + 1
            ratio > AdaptiveGpsConfig.FASTER_ABOVE -> step - 1
            else -> step
        }.coerceIn(intervalsMs.indices)
        if (next != step) {
            drops.clear()
            drops.addLast(drop)
        }
        return next
    }
}
