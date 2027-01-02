package com.ridecomp.core.repository

import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.PeriodTotals
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.Workout
import kotlinx.coroutines.flow.Flow

/** New activity row created when a ride starts. */
public data class NewActivity(
    val uuid: String,
    val name: String,
    val startedAtMs: Long,
    /** Activity profile used (12-FEATURE-SPECS §4); null for rides recorded before profiles. */
    val profileId: Long? = null,
    /** Route followed during the ride (T3.6). */
    val routeId: Long? = null,
    /** Bike ridden (T7.3): its parts count this ride's distance. */
    val bikeId: Long? = null,
    /** Workout ridden (T23.3a), copied: later edits do not change the ride. */
    val workout: Workout? = null,
    /** Earlier ride raced as a ghost (T29.1a), so a recovered ride goes on against it. */
    val ghostActivityId: Long? = null,
)

/** What the rider may change in a saved ride (T10.32); what was measured stays as it is. */
public data class RideEdit(val name: String, val bikeId: Long?, val note: String)

/** Rides and their track, events and laps (05-DATA-MODEL §1). Implemented in :data (ARCH-03). */
public interface ActivityRepository {
    /** Creates a ride in `recording` status and returns its id. */
    public suspend fun create(activity: NewActivity): Long

    /** Writes one flush batch in a single transaction (DATA-03). */
    public suspend fun appendSamples(activityId: Long, samples: List<RideSample>)

    public suspend fun appendEvents(activityId: Long, events: List<RideEvent>)

    public suspend fun saveLap(activityId: Long, lap: Lap)

    /** Stores the running totals and status so a killed ride can be recovered (03-ARCH §4.5). */
    public suspend fun checkpoint(activityId: Long, status: ActivityStatus, totals: RideTotals, atMs: Long)

    /** Marks the ride as saved (`finished`). */
    public suspend fun finish(activityId: Long, name: String, totals: RideTotals, endedAtMs: Long)

    /** Deletes the ride, its children and its files (SEC-STO-06). */
    public suspend fun delete(activityId: Long)

    public suspend fun edit(activityId: Long, edit: RideEdit)

    public suspend fun markFitExported(activityId: Long, fitPath: String, atMs: Long)

    /** One ride, with the workout it followed (lists and [observe] leave [Activity.workout] out). */
    public suspend fun get(activityId: Long): Activity?

    public fun observe(activityId: Long): Flow<Activity?>

    /** The most recent ride left in `recording`/`paused` by a crash or kill. */
    public suspend fun findRecoverable(): Activity?

    /** One page of saved rides, newest first (DATA-04). */
    public fun observeFinished(limit: Int, offset: Int): Flow<List<Activity>>

    public fun observeFinishedCount(): Flow<Int>

    /** Totals of finished rides started at or after [sinceMs] (history "this month" card). */
    public fun observeTotalsSince(sinceMs: Long): Flow<PeriodTotals>

    public suspend fun getLaps(activityId: Long): List<Lap>

    public suspend fun getEvents(activityId: Long): List<RideEvent>

    /** Bounded chunk of samples strictly after [afterTimeMs], oldest first (keyset paging). */
    public suspend fun getSamples(activityId: Long, afterTimeMs: Long, limit: Int): List<RideSample>

    public suspend fun getSampleCount(activityId: Long): Int
}

/** Which saved rides still need the post-ride analysis (D-67). Implemented in :data (ARCH-03). */
public interface ActivityAnalysisRepository {
    /**
     * Saved rides not yet analyzed at [version], with the version they reached, oldest first so "new
     * record" flags follow the order the rides happened.
     */
    public suspend fun getPendingAnalysis(version: Int, limit: Int): List<PendingAnalysis>

    /** Sets [version] unless the ride's version is no longer [expectedVersion] (lowered meanwhile). */
    public suspend fun markAnalyzed(activityId: Long, version: Int, expectedVersion: Int)

    /** Lowers every ride above [toVersion] to it, so the later steps run again. */
    public suspend fun resetAnalysis(toVersion: Int)

    /** Makes [climb] the ride's official climb and descent; its GPS numbers are kept beside it (T27.3c). */
    public suspend fun saveTerrainClimb(activityId: Long, climb: TerrainClimb)

    /**
     * Makes a saved ride unfinished again (T37.3), as it was before its analysis: with its GPS climb, not analyzed
     * and without the exported file. False when it is not a saved ride.
     */
    public suspend fun reopen(activityId: Long): Boolean
}

/** A ride waiting for analysis and the version it already reached. */
public data class PendingAnalysis(val activity: Activity, val doneVersion: Int)

/** Date-scoped activity queries kept out of [ActivityRepository] (TooManyFunctions). Implemented in :data. */
public interface ActivityDayRepository {
    /** Finished rides of [profileId] started in `[dayStartMs, dayEndMs)` (T16.4 plan-vs-actual review). */
    public suspend fun finishedOnDate(profileId: Long, dayStartMs: Long, dayEndMs: Long): List<Activity>
}

/** The route-preview query kept out of [ActivityRepository] (TooManyFunctions). Implemented in :data. */
public interface ActivityRoutePreviewRepository {
    /** A handful of points spread over the ride, for a card thumbnail — never the full track (DATA-04). */
    public suspend fun getRoutePreview(activityId: Long, maxPoints: Int): List<RoutePoint>
}

/** One point of a [ActivityRoutePreviewRepository.getRoutePreview] thumbnail line. */
public data class RoutePoint(val latDeg: Double, val lonDeg: Double)

/** A ride on a route; [routeMovingMs] is null before it [isMeasured], or when the ride did not cover the route. */
public data class RouteRide(val activity: Activity, val isMeasured: Boolean, val routeMovingMs: Long?)

/** The per-route activity query kept out of [ActivityRepository] (TooManyFunctions). Implemented in :data. */
public interface RouteRideRepository {
    /** Finished rides with GPS that followed [routeId] and are at least [minDistanceM] long (D-220, D-225). */
    public suspend fun finishedOnRoute(routeId: Long, minDistanceM: Double): List<RouteRide>

    /** Stores the moving time over the route; null when the ride did not cover it. Routes never change shape. */
    public suspend fun saveRouteTime(activityId: Long, routeMovingMs: Long?)
}

/** The year-range activity query kept out of [ActivityRepository] (TooManyFunctions). Implemented in :data. */
public interface ActivityYearRepository {
    /** Finished rides started in `[startMs, endMs)`, for the "Year in Ride" recap (T22.3). */
    public suspend fun finishedBetween(startMs: Long, endMs: Long): List<Activity>
}
