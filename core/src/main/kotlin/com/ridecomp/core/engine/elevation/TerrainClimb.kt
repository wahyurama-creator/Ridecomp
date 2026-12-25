package com.ridecomp.core.engine.elevation

import com.ridecomp.core.config.TerrainConfig
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.track.RideTrack

/** Height of the terrain at a position in meters, null where it is unknown. */
public fun interface TerrainHeights {
    public fun heightM(latDeg: Double, lonDeg: Double): Double?
}

/** Total climb and descent of a ride along the terrain (T27.3). */
public data class TerrainClimb(val ascentM: Double, val descentM: Double) {
    public companion object {
        /** Null when any position has no known height, or there is none: a part of a ride would mislead. */
        public fun of(track: RideTrack, heights: TerrainHeights): TerrainClimb? {
            val walk = TerrainWalk(track.size, heights)
            var index = 0
            while (index < track.size && walk.isKnown) {
                if (track.hasPosition(index)) walk.goTo(track.latDeg(index), track.lonDeg(index))
                index++
            }
            return walk.finish()
        }
    }
}

/** Follows the positions of a ride over the terrain. */
private class TerrainWalk(capacity: Int, private val heights: TerrainHeights) {
    /** False once a position had no known height. */
    var isKnown = true
        private set
    private val counter = ClimbCounter()
    private val stretch = Stretch(capacity)
    private var hasPosition = false
    private var lastLatDeg = 0.0
    private var lastLonDeg = 0.0

    fun goTo(latDeg: Double, lonDeg: Double) {
        val stepM = if (hasPosition) GeoMath.distanceM(lastLatDeg, lastLonDeg, latDeg, lonDeg) else 0.0
        if (hasPosition && stepM < TerrainConfig.MIN_STEP_M) return
        val heightM = heights.heightM(latDeg, lonDeg)
        if (heightM == null) {
            isKnown = false
            return
        }
        if (stepM > TerrainConfig.MAX_GAP_M) {
            stretch.countInto(counter)
            stretch.clear()
        }
        stretch.add(stepM, heightM)
        hasPosition = true
        lastLatDeg = latDeg
        lastLonDeg = lonDeg
    }

    fun finish(): TerrainClimb? {
        if (!isKnown || !hasPosition) return null
        stretch.countInto(counter)
        return TerrainClimb(counter.ascentM, counter.descentM)
    }
}

/** Heights along a way without gaps, by distance. */
private class Stretch(capacity: Int) {
    private val distancesM = DoubleArray(capacity)
    private val heightsM = DoubleArray(capacity)
    private var size = 0

    fun clear() {
        size = 0
    }

    fun add(stepM: Double, heightM: Double) {
        distancesM[size] = if (size == 0) 0.0 else distancesM[size - 1] + stepM
        heightsM[size] = heightM
        size++
    }

    /** Counts the heights averaged over [TerrainConfig.SMOOTHING_M] around each position. */
    fun countInto(counter: ClimbCounter) {
        counter.startStretch()
        var from = 0
        var until = 0
        var sumM = 0.0
        for (index in 0 until size) {
            while (until < size && distancesM[until] - distancesM[index] <= TerrainConfig.SMOOTHING_M / 2) {
                sumM += heightsM[until++]
            }
            while (distancesM[index] - distancesM[from] > TerrainConfig.SMOOTHING_M / 2) sumM -= heightsM[from++]
            counter.add(sumM / (until - from))
        }
    }
}

/** Adds up climbs and descents of at least [TerrainConfig.HYSTERESIS_M], from turning point to turning point. */
internal class ClimbCounter {
    var ascentM = 0.0
        private set
    var descentM = 0.0
        private set
    private var lowM = Double.NaN
    private var highM = Double.NaN
    private var direction = 0

    fun startStretch() {
        lowM = Double.NaN
        highM = Double.NaN
        direction = 0
    }

    fun add(heightM: Double) {
        if (lowM.isNaN()) {
            lowM = heightM
            highM = heightM
        }
        if (direction > 0 && heightM > highM) ascentM += heightM - highM
        if (direction < 0 && heightM < lowM) descentM += lowM - heightM
        when {
            direction <= 0 && heightM - lowM >= TerrainConfig.HYSTERESIS_M -> {
                ascentM += heightM - lowM
                highM = heightM
                direction = 1
            }
            direction >= 0 && highM - heightM >= TerrainConfig.HYSTERESIS_M -> {
                descentM += highM - heightM
                lowM = heightM
                direction = -1
            }
        }
        lowM = minOf(lowM, heightM)
        highM = maxOf(highM, heightM)
    }
}
