package com.ridecomp.core.config

/** Racing an earlier ride on the same route (Phase 29). */
public object GhostConfig {
    /** A ghost must cover at least this share of the route, else a short ride would be "fastest" (D-225). */
    public const val MIN_ROUTE_SHARE: Double = 0.95

    /** Distance between two stored points of a timeline: about 4,000 for 40 km (MEM-01). */
    public const val TIMELINE_STEP_M: Double = 10.0

    /**
     * Going back before the start within this distance begins the comparison again (looking for the start). A
     * position further back than this from the one before is a jump: a loop's end to its start, or a rejoin.
     */
    public const val RESTART_WITHIN_M: Double = 200.0

    /** A race over at least this share of the ghost's ride keeps its result when a new lap begins. */
    public const val KEEP_RESULT_SHARE: Double = 0.5

    /** At most this much unrecorded riding is added per auto-resume; more comes from lost samples. */
    public const val MAX_RESUME_CORRECTION_MS: Long = 10L * Units.MS_PER_SECOND
}
