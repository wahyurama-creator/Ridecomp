package com.ridecomp.core.repository

/** Lines of all saved rides, for the map of all rides (T27.1). Implemented in :data (ARCH-03). */
public interface HeatmapRepository {
    /** Ids of the saved rides, newest first. */
    public suspend fun rideIds(): List<Long>

    /** Average position per [bucketMs] of a ride, oldest first; empty for a ride without GPS. */
    public suspend fun line(activityId: Long, bucketMs: Long): List<HeatmapPoint>
}

/** Average position in one stretch of time; [bucket] counts the stretches, a missing number is a gap. */
public data class HeatmapPoint(val bucket: Long, val latDeg: Double, val lonDeg: Double)
