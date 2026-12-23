package com.ridecomp.core.config

/** Two rides over the same route next to each other (T29.2). */
public object ComparisonConfig {
    /** A shorter rest at the start or end of the shared stretch belongs to the split next to it. */
    public const val MIN_SPLIT_M: Double = 50.0

    /** Points of the time difference along the route: enough for the width of a phone. */
    public const val DELTA_POINTS: Int = 200
}
