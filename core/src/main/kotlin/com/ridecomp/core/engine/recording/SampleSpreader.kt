package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.AdaptiveGpsConfig
import com.ridecomp.core.model.RideSample

/**
 * Spreads the way between two fixes of a slow GPS over the seconds in between (T28.0). Each second is stored, but
 * position and distance only change with a fix. Stored like that a ride would stand still for seconds and then jump:
 * false records for the fastest kilometer and a GPX track with impossible speeds.
 *
 * The seconds without a fix wait here for the next one. With the normal rate nothing ever waits.
 */
public class SampleSpreader {
    private val held = mutableListOf<RideSample>()
    private var last: RideSample? = null

    /** No fix for too long: records are stored at once again until the next one. */
    private var isSignalLost = false

    /** Adds the record of a second; [isHeld] when it repeats the last fix. Returns the records ready to store. */
    public fun add(sample: RideSample, isHeld: Boolean): List<RideSample> {
        isSignalLost = isHeld && (isSignalLost || held.size >= AdaptiveGpsConfig.MAX_HELD_SAMPLES)
        if (isHeld && !isSignalLost) {
            held += sample
            return emptyList()
        }
        val from = last ?: held.firstOrNull()
        // With a wheel sensor the distance is known every second; only the position waits.
        val isDistanceHeld = held.all { it.distanceM == from?.distanceM }
        val ready = if (isHeld || from == null) {
            held.toList()
        } else {
            held.map { it.between(from, sample, isDistanceHeld) }
        }
        held.clear()
        last = sample
        return ready + sample
    }

    /** The waiting records as they are: the ride paused or ended, so no fix will tell more. */
    public fun release(): List<RideSample> = held.toList().also {
        held.clear()
        last = null
        isSignalLost = false
    }

    private fun RideSample.between(from: RideSample, to: RideSample, isDistanceHeld: Boolean): RideSample {
        val fraction = (timeMs - from.timeMs).toDouble() / (to.timeMs - from.timeMs)
        return copy(
            latDeg = between(from.latDeg, to.latDeg, fraction) ?: latDeg,
            lonDeg = between(from.lonDeg, to.lonDeg, fraction) ?: lonDeg,
            distanceM = if (isDistanceHeld) {
                from.distanceM + (to.distanceM - from.distanceM) * fraction
            } else {
                distanceM
            },
        )
    }

    private fun between(from: Double?, to: Double?, fraction: Double): Double? =
        if (from != null && to != null) from + (to - from) * fraction else null
}
