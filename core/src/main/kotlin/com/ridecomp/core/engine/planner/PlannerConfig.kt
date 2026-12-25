package com.ridecomp.core.engine.planner

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.route.GpxLimits

/** Route planner (Fase 31). */
public object PlannerConfig {
    /** A tap this close to a road means that road; the map may allow more when it is zoomed out. */
    public const val MIN_TO_ROAD_M: Double = 60.0
    public const val MAX_TO_ROAD_M: Double = 500.0

    /** Longest straight distance between two waypoints; in a dense city [MAX_PIECES] stops it sooner, after 10 km. */
    public const val MAX_LEG_M: Double = 20_000.0

    public const val MAX_POINTS: Int = 100
    public const val MAX_UNDO: Int = 50

    internal const val POSITION_TIMEOUT_MS = 30_000L

    /** Heights are read this far apart, or further on a very long route. */
    internal const val HEIGHT_STEP_M = 20.0
    internal const val MAX_HEIGHTS = 10_000

    /** Room for the heights a saved route gets beside its bends, so its GPX can be imported again. */
    internal const val MAX_LINE_POINTS = GpxLimits.MAX_POINTS - MAX_HEIGHTS

    /** Two points of a saved route closer than this are one. */
    internal const val MIN_STEP_M = 1.0

    /** The shortest part of the route that gets its own grade. */
    internal const val MIN_SECTION_M = 100.0

    /** Riding time (T31.4): the average of the last rides, or of a relaxed rider without any. */
    internal const val SPEED_RIDES = 10
    internal const val SPEED_MIN_RIDE_M = 1_000.0
    internal val DEFAULT_SPEED_MPS: Double = Units.kmhToMps(15.0)

    /** Neighbours closer than this are the same place: a double tap. */
    internal const val MIN_GAP_M = 10.0

    /** Lines this close are one road ridden twice. */
    internal const val SAME_LINE_M = 5.0

    /** Places and legs kept in memory; more than [MAX_POINTS], so a whole plan always fits. */
    internal const val MAX_KEPT = 300

    /** Roads are read this far beside the straight line, or this part of its length: room for a detour. */
    internal const val MIN_MARGIN_M = 1_000.0
    internal const val MARGIN_PART = 0.2

    /** Jakarta at 10 km has 80,000. Fits in 48 MB of memory (T31.1); caps damaged or hostile files (SEC-IN-01). */
    internal const val MAX_PIECES = 100_000
}
