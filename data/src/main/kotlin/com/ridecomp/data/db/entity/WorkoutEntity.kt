package com.ridecomp.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ridecomp.data.db.DbNames

/** A saved structured workout (`workouts`, schema v14, T23.2a); steps as JSON (`WorkoutsJson`). */
@Entity(tableName = DbNames.TABLE_WORKOUTS)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "items_json") val itemsJson: String,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long,
)
