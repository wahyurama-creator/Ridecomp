package com.ridecomp.core.engine.wayback

import com.ridecomp.core.config.Units

/** Way back to a route after leaving it (T27.0, D-261). The joining distances were tuned against OSM data. */
public object WayBackConfig {
    /** Roads are read this far around the rider: never more than 3 × 3 tiles. */
    internal const val MIN_RADIUS_M = 1_200.0
    internal const val MAX_RADIUS_M = 2_400.0

    /** Added to the distance from the route, so there is room for a detour. */
    internal const val RADIUS_MARGIN_M = 700.0

    /** Roads that end this close to another road meet it. */
    internal const val JOIN_END_M = 3.0

    /** Points inside a road line: closer, or the two lanes of a divided road would be joined. */
    internal const val JOIN_MIDDLE_M = 1.2

    /** No road this close to the rider: no way back is offered. */
    internal const val MAX_TO_ROAD_M = 60.0

    /** A road this close to the route's line is the route. */
    internal const val ON_ROUTE_M = 15.0

    /** Only the next part of the route is a goal, so a loop is never cut short. */
    internal const val ROUTE_AHEAD_M = 3_000.0

    /** Route skipped counts for half: joining ahead beats riding back, without leaving out long parts. */
    internal const val SKIPPED_WEIGHT = 0.5

    /** This far from the way back it no longer fits and a new one is looked for. */
    internal const val OFF_WAY_M = 40.0

    /** Least time between two searches. */
    internal const val SEARCH_INTERVAL_MS = 3L * Units.MS_PER_SECOND

    /** Caps for damaged or hostile map files (SEC-IN-01); the densest city stays far below them. */
    internal const val MAX_NUMBERS_PER_TILE = 400_000
    internal const val MAX_PIECES = 200_000
    internal const val MAX_PIECES_PER_SQUARE = 1_000

    /** Nothing left to show. */
    internal const val ARRIVED_M = 5.0
}
