package com.ridecomp.core.engine.geo

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.model.LocationFix
import kotlin.math.abs
import kotlin.math.max

/**
 * Tells by the position alone that the rider moves: over [windowMs] it went at least [minMoveM] away, and did so in
 * both halves of that time. A position that wanders, jumps or spikes around a standing rider does not.
 *
 * Stateful, holds only the fixes of that window. Confine to one coroutine (CONC-01).
 */
internal class SteadyMove(private val windowMs: Long, private val minMoveM: Double) {
    private val fixes = ArrayDeque<LocationFix>()

    /** The oldest fix of the window: where the movement began. */
    val start: LocationFix? get() = fixes.firstOrNull()

    fun add(fix: LocationFix): Unit = fixes.addLast(fix)

    fun clear(): Unit = fixes.clear()

    /** Whether the rider moved up to [fix], which is not added yet. */
    fun isMoving(fix: LocationFix): Boolean {
        dropOld(fix.timeMs)
        val halfwayMs = fix.timeMs - windowMs / 2
        val first = fixes.firstOrNull()?.takeIf { fix.timeMs - it.timeMs >= windowMs }
        val middle = fixes.minByOrNull { abs(it.timeMs - halfwayMs) }
        val clearM = max(minMoveM, GpsConfig.ZERO_SPEED_ACCURACY_FACTOR * (fix.accuracyM ?: 0.0))
        return first != null &&
            middle != null &&
            first.distanceToM(fix) >= clearM &&
            first.distanceToM(middle) >= clearM / 2 &&
            middle.distanceToM(fix) >= clearM / 2
    }

    /** Mean reported speed in the window; null when the receiver reports none. */
    fun averageSpeedMps(): Double? = fixes.mapNotNull { it.speedMps }.takeIf { it.isNotEmpty() }?.average()

    /** Keeps one fix from before the window; after a long time without GPS nothing says how the rider got here. */
    private fun dropOld(nowMs: Long) {
        val lastMs = fixes.lastOrNull()?.timeMs ?: return
        if (nowMs - lastMs > GpsConfig.ZERO_SPEED_WINDOW_MS) fixes.clear()
        while (fixes.size > 1 && nowMs - fixes[1].timeMs >= windowMs) fixes.removeFirst()
    }
}

internal fun LocationFix.distanceToM(other: LocationFix): Double =
    GeoMath.distanceM(latDeg, lonDeg, other.latDeg, other.lonDeg)
