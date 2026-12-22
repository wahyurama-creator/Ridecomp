package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.WorkoutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM ${DbNames.TABLE_WORKOUTS} ORDER BY updated_at_ms DESC")
    fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM ${DbNames.TABLE_WORKOUTS} WHERE id = :id")
    suspend fun get(id: Long): WorkoutEntity?

    @Insert
    suspend fun insert(workout: WorkoutEntity): Long

    /** Returns the row count actually updated (0 if the workout was deleted meanwhile). */
    @Update
    suspend fun update(workout: WorkoutEntity): Int

    @Query("DELETE FROM ${DbNames.TABLE_WORKOUTS} WHERE id = :id")
    suspend fun delete(id: Long)
}
