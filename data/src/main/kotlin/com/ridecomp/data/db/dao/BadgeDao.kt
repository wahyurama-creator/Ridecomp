package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.BadgeEntity

/** A badge without its picture. */
data class BadgeRow(val id: String, val earnedAt: Long, val activityId: Long?, val openedAt: Long?)

/** A saved ride with its first known position. */
data class BadgeRideRow(
    val id: Long,
    val startedAt: Long,
    val distanceM: Double,
    val ascentM: Double,
    val movingS: Long,
    val bikeId: Long?,
    val startLat: Double?,
    val startLon: Double?,
)

@Dao
interface BadgeDao {
    /** Analyzed rides only: before that the climb may still change (T27.3c). */
    @Query(
        "SELECT a.id, a.started_at AS startedAt, a.distance_m AS distanceM, a.ascent_m AS ascentM, " +
            "a.moving_s AS movingS, a.bike_id AS bikeId, p.lat AS startLat, p.lon AS startLon " +
            "FROM ${DbNames.TABLE_ACTIVITIES} a LEFT JOIN ${DbNames.TABLE_TRACK_POINTS} p " +
            "ON p.activity_id = a.id AND p.t = (SELECT t FROM ${DbNames.TABLE_TRACK_POINTS} " +
            "WHERE activity_id = a.id AND lat IS NOT NULL AND lon IS NOT NULL ORDER BY t LIMIT 1) " +
            "WHERE a.status = '${DbNames.ActivityStatus.FINISHED}' AND a.analysis_version > 0",
    )
    suspend fun getRides(): List<BadgeRideRow>

    @Query(
        "SELECT id, earned_at AS earnedAt, activity_id AS activityId, opened_at AS openedAt " +
            "FROM ${DbNames.TABLE_BADGES} ORDER BY earned_at",
    )
    suspend fun getAll(): List<BadgeRow>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(badges: List<BadgeEntity>)

    @Query("DELETE FROM ${DbNames.TABLE_BADGES} WHERE id IN (:ids)")
    suspend fun delete(ids: Set<String>)
}
