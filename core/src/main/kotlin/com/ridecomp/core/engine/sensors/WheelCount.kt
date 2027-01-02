package com.ridecomp.core.engine.sensors

import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.model.LocationFix
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How far the wheel turned from [sinceMs] to [atMs], by its own count of revolutions: also right after lost packets
 * (T38.5). The count starts anew when the sensor connects again or restarts.
 */
public data class WheelCount(val address: String?, val sinceMs: Long, val atMs: Long, val distanceM: Double) {
    public fun continues(earlier: WheelCount): Boolean = address == earlier.address && sinceMs == earlier.sinceMs
}

/** Adds up the revolutions of one wheel sensor. */
internal class WheelCounter(private val circumferenceM: Double) {
    private var revolutions = 0L
    var count: WheelCount? = null
        private set

    fun add(address: String?, data: RevolutionData, atMs: Long) {
        val last = count
        val addedM = (data.revolutions - revolutions).mod(1L shl RevolutionCalculator.WHEEL_BITS) * circumferenceM
        revolutions = data.revolutions
        count = if (last == null || addedM > last.reachM(atMs)) {
            WheelCount(address, sinceMs = atMs, atMs = atMs, distanceM = 0.0)
        } else {
            last.copy(atMs = atMs, distanceM = last.distanceM + addedM)
        }
    }

    /** Farther than this nobody rides until [atMs]: the count went back or restarted. */
    private fun WheelCount.reachM(atMs: Long): Double =
        SensorLimits.MAX_WHEEL_SPEED_MPS * (atMs - this.atMs + PACKET_JITTER_MS) / Units.MS_PER_SECOND

    fun reset() {
        count = null
    }

    private companion object {
        /** Two packets can arrive this much closer together than they were sent. */
        const val PACKET_JITTER_MS = 1_000L
    }
}

/**
 * Measures the wheel with GPS (T38.5): on straight stretches the way between two positions is what the wheel must have
 * rolled. One stretch is off by some meters, many of them together are not. [circumferenceMm] is the size the
 * [WheelCount]s were made with.
 */
public class WheelSizeCheck(private val circumferenceMm: Int) {
    private class Point(val fix: LocationFix, val count: WheelCount)

    /** From the start of the running stretch; bounded by [MAX_STRETCH_FACTOR]. */
    private val stretch = mutableListOf<Point>()
    private var gpsM = 0.0
    private var wheelM = 0.0

    /** The size GPS measured, once there is enough to go by and it clearly differs; else null. */
    public val suggestedMm: Int?
        get() {
            if (gpsM < MIN_TOTAL_M) return null
            val ratio = gpsM / wheelM
            val measuredMm = (circumferenceMm * ratio).roundToInt()
            val isPossible = measuredMm in ProfileDefaults.MIN_WHEEL_MM..ProfileDefaults.MAX_WHEEL_MM
            return measuredMm.takeIf { isPossible && abs(ratio - 1) >= MIN_DIFFERENCE }
        }

    /** A new position with the [count] of that moment; null without a wheel sensor. */
    public fun add(fix: LocationFix, count: WheelCount?) {
        val isUsable = count != null && (fix.accuracyM ?: Double.MAX_VALUE) <= MAX_ACCURACY_M
        val start = stretch.firstOrNull()
        if (!isUsable || (start != null && !count.continues(start.count))) stretch.clear()
        if (!isUsable) return
        stretch += Point(fix, count)
        closeStretch()
    }

    private fun closeStretch() {
        val start = stretch.first()
        val end = stretch.last()
        val straightM = metersBetween(start.fix, end.fix)
        val rolledM = end.count.distanceM - start.count.distanceM
        val isLong = straightM >= STRETCH_M
        if (!isLong && rolledM <= STRETCH_M * MAX_STRETCH_FACTOR && stretch.size <= MAX_POINTS) return
        if (isLong && stretch.all { it.fix.offLineM(start.fix, end.fix, straightM) <= MAX_BEND_M }) {
            gpsM += straightM
            wheelM += rolledM
        }
        // The next one starts here, so an error at this end takes from one what it gives to the other.
        stretch.clear()
        stretch += end
    }

    private fun metersBetween(a: LocationFix, b: LocationFix) =
        GeoMath.distanceM(a.latDeg, a.lonDeg, b.latDeg, b.lonDeg)

    /** Distance from the line [from]–[to], [lengthM] long (triangle area by its three sides). */
    private fun LocationFix.offLineM(from: LocationFix, to: LocationFix, lengthM: Double): Double {
        val a = metersBetween(from, this)
        val b = metersBetween(this, to)
        val along = (a * a - b * b + lengthM * lengthM) / (2 * lengthM)
        return sqrt((a * a - along * along).coerceAtLeast(0.0))
    }

    private companion object {
        const val STRETCH_M = 250.0

        /** The wheel may be set up to a third too big; beyond that the road was no straight one. */
        const val MAX_STRETCH_FACTOR = 1.6

        /** Standing at a red light adds positions without distance. */
        const val MAX_POINTS = 300
        const val MAX_BEND_M = 8.0
        const val MAX_ACCURACY_M = 10.0
        const val MIN_TOTAL_M = 5_000.0

        /** A smaller difference is within what the pressure in the tyre and the GPS do. */
        const val MIN_DIFFERENCE = 0.01
    }
}
