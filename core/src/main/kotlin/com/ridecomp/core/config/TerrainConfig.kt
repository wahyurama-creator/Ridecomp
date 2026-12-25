package com.ridecomp.core.config

/**
 * Climbing from the terrain under a ride instead of its GPS altitude (T27.3).
 * Values from its EVALUATION.md §2 and §5.
 */
public object TerrainConfig {
    /** Positions closer to the last one than this are standing still. */
    public const val MIN_STEP_M: Double = 3.0

    /** Heights are averaged over this distance: houses, trees and small bridges are no hills. */
    public const val SMOOTHING_M: Double = 200.0

    /** A climb or descent counts from this height on. */
    public const val HYSTERESIS_M: Double = 3.0

    /** Over a longer gap between two positions, the way is unknown: nothing is counted. */
    public const val MAX_GAP_M: Double = 500.0
}
