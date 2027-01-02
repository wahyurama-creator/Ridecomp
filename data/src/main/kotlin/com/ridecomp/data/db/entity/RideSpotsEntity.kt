package com.ridecomp.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.ridecomp.data.db.DbNames

/**
 * The spots of cities a saved ride reached (v22, T39.10), with the box of its positions: no box without GPS. Made
 * from the track and the list of cities, so a missing row is only looked up again. [mark] tells which spots it was
 * compared with; [spots] are ids with commas.
 */
@Entity(
    tableName = DbNames.TABLE_RIDE_SPOTS,
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activity_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RideSpotsEntity(
    @PrimaryKey @ColumnInfo(name = "activity_id") val activityId: Long,
    @ColumnInfo(name = "min_lat") val minLat: Double?,
    @ColumnInfo(name = "min_lon") val minLon: Double?,
    @ColumnInfo(name = "max_lat") val maxLat: Double?,
    @ColumnInfo(name = "max_lon") val maxLon: Double?,
    @ColumnInfo(name = "spots") val spots: String,
    @ColumnInfo(name = "mark") val mark: Int,
)
