package com.ridecomp.core.usecase

import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeTrainingGoalRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class TrainingGoalUseCasesTest {
    private val repository = FakeTrainingGoalRepository()
    private val clock = FakeClock()

    @Test
    fun `no goal set yet returns null`() = runTest {
        assertNull(GetTrainingGoalUseCase(repository)(activityProfileId = 1))
    }

    @Test
    fun `set and get a non-event goal, stamped with the clock`() = runTest {
        SetTrainingGoalUseCase(repository, clock)(1, TrainingGoalType.ENDURANCE, eventDateEpochMs = null)

        val goal = GetTrainingGoalUseCase(repository)(1)
        assertEquals(TrainingGoalType.ENDURANCE, goal?.goal)
        assertNull(goal?.eventDateEpochMs)
        assertEquals(clock.nowMs(), goal?.updatedAtMs)
        assertEquals(goal, ObserveTrainingGoalUseCase(repository)(1).first())
    }

    @Test
    fun `event prep requires an event date`() = runTest {
        assertFailsWith<IllegalArgumentException> {
            SetTrainingGoalUseCase(repository, clock)(1, TrainingGoalType.EVENT_PREP, eventDateEpochMs = null)
        }
    }

    @Test
    fun `event prep keeps the given event date, replacing the previous goal`() = runTest {
        SetTrainingGoalUseCase(repository, clock)(1, TrainingGoalType.ENDURANCE, eventDateEpochMs = null)
        SetTrainingGoalUseCase(repository, clock)(1, TrainingGoalType.EVENT_PREP, eventDateEpochMs = 123L)

        val goal = GetTrainingGoalUseCase(repository)(1)
        assertEquals(TrainingGoalType.EVENT_PREP, goal?.goal)
        assertEquals(123L, goal?.eventDateEpochMs)
    }

    @Test
    fun `goals are per profile, one without its own gets the last one set`() = runTest {
        val set = SetTrainingGoalUseCase(repository, clock)
        val get = GetTrainingGoalUseCase(repository)
        set(1, TrainingGoalType.ENDURANCE, eventDateEpochMs = null)
        assertEquals(TrainingGoalType.ENDURANCE, get(2)?.goal)

        clock.advanceBy(1_000)
        set(2, TrainingGoalType.PERFORMANCE, eventDateEpochMs = null)
        assertEquals(TrainingGoalType.ENDURANCE, get(1)?.goal)
        assertEquals(TrainingGoalType.PERFORMANCE, get(3)?.goal)
    }
}
