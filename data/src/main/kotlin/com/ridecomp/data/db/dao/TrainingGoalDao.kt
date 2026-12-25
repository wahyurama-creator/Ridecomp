package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.TrainingGoalEntity
import kotlinx.coroutines.flow.Flow

/** One active goal per profile (`training_goals`, T16.1/T16.2); unique index on `activity_profile_id`. */
@Dao
interface TrainingGoalDao {
    @Query("SELECT * FROM ${DbNames.TABLE_TRAINING_GOALS} WHERE activity_profile_id = :activityProfileId")
    suspend fun get(activityProfileId: Long): TrainingGoalEntity?

    /** The profile's own goal, else the one set last (T10.17). */
    @Query(
        "SELECT * FROM ${DbNames.TABLE_TRAINING_GOALS} " +
            "ORDER BY activity_profile_id = :activityProfileId DESC, updated_at DESC LIMIT 1",
    )
    fun observe(activityProfileId: Long): Flow<TrainingGoalEntity?>

    @Insert
    suspend fun insert(goal: TrainingGoalEntity): Long

    @Update
    suspend fun update(goal: TrainingGoalEntity)
}
