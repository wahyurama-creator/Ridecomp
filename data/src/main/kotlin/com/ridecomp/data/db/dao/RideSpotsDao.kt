package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.RideSpotsEntity

/** A saved ride; [known] is null until its spots have been looked up. */
data class RideSpotsRow(val rideId: Long, @Embedded val known: RideSpotsEntity?)

/** The box of a ride's positions; nothing in it without GPS. */
data class TrackBoundsRow(val minLat: Double?, val minLon: Double?, val maxLat: Double?, val maxLon: Double?)

@Dao
interface RideSpotsDao {
    /** Analyzed rides only, as for the badges. */
    @Query(
        "SELECT a.id AS rideId, s.* FROM ${DbNames.TABLE_ACTIVITIES} a " +
            "LEFT JOIN ${DbNames.TABLE_RIDE_SPOTS} s ON s.activity_id = a.id " +
            "WHERE a.status = '${DbNames.ActivityStatus.FINISHED}' AND a.analysis_version > 0 " +
            "ORDER BY a.started_at DESC",
    )
    suspend fun getRides(): List<RideSpotsRow>

    @Query(
        "SELECT MIN(lat) AS minLat, MIN(lon) AS minLon, MAX(lat) AS maxLat, MAX(lon) AS maxLon " +
            "FROM ${DbNames.TABLE_TRACK_POINTS} WHERE activity_id = :rideId",
    )
    suspend fun getBounds(rideId: Long): TrackBoundsRow

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(spots: RideSpotsEntity)
}
