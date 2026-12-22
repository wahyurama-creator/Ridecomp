package com.ridecomp.data.repository

import com.ridecomp.core.model.Workout
import com.ridecomp.core.repository.WorkoutRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.usecase.ValidateWorkoutUseCase
import com.ridecomp.data.db.dao.WorkoutDao
import com.ridecomp.data.db.entity.WorkoutEntity
import com.ridecomp.data.json.WorkoutsJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Saved workouts (T23.2a). A row whose JSON is damaged or no longer valid is left out, never run. */
class WorkoutRepositoryImpl(
    private val dao: WorkoutDao,
    private val clock: Clock,
    private val validate: ValidateWorkoutUseCase = ValidateWorkoutUseCase(),
) : WorkoutRepository {
    override fun observeAll(): Flow<List<Workout>> = dao.observeAll().map { list -> list.mapNotNull { it.toDomain() } }

    override suspend fun get(id: Long): Workout? = dao.get(id)?.toDomain()

    override suspend fun save(workout: Workout): Long {
        require(validate(workout).isEmpty()) { "Invalid workout" }
        val entity = WorkoutEntity(workout.id, workout.name.trim(), WorkoutsJson.encode(workout.items), clock.nowMs())
        if (entity.id == 0L) return dao.insert(entity)
        val updated = dao.update(entity) > 0
        return if (updated) entity.id else dao.insert(entity.copy(id = 0))
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }

    private fun WorkoutEntity.toDomain(): Workout? {
        val items = WorkoutsJson.decode(itemsJson) ?: return null
        return Workout(id, name, items).takeIf { validate(it).isEmpty() }
    }
}
