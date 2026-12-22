package com.ridecomp.data.repository

import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.source.Clock
import com.ridecomp.data.db.dao.WorkoutDao
import com.ridecomp.data.db.entity.WorkoutEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** T23.2a: saved workouts — insert/update/delete, damaged rows skipped, invalid workouts refused. */
class WorkoutRepositoryImplTest {
    private class FakeDao : WorkoutDao {
        val rows = MutableStateFlow<List<WorkoutEntity>>(emptyList())

        override fun observeAll(): Flow<List<WorkoutEntity>> = rows

        override suspend fun get(id: Long) = rows.value.firstOrNull { it.id == id }

        override suspend fun insert(workout: WorkoutEntity): Long {
            val id = (rows.value.maxOfOrNull { it.id } ?: 0) + 1
            rows.value = rows.value + workout.copy(id = id)
            return id
        }

        override suspend fun update(workout: WorkoutEntity): Int {
            val matched = rows.value.any { it.id == workout.id }
            if (matched) rows.value = rows.value.map { if (it.id == workout.id) workout else it }
            return if (matched) 1 else 0
        }

        override suspend fun delete(id: Long) {
            rows.value = rows.value.filterNot { it.id == id }
        }
    }

    private val clock = object : Clock {
        override fun nowMs() = NOW_MS

        override fun monotonicMs() = 0L
    }
    private val dao = FakeDao()
    private val repository = WorkoutRepositoryImpl(dao, clock)

    private val workout = Workout(
        name = "Tempo",
        items = listOf(WorkoutItem.Single(WorkoutStep(StepKind.WORK, StepEnd.Time(600), StepTarget.Power(200, 220)))),
    )

    @Test
    fun `save inserts then updates and delete removes`() = runTest {
        val id = repository.save(workout)
        assertEquals(workout.copy(id = id), repository.get(id))
        assertEquals(NOW_MS, dao.rows.value.single().updatedAtMs)

        repository.save(workout.copy(id = id, name = "Tempo 2"))
        assertEquals(listOf("Tempo 2"), repository.observeAll().first().map { it.name })

        repository.delete(id)
        assertNull(repository.get(id))
    }

    @Test
    fun `damaged rows are left out`() = runTest {
        repository.save(workout)
        dao.rows.value = dao.rows.value + WorkoutEntity(99, "Broken", "not json", NOW_MS)
        dao.rows.value = dao.rows.value + WorkoutEntity(100, "Empty", """{"v":1,"items":[]}""", NOW_MS)

        assertEquals(listOf("Tempo"), repository.observeAll().first().map { it.name })
        assertNull(repository.get(99))
    }

    @Test
    fun `invalid workout is refused`() = runTest {
        assertFailsWith<IllegalArgumentException> { repository.save(workout.copy(name = " ")) }
    }

    @Test
    fun `name is trimmed before saving`() = runTest {
        val id = repository.save(workout.copy(name = "  Tempo  "))

        assertEquals("Tempo", repository.get(id)?.name)
    }

    @Test
    fun `saving an id deleted meanwhile re-inserts instead of losing the edit`() = runTest {
        val id = repository.save(workout)
        repository.delete(id)

        val newId = repository.save(workout.copy(id = id, name = "Recovered"))

        assertEquals("Recovered", repository.get(newId)?.name)
    }

    private companion object {
        const val NOW_MS = 1_700_000_000_000L
    }
}
