package com.ridecomp.core.config

/** Map of all rides (T27.1). Limits keep it light on a phone with 2 GB of memory. */
public object HeatmapConfig {
    /** Positions are averaged over this time; short enough to follow a corner. */
    public const val BUCKET_MS: Long = 5L * Units.MS_PER_SECOND

    /** A longer stretch without position is not drawn as a straight line. */
    public const val MAX_GAP_BUCKETS: Long = 6

    /** Points closer than this to the line are left out: less than the line is wide on screen. */
    public const val SIMPLIFY_TOLERANCE_M: Double = 8.0

    /** Points on the map at most; the oldest rides are left out beyond it. */
    public const val MAX_POINTS: Int = 60_000

    /** The first rides are shown after this many; every next update comes after twice as many. */
    public const val FIRST_UPDATE_RIDES: Int = 10

    /** The map opens on the rides that start this close to the newest one, not on a holiday far away. */
    public const val FOCUS_RADIUS_M: Double = 30_000.0
}
