package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.BadgeEntity
import kotlinx.coroutines.flow.Flow

/** A badge without its picture, with the name of its ride while that is there. */
data class BadgeRow(
    val id: String,
    val earnedAt: Long,
    val activityId: Long?,
    val openedAt: Long?,
    val title: String?,
    val rideName: String?,
)

private const val BADGES_QUERY =
    "SELECT b.id, b.earned_at AS earnedAt, b.activity_id AS activityId, b.opened_at AS openedAt, b.title, " +
        "a.name AS rideName " +
        "FROM ${DbNames.TABLE_BADGES} b LEFT JOIN ${DbNames.TABLE_ACTIVITIES} a ON a.id = b.activity_id " +
        "ORDER BY b.earned_at"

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

    /** The same rides without touching the track, which grows all the time while recording. */
    @Query(
        "SELECT id, started_at AS startedAt, distance_m AS distanceM, ascent_m AS ascentM, moving_s AS movingS, " +
            "bike_id AS bikeId, NULL AS startLat, NULL AS startLon FROM ${DbNames.TABLE_ACTIVITIES} " +
            "WHERE status = '${DbNames.ActivityStatus.FINISHED}' AND analysis_version > 0",
    )
    fun observeRides(): Flow<List<BadgeRideRow>>

    @Query(BADGES_QUERY)
    suspend fun getAll(): List<BadgeRow>

    @Query(BADGES_QUERY)
    fun observeAll(): Flow<List<BadgeRow>>

    @Query("SELECT image FROM ${DbNames.TABLE_BADGES} WHERE id = :id")
    suspend fun getImage(id: String): ByteArray?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(badges: List<BadgeEntity>)

    @Query("UPDATE ${DbNames.TABLE_BADGES} SET opened_at = :at WHERE id IN (:ids) AND opened_at IS NULL")
    suspend fun markOpened(ids: Set<String>, at: Long)

    @Query("DELETE FROM ${DbNames.TABLE_BADGES} WHERE id IN (:ids)")
    suspend fun delete(ids: Set<String>)
}
