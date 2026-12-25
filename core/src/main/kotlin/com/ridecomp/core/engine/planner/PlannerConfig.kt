package com.ridecomp.core.engine.planner

/** Route planner (Fase 31). */
public object PlannerConfig {
    /** A tap this close to a road means that road; the map may allow more when it is zoomed out. */
    public const val MIN_TO_ROAD_M: Double = 60.0
    public const val MAX_TO_ROAD_M: Double = 500.0

    /** Longest straight distance between two waypoints; in a dense city [MAX_PIECES] stops it sooner, after 10 km. */
    public const val MAX_LEG_M: Double = 20_000.0

    /** Roads are read this far beside the straight line, or this part of its length: room for a detour. */
    internal const val MIN_MARGIN_M = 1_000.0
    internal const val MARGIN_PART = 0.2

    /** Jakarta at 10 km has 80,000. Fits in 48 MB of memory (T31.1); caps damaged or hostile files (SEC-IN-01). */
    internal const val MAX_PIECES = 100_000
}
