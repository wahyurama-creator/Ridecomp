package com.ridecomp.core.engine.efforts

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.RideTotals

/** Best effort limits (12-FEATURE-SPECS §8). */
public object BestEffortConfig {
    /**
     * Samples are written once a second while the timer runs (03-ARCHITECTURE §4.3), so a longer gap is a
     * pause: it counts as one sample interval, never as moving time. Unless the rider got further than one interval
     * allows: then the ride went on and only the records are missing.
     */
    public const val MAX_CONTINUOUS_GAP_S: Double = 5.0

    /** One sample interval (1 Hz recording). */
    public const val SAMPLE_INTERVAL_S: Double = 1.0

    /** A power effort with more of its time without a value (lost power meter) is unknown, not a record (D-363). */
    public const val MAX_MISSING_POWER_SHARE: Double = 0.05

    /** "Highest average speed" only counts rides at least this long. */
    public const val MIN_AVG_SPEED_DISTANCE_M: Double = 20_000.0
}

/** Group of a record (05-DATA-MODEL `best_efforts.type`). Stable strings: stored on users' phones. */
public enum class BestEffortType(public val storageValue: String) {
    DISTANCE("distance"),
    SPEED("speed"),
    POWER("power"),
    OTHER("other"),
}

/**
 * Every record RideComp keeps (12-FEATURE-SPECS §8). [storageKey] is stored: never rename. [target] is the
 * distance in meters or the duration in seconds of the window; 0 for whole-ride records.
 */
public enum class BestEffortKey(
    public val type: BestEffortType,
    public val storageKey: String,
    public val target: Double,
    /** False when a lower value wins (time over a distance). */
    public val isHigherBetter: Boolean,
) {
    FASTEST_1_KM(BestEffortType.DISTANCE, "distance_1000", 1_000.0, false),
    FASTEST_5_KM(BestEffortType.DISTANCE, "distance_5000", 5_000.0, false),
    FASTEST_10_KM(BestEffortType.DISTANCE, "distance_10000", 10_000.0, false),
    FASTEST_20_KM(BestEffortType.DISTANCE, "distance_20000", 20_000.0, false),
    FASTEST_40_KM(BestEffortType.DISTANCE, "distance_40000", 40_000.0, false),
    FASTEST_100_KM(BestEffortType.DISTANCE, "distance_100000", 100_000.0, false),
    SPEED_30_S(BestEffortType.SPEED, "speed_30", 30.0, true),
    SPEED_1_MIN(BestEffortType.SPEED, "speed_60", 60.0, true),
    SPEED_3_MIN(BestEffortType.SPEED, "speed_180", 180.0, true),
    SPEED_5_MIN(BestEffortType.SPEED, "speed_300", 300.0, true),
    SPEED_20_MIN(BestEffortType.SPEED, "speed_1200", 1_200.0, true),
    POWER_5_S(BestEffortType.POWER, "power_5", 5.0, true),
    POWER_30_S(BestEffortType.POWER, "power_30", 30.0, true),
    POWER_1_MIN(BestEffortType.POWER, "power_60", 60.0, true),
    POWER_3_MIN(BestEffortType.POWER, "power_180", 180.0, true),
    POWER_5_MIN(BestEffortType.POWER, "power_300", 300.0, true),
    POWER_20_MIN(BestEffortType.POWER, "power_1200", 1_200.0, true),
    POWER_60_MIN(BestEffortType.POWER, "power_3600", 3_600.0, true),
    LONGEST_RIDE(BestEffortType.OTHER, "longest_ride", 0.0, true),
    MOST_ASCENT(BestEffortType.OTHER, "most_ascent", 0.0, true),
    FASTEST_AVG_SPEED(BestEffortType.OTHER, "fastest_avg_speed", 0.0, true),
    ;

    /** True when [value] beats [best] (a tie is not a new record). */
    public fun isBetter(value: Double, best: Double?): Boolean = when {
        best == null -> true
        isHigherBetter -> value > best
        else -> value < best
    }

    public companion object {
        public fun fromStorage(key: String): BestEffortKey? = entries.firstOrNull { it.storageKey == key }
    }
}

/**
 * One effort of a ride. [value] is seconds for distances, m/s for speeds over a duration and the average
 * speed, watts for power, meters for the longest ride and the most ascent. [startMs]/[endMs] mark the window
 * (null for whole rides).
 */
public data class BestEffort(val key: BestEffortKey, val value: Double, val startMs: Long?, val endMs: Long?)

/**
 * Best efforts of one ride (12-FEATURE-SPECS §8): sliding windows (two pointers) over cumulative distance and
 * **moving** time, so pauses never count. Runs after the ride is saved, on the default dispatcher.
 */
public object BestEffortCalculator {
    public fun calculate(track: RideTrack, totals: RideTotals): List<BestEffort> {
        val moving = movingSeconds(track)
        val ridden = riddenMeters(track, moving)
        val keys = BestEffortKey.entries
        val distances = keys.filter { it.type == BestEffortType.DISTANCE }
            .mapNotNull { fastestDistance(track, moving, ridden, it) }
        val speeds = keys.filter { it.type == BestEffortType.SPEED }
            .mapNotNull { bestAverage(track, moving, moving, ridden, it) }
        val powers = if (track.hasPower) {
            val measured = measuredSeconds(track, moving)
            val energy = energy(track, measured)
            keys.filter { it.type == BestEffortType.POWER }
                .mapNotNull { bestAverage(track, moving, measured, energy, it) }
        } else {
            emptyList()
        }
        return distances + speeds + powers + wholeRide(totals)
    }

    /**
     * Moving seconds at each sample. A long gap is a pause or seconds the phone did not record. What was ridden in it
     * (the start after a stop, or all of it) took as long as at the ride's average speed: never faster, so a gap
     * makes no record, and a stop adds no time.
     */
    private fun movingSeconds(track: RideTrack): DoubleArray {
        val averageMps = averageSpeedMps(track)
        val moving = DoubleArray(track.size)
        for (i in 1 until track.size) {
            val gapS = track.gapS(i)
            val stepM = track.distanceM(i) - track.distanceM(i - 1)
            moving[i] = moving[i - 1] + when {
                gapS <= BestEffortConfig.MAX_CONTINUOUS_GAP_S -> gapS
                stepM <= averageMps * BestEffortConfig.SAMPLE_INTERVAL_S -> BestEffortConfig.SAMPLE_INTERVAL_S
                else -> (stepM / averageMps).coerceAtMost(gapS)
            }
        }
        return moving
    }

    /** Average speed over the seconds that were recorded, stops included. */
    private fun averageSpeedMps(track: RideTrack): Double {
        var seconds = 0.0
        var meters = 0.0
        for (i in 1 until track.size) {
            if (track.gapS(i) > BestEffortConfig.MAX_CONTINUOUS_GAP_S) continue
            seconds += track.gapS(i)
            meters += track.distanceM(i) - track.distanceM(i - 1)
        }
        return if (seconds > 0) meters / seconds else 0.0
    }

    /** Seconds between sample [i] and the one before. */
    private fun RideTrack.gapS(i: Int): Double = (timeMs(i) - timeMs(i - 1)).toDouble() / Units.MS_PER_SECOND

    /**
     * Meters ridden up to each sample. Without signal the distance stands still and then arrives at once: the seconds
     * in between share it, as in `ShareSplits`. At a real stop there is next to nothing to share.
     */
    private fun riddenMeters(track: RideTrack, moving: DoubleArray): DoubleArray {
        val ridden = DoubleArray(track.size) { track.distanceM(it) - track.distanceM(0) }
        var last = 0
        for (i in 1 until track.size) {
            if (ridden[i] <= ridden[last]) continue
            val speedMps = (ridden[i] - ridden[last]) / (moving[i] - moving[last])
            for (j in last + 1 until i) ridden[j] = ridden[last] + speedMps * (moving[j] - moving[last])
            last = i
        }
        return ridden
    }

    /** Shortest moving time over [key]'s distance; the window start is interpolated between samples. */
    private fun fastestDistance(
        track: RideTrack,
        moving: DoubleArray,
        ridden: DoubleArray,
        key: BestEffortKey,
    ): BestEffort? {
        val target = key.target
        var start = 0
        var best: BestEffort? = null
        for (end in 1 until track.size) {
            if (ridden[end] < target) continue
            while (start + 1 < end && ridden[end] - ridden[start + 1] >= target) start++
            val span = ridden[start + 1] - ridden[start]
            val fraction = if (span > 0) ((ridden[end] - target - ridden[start]) / span).coerceIn(0.0, 1.0) else 0.0
            val startMoving = moving[start] + fraction * (moving[start + 1] - moving[start])
            val seconds = moving[end] - startMoving
            if (seconds > 0 && key.isBetter(seconds, best?.value)) {
                best = BestEffort(key, seconds, track.timeMs(start), track.timeMs(end))
            }
        }
        return best
    }

    /**
     * [moving] without the seconds that have no power value: a lost power meter stands still like a pause (D-356).
     * After a long gap only the last second is known.
     */
    private fun measuredSeconds(track: RideTrack, moving: DoubleArray): DoubleArray {
        val measured = DoubleArray(track.size)
        for (i in 1 until track.size) {
            measured[i] = measured[i - 1] + when {
                track.powerW(i) == null -> 0.0
                track.gapS(i) > BestEffortConfig.MAX_CONTINUOUS_GAP_S -> BestEffortConfig.SAMPLE_INTERVAL_S
                else -> moving[i] - moving[i - 1]
            }
        }
        return measured
    }

    /** Energy in joules up to each sample, over the [measured] seconds. */
    private fun energy(track: RideTrack, measured: DoubleArray): DoubleArray {
        val energy = DoubleArray(track.size)
        for (i in 1 until track.size) {
            energy[i] = energy[i - 1] + (track.powerW(i) ?: 0) * (measured[i] - measured[i - 1])
        }
        return energy
    }

    /**
     * Highest average of a quantity over [key]'s duration in [measured] seconds: [sum] holds the quantity
     * accumulated up to each sample (joules for watts, meters for m/s). Nothing when the ride is shorter, the best
     * is 0 or too many of the [moving] seconds have no value.
     */
    private fun bestAverage(
        track: RideTrack,
        moving: DoubleArray,
        measured: DoubleArray,
        sum: DoubleArray,
        key: BestEffortKey,
    ): BestEffort? {
        var start = 0
        var best: BestEffort? = null
        for (end in 1 until track.size) {
            if (measured[end] < key.target) continue
            while (measured[end] - measured[start + 1] >= key.target) start++
            val seconds = measured[end] - measured[start]
            val missing = moving[end] - moving[start] - seconds
            val isKnown = missing <= key.target * BestEffortConfig.MAX_MISSING_POWER_SHARE
            val average = (sum[end] - sum[start]) / seconds
            if (isKnown && average > 0 && key.isBetter(average, best?.value)) {
                best = BestEffort(key, average, track.timeMs(start), track.timeMs(end))
            }
        }
        return best
    }

    /** Longest ride, most ascent and highest average speed (rides of at least 20 km). */
    private fun wholeRide(totals: RideTotals): List<BestEffort> = listOfNotNull(
        totals.distanceM.takeIf { it > 0 }?.let { BestEffort(BestEffortKey.LONGEST_RIDE, it, null, null) },
        totals.ascentM.takeIf { it > 0 }?.let { BestEffort(BestEffortKey.MOST_ASCENT, it, null, null) },
        totals.avgSpeedMps
            .takeIf { it > 0 && totals.distanceM >= BestEffortConfig.MIN_AVG_SPEED_DISTANCE_M }
            ?.let { BestEffort(BestEffortKey.FASTEST_AVG_SPEED, it, null, null) },
    )
}
