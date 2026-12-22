package com.ridecomp.core.repository

import com.ridecomp.core.model.Workout
import kotlinx.coroutines.flow.Flow

/** The rider's saved workouts (T23.1); implemented in `:data` in T23.2. */
public interface WorkoutRepository {
    public fun observeAll(): Flow<List<Workout>>

    public suspend fun get(id: Long): Workout?

    /**
     * Inserts when [Workout.id] is 0, else updates; returns the id, which the caller must then use in
     * place of its own (if the workout was deleted meanwhile, the update matches no row and this inserts
     * it as new, under a different id, instead of silently losing the edit).
     *
     * @throws IllegalArgumentException if `ValidateWorkoutUseCase` finds [workout] invalid; call it first.
     */
    public suspend fun save(workout: Workout): Long

    public suspend fun delete(id: Long)
}
