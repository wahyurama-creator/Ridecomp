package com.ridecomp.core.usecase

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.model.RideSample

/** The charts of the ride detail that count over the whole ride (T27.5, D-256). */
public object SplitConfig {
    /** Bar length (km or mi) by ride length: about 30 bars at most, so each stays wide enough to touch. */
    internal val STEP_UP_TO: List<Pair<Double, Double>> =
        listOf(2.0 to 0.2, 5.0 to 0.5, 30.0 to 1.0, 60.0 to 2.0, 150.0 to 5.0, 300.0 to 10.0, 600.0 to 20.0)
    internal const val LONGEST_STEP: Double = 50.0

    /** A longer pause between two samples (a stop, a lost signal) counts neither as time nor as distance. */
    internal const val MAX_INTERVAL_MS: Long = 10_000

    /** Lowest cadence of each range; the first one holds everything slower, coasting (0) is left out. */
    internal val CADENCE_STARTS: List<Int> = listOf(1, 50, 60, 70, 80, 90, 100)
}

/**
 * Average speed while moving over each [step] kilometers or miles of a ride; null where there was no movement
 * to measure. [fastest] = index of the fastest one, the last only when it is a full one.
 */
public data class SpeedSplits(val step: Double, val speedsMps: List<Double?>, val fastest: Int?)

/** Adds up a ride's samples into [SpeedSplits]; [unitM] = meters in a kilometer or mile. */
internal class SplitCounter(private val distanceM: Double, private val unitM: Double) {
    private val step = (distanceM / unitM).let { length ->
        SplitConfig.STEP_UP_TO.firstOrNull { length <= it.first }?.second ?: SplitConfig.LONGEST_STEP
    }
    private val stepM = step * unitM
    private val fullSplits = (distanceM / stepM).toInt()
    private val meters = DoubleArray(fullSplits + 1)
    private val millis = LongArray(fullSplits + 1)
    private var last: RideSample? = null

    fun add(sample: RideSample) {
        val from = last
        last = sample
        if (from == null || (sample.speedMps ?: 0.0) <= 0.0) return
        val interval = sample.timeMs - from.timeMs
        val meter = sample.distanceM - from.distanceM
        // Distance caught up at once after a lost signal is not a speed.
        val isMeasured = interval in 1..SplitConfig.MAX_INTERVAL_MS &&
            meter * MS_PER_S / interval in 0.0..GpsConfig.MAX_PLAUSIBLE_SPEED_MPS
        if (!isMeasured) return
        val index = (from.distanceM / stepM).toInt().coerceIn(meters.indices)
        meters[index] += meter
        millis[index] += interval
    }

    /** Null when nothing moved. */
    fun result(): SpeedSplits? {
        val speeds = meters.indices.map { index ->
            (meters[index] * MS_PER_S / millis[index]).takeIf { millis[index] > 0 && it > 0 }
        }.let { all -> if (distanceM > fullSplits * stepM) all else all.dropLast(1) }
        val fastest = speeds.indices.filter { speeds[it] != null }
            .let { known -> known.filter { it < fullSplits }.ifEmpty { known } }
            .maxByOrNull { speeds[it] ?: 0.0 }
        return fastest?.let { SpeedSplits(step, speeds, it) }
    }

    private companion object {
        const val MS_PER_S = 1_000
    }
}

/** Seconds pedaled in each cadence range (one sample a second, as [ZoneCounter]). */
internal class CadenceCounter {
    private val seconds = LongArray(SplitConfig.CADENCE_STARTS.size)

    fun add(sample: RideSample, seconds: Long) {
        val index = SplitConfig.CADENCE_STARTS.indexOfLast { (sample.cadenceRpm ?: 0) >= it }
        if (index >= 0) this.seconds[index] += seconds
    }

    /** Empty when the rider never pedaled with a cadence sensor. */
    fun result(): List<ZoneTimeSlice> = SplitConfig.CADENCE_STARTS.mapIndexed { index, low ->
        val high = SplitConfig.CADENCE_STARTS.getOrNull(index + 1)?.minus(1)
        ZoneTimeSlice(zone = index + 1, low = low, high = high, seconds = seconds[index])
    }.takeIf { slices -> slices.any { it.seconds > 0 } }.orEmpty()
}
