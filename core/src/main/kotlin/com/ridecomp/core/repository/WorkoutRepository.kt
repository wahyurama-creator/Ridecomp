package com.ridecomp.core.repository

import com.ridecomp.core.model.Workout
import kotlinx.coroutines.flow.Flow

/** The rider's saved workouts (T23.1); implemented in `:data` in T23.2. */
public interface WorkoutRepository {
    public fun observeAll(): Flow<List<Workout>>

    public suspend fun get(id: Long): Workout?

    /**
     * Inserts when [Workout.id] is 0, else updates; returns the id. If the workout was deleted meanwhile
     * (the update matches no row), inserts it as new instead of silently losing the edit.
     */
    public suspend fun save(workout: Workout): Long

    public suspend fun delete(id: Long)
}
