package com.ridecomp.core.engine.training

import com.ridecomp.core.model.TrainingGoalType
import kotlin.test.Test
import kotlin.test.assertEquals

class SampleWeekTest {
    private fun types(goal: TrainingGoalType) = SampleWeek.of(goal).map { it.dayType }

    @Test
    fun `every goal shows its own week with rest on Monday and Thursday`() {
        TrainingGoalType.entries.forEach { goal ->
            val week = types(goal)
            assertEquals(7, week.size)
            assertEquals(listOf(0, 3), week.indices.filter { week[it] == TrainingDayType.REST })
        }
        assertEquals(TrainingDayType.TEMPO, types(TrainingGoalType.ENDURANCE)[2])
        assertEquals(TrainingDayType.INTERVAL, types(TrainingGoalType.PERFORMANCE)[2])
        assertEquals(TrainingDayType.EASY, types(TrainingGoalType.WEIGHT_LOSS)[2])
        assertEquals(TrainingGoalType.entries.size, TrainingGoalType.entries.map(SampleWeek::of).distinct().size)
    }
}
