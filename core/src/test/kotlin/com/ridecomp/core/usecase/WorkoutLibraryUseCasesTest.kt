package com.ridecomp.core.usecase

import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDailyPlanRepository
import com.ridecomp.core.testing.FakeWorkoutRepository
import com.ridecomp.core.util.errorOrNull
import com.ridecomp.core.util.getOrNull
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class WorkoutLibraryUseCasesTest {
    private val repository = FakeWorkoutRepository()
    private val step = WorkoutStep(StepKind.WORK, StepEnd.Time(60), StepTarget.None)

    @Test
    fun `a valid workout is saved with a trimmed name, read back and deleted`() = runTest {
        val id = SaveWorkoutUseCase(repository)(Workout(name = "  Tempo ", items = listOf(WorkoutItem.Single(step))))
            .getOrNull()

        assertEquals("Tempo", GetWorkoutUseCase(repository)(checkNotNull(id))?.name)
        assertEquals(1, ObserveWorkoutsUseCase(repository)().first().size)

        DeleteWorkoutUseCase(repository)(id)
        assertNull(GetWorkoutUseCase(repository)(id))
    }

    @Test
    fun `an invalid workout is not saved and tells why`() = runTest {
        val issues = SaveWorkoutUseCase(repository)(Workout(name = " ", items = emptyList())).errorOrNull()

        assertEquals(setOf(WorkoutIssue.EMPTY, WorkoutIssue.BLANK_NAME), issues)
        assertTrue(repository.workouts.value.isEmpty())
    }

    @Test
    fun `riding a new workout saves it once, riding a changed one updates it`() = runTest {
        val prepare = PrepareWorkoutUseCase(repository, SaveWorkoutUseCase(repository))
        val template = Workout(name = "4x4", items = listOf(WorkoutItem.Single(step)))

        val id = checkNotNull(prepare(template).getOrNull())
        assertEquals(id, prepare(template.copy(name = " 4x4 ")).getOrNull())
        assertEquals(1, repository.workouts.value.size)

        // The same name with other steps (a new FTP) is another workout.
        val harder = listOf(WorkoutItem.Single(step), WorkoutItem.Single(step))
        assertNotEquals(id, prepare(template.copy(items = harder)).getOrNull())
        assertEquals(id, prepare(template.copy(id = id, items = harder)).getOrNull())
        assertEquals(listOf(2, 2), repository.workouts.value.map { it.items.size })
        assertEquals(setOf(WorkoutIssue.EMPTY), prepare(template.copy(items = emptyList())).errorOrNull())
    }

    @Test
    fun `only an interval day of the active profile suggests a workout`() = runTest {
        val plans = FakeDailyPlanRepository()
        val calendar = TrainingCalendar(FakeClock()) { ZoneOffset.UTC }
        val suggest = SuggestWorkoutUseCase(
            ObserveProfileChoiceUseCase(FakeActivityProfileRepository(), FakeBikeRepository()),
            plans,
            calendar,
        )
        assertNull(suggest())

        fun plan(type: TrainingDayType, profileId: Long = 1L) =
            DailyPlan(profileId, calendar.today(), type, 3_300, null, calendar.nowMs())
        plans.save(plan(TrainingDayType.TEMPO))
        plans.save(plan(TrainingDayType.INTERVAL, profileId = 2L))
        assertNull(suggest())

        plans.save(plan(TrainingDayType.INTERVAL))
        assertEquals(WorkoutSuggestion(BuiltInWorkout.VO2_4X4, 3_300), suggest())
    }

    @Test
    fun `without an activity profile nothing is suggested`() = runTest {
        val suggest = SuggestWorkoutUseCase(
            ObserveProfileChoiceUseCase(FakeActivityProfileRepository(emptyList()), FakeBikeRepository()),
            FakeDailyPlanRepository(),
            TrainingCalendar(FakeClock()) { ZoneOffset.UTC },
        )
        assertNull(suggest())
    }

    @Test
    fun `a summary writes out the repeats`() {
        val recovery = step.copy(kind = StepKind.RECOVERY)
        val workout = Workout(name = "x", items = listOf(WorkoutItem.Repeat(2, listOf(step, recovery))))
        val summary = SummarizeWorkoutUseCase()(workout)
        assertEquals(listOf(step, recovery, step, recovery), summary.steps)
        assertEquals(240L, summary.totals.durationS)
        assertEquals(4, summary.totals.stepCount)
    }

    @Test
    fun `zone targets need HR max or FTP`() {
        assertEquals(ZoneTargets(), ListZoneTargetsUseCase()(hrMaxBpm = null, ftpW = null))
        val targets = ListZoneTargetsUseCase()(hrMaxBpm = 190, ftpW = 250)
        assertEquals((1..5).toList(), targets.heartRate?.map { it.zone })
        assertEquals((2..6).toList(), targets.power?.map { it.zone })
        assertEquals(ResolveZoneTargetUseCase().power(4, 250), targets.power?.get(2)?.target)
    }
}
