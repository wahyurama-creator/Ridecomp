package com.ridecomp.core.engine.elevation

import com.ridecomp.core.config.TerrainConfig

/** Adds up climbs and descents, leaving out ups and downs that are smaller than the error of the heights. */
internal interface HeightCounter {
    val ascentM: Double
    val descentM: Double

    fun add(heightM: Double)

    /** The next height is unrelated to the ones before: what lies between is no climb. */
    fun startStretch()

    /** All heights moved by [byM] without riding. */
    fun shift(byM: Double)
}

/** Counts climbs of at least [thresholdM] in full, from turning point to turning point. */
internal class ClimbCounter(private val thresholdM: Double = TerrainConfig.HYSTERESIS_M) : HeightCounter {
    override var ascentM = 0.0
        private set
    override var descentM = 0.0
        private set
    private var lowM = Double.NaN
    private var highM = Double.NaN
    private var direction = 0

    override fun startStretch() {
        lowM = Double.NaN
        highM = Double.NaN
        direction = 0
    }

    override fun shift(byM: Double) {
        lowM += byM
        highM += byM
    }

    override fun add(heightM: Double) {
        if (lowM.isNaN()) {
            lowM = heightM
            highM = heightM
        }
        if (direction > 0 && heightM > highM) ascentM += heightM - highM
        if (direction < 0 && heightM < lowM) descentM += lowM - heightM
        when {
            direction <= 0 && heightM - lowM >= thresholdM -> {
                ascentM += heightM - lowM
                highM = heightM
                direction = 1
            }
            direction >= 0 && highM - heightM >= thresholdM -> {
                descentM += highM - heightM
                lowM = heightM
                direction = -1
            }
        }
        lowM = minOf(lowM, heightM)
        highM = maxOf(highM, heightM)
    }
}

/**
 * For GPS heights, which wander tens of meters (D-148): counts in steps of at least [thresholdM] and leaves out the
 * rest of each climb. Counting it in full would add the wandering too.
 */
internal class StepCounter(private val thresholdM: Double) : HeightCounter {
    override var ascentM = 0.0
        private set
    override var descentM = 0.0
        private set
    private var anchorM = Double.NaN

    override fun startStretch() {
        anchorM = Double.NaN
    }

    override fun shift(byM: Double) {
        anchorM += byM
    }

    override fun add(heightM: Double) {
        when {
            anchorM.isNaN() -> anchorM = heightM
            heightM - anchorM >= thresholdM -> {
                ascentM += heightM - anchorM
                anchorM = heightM
            }
            anchorM - heightM >= thresholdM -> {
                descentM += anchorM - heightM
                anchorM = heightM
            }
        }
    }
}
