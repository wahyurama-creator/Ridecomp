package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.ActivityEntity
import kotlinx.coroutines.flow.Flow

/** Queries on `activities`. Lists are always paged (DATA-04); all calls are suspend/Flow (DATA-01). */
/** Row of [ActivityDao.observeTotalsSince]. */
data class PeriodTotalsRow(val rides: Int, val distanceM: Double, val ascentM: Double)

/**
 * Changes to a saved ride, column by column: writing the whole row back would undo what another change (the
 * climb correction, a rename, an export) wrote meanwhile.
 */
interface SavedRideEdits {
    @Query("UPDATE ${DbNames.TABLE_ACTIVITIES} SET name = :name WHERE id = :id")
    suspend fun setName(id: Long, name: String)

    @Query("UPDATE ${DbNames.TABLE_ACTIVITIES} SET fit_path = :fitPath, fit_exported_at = :atMs WHERE id = :id")
    suspend fun setFitExported(id: Long, fitPath: String, atMs: Long)

    /** The terrain's climb becomes the ride's; a second run keeps the first GPS numbers (T27.3c). */
    @Query(
        "UPDATE ${DbNames.TABLE_ACTIVITIES} SET gps_ascent_m = COALESCE(gps_ascent_m, ascent_m), " +
            "gps_descent_m = COALESCE(gps_descent_m, descent_m), ascent_m = :ascentM, descent_m = :descentM " +
            "WHERE id = :id",
    )
    suspend fun setTerrainClimb(id: Long, ascentM: Double, descentM: Double)
}

@Dao
interface ActivityDao : SavedRideEdits {
    @Insert
    suspend fun insert(activity: ActivityEntity): Long

    @Update
    suspend fun update(activity: ActivityEntity)

    @Query("SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE id = :id")
    suspend fun getById(id: Long): ActivityEntity?

    @Query("SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE id = :id")
    fun observeById(id: Long): Flow<ActivityEntity?>

    /** Rides interrupted by a crash/kill, offered for recovery on app start (03-ARCHITECTURE §4.5). */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_ACTIVITIES} " +
            "WHERE status IN ('${DbNames.ActivityStatus.RECORDING}', '${DbNames.ActivityStatus.PAUSED}') " +
            "ORDER BY started_at DESC",
    )
    suspend fun getUnfinished(): List<ActivityEntity>

    /** One page of saved rides, newest first. */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}' " +
            "ORDER BY started_at DESC LIMIT :limit OFFSET :offset",
    )
    fun observeFinishedPage(limit: Int, offset: Int): Flow<List<ActivityEntity>>

    @Query("SELECT COUNT(*) FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}'")
    fun observeFinishedCount(): Flow<Int>

    @Query(
        "SELECT COUNT(*) AS rides, COALESCE(SUM(distance_m), 0) AS distanceM, " +
            "COALESCE(SUM(ascent_m), 0) AS ascentM FROM ${DbNames.TABLE_ACTIVITIES} " +
            "WHERE status = '${DbNames.ActivityStatus.FINISHED}' AND started_at >= :sinceMs",
    )
    fun observeTotalsSince(sinceMs: Long): Flow<PeriodTotalsRow>

    /** Saved rides of [profileId] started in `[dayStartMs, dayEndMs)` (T16.4 plan-vs-actual review). */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}' " +
            "AND profile_id = :profileId AND started_at >= :dayStartMs AND started_at < :dayEndMs",
    )
    suspend fun getFinishedOnDate(profileId: Long, dayStartMs: Long, dayEndMs: Long): List<ActivityEntity>

    /** Saved rides started in `[startMs, endMs)`, any profile ("Year in Ride" recap, T22.3). */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}' " +
            "AND started_at >= :startMs AND started_at < :endMs",
    )
    suspend fun getFinishedBetween(startMs: Long, endMs: Long): List<ActivityEntity>

    /** Ids of all saved rides, newest first (map of all rides, T27.1). */
    @Query(
        "SELECT id FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}' " +
            "ORDER BY started_at DESC",
    )
    suspend fun getFinishedIds(): List<Long>

    /** Saved rides on [routeId] of at least [minDistanceM] with a position to compare (D-220, D-225). */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}' " +
            "AND route_id = :routeId AND distance_m >= :minDistanceM " +
            "AND EXISTS (SELECT 1 FROM ${DbNames.TABLE_TRACK_POINTS} AS point " +
            "WHERE point.activity_id = ${DbNames.TABLE_ACTIVITIES}.id AND point.lat IS NOT NULL)",
    )
    suspend fun getFinishedOnRoute(routeId: Long, minDistanceM: Double): List<ActivityEntity>

    @Query("UPDATE ${DbNames.TABLE_ACTIVITIES} SET route_moving_ms = :routeMovingMs WHERE id = :id")
    suspend fun setRouteMovingMs(id: Long, routeMovingMs: Long)

    /** Saved rides analyzed below [version], oldest first (D-67). */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_ACTIVITIES} WHERE status = '${DbNames.ActivityStatus.FINISHED}' " +
            "AND analysis_version < :version ORDER BY started_at ASC LIMIT :limit",
    )
    suspend fun getPendingAnalysis(version: Int, limit: Int): List<ActivityEntity>

    @Query(
        "UPDATE ${DbNames.TABLE_ACTIVITIES} SET analysis_version = :version " +
            "WHERE id = :id AND analysis_version = :expectedVersion",
    )
    suspend fun setAnalysisVersion(id: Long, version: Int, expectedVersion: Int)

    @Query("UPDATE ${DbNames.TABLE_ACTIVITIES} SET analysis_version = :version WHERE analysis_version > :version")
    suspend fun lowerAnalysisVersion(version: Int)

    /** Deletes the ride; track points, events and laps follow through `ON DELETE CASCADE`. */
    @Query("DELETE FROM ${DbNames.TABLE_ACTIVITIES} WHERE id = :id")
    suspend fun deleteById(id: Long)
}
