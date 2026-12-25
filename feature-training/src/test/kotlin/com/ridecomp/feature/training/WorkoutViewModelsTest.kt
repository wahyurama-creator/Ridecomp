package com.ridecomp.feature.training

import app.cash.turbine.test
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.repository.WorkoutRepository
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDailyPlanRepository
import com.ridecomp.core.testing.FakeProfileRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeWorkoutRepository
import com.ridecomp.core.usecase.DeleteWorkoutUseCase
import com.ridecomp.core.usecase.GetWorkoutUseCase
import com.ridecomp.core.usecase.ListZoneTargetsUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveProfileUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveWorkoutsUseCase
import com.ridecomp.core.usecase.PrepareWorkoutUseCase
import com.ridecomp.core.usecase.SaveWorkoutUseCase
import com.ridecomp.core.usecase.StepRef
import com.ridecomp.core.usecase.SuggestWorkoutUseCase
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.training.model.DraftError
import com.ridecomp.feature.training.model.TargetType
import com.ridecomp.feature.training.viewmodel.StepSheetUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutDialog
import com.ridecomp.feature.training.viewmodel.WorkoutDisplayUseCases
import com.ridecomp.feature.training.viewmodel.WorkoutEditorArgs
import com.ridecomp.feature.training.viewmodel.WorkoutEditorEffect
import com.ridecomp.feature.training.viewmodel.WorkoutEditorUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutEditorUseCases
import com.ridecomp.feature.training.viewmodel.WorkoutEditorViewModel
import com.ridecomp.feature.training.viewmodel.WorkoutListUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutsEffect
import com.ridecomp.feature.training.viewmodel.WorkoutsUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutsViewModel
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModelsTest {
    private val repository = FakeWorkoutRepository()
    private val profiles = FakeProfileRepository(RiderProfile(hrMaxBpm = 200, ftpW = 250))
    private val settings = FakeSettingsRepository()
    private val step = WorkoutStep(StepKind.WORK, StepEnd.Time(600), StepTarget.None)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun editor(
        args: WorkoutEditorArgs = WorkoutEditorArgs(),
        repository: WorkoutRepository = this.repository,
    ) = WorkoutEditorViewModel(
        args,
        WorkoutEditorUseCases(
            GetWorkoutUseCase(repository),
            SaveWorkoutUseCase(repository),
            PrepareWorkoutUseCase(repository, SaveWorkoutUseCase(repository)),
            DeleteWorkoutUseCase(repository),
            ObserveProfileUseCase(profiles),
            ObserveRideSettingsUseCase(settings),
        ),
        WorkoutDisplayUseCases(SummarizeWorkoutUseCase(), ListZoneTargetsUseCase()),
    )

    private suspend fun saved(): Long =
        repository.save(Workout(name = "Tempo", items = listOf(WorkoutItem.Single(step), WorkoutItem.Single(step))))

    @Test
    fun `the list shows own workouts, templates and the coach's suggestion`() = runTest {
        saved()
        val plans = FakeDailyPlanRepository()
        val calendar = TrainingCalendar(FakeClock()) { ZoneOffset.UTC }
        plans.save(DailyPlan(1, calendar.today(), TrainingDayType.INTERVAL, 3_300, null, calendar.nowMs()))
        val viewModel = WorkoutsViewModel(
            ObserveWorkoutsUseCase(repository),
            ObserveProfileUseCase(profiles),
            ObserveRideSettingsUseCase(settings),
            SuggestWorkoutUseCase(
                ObserveProfileChoiceUseCase(FakeActivityProfileRepository(), FakeBikeRepository()),
                plans,
                calendar,
            ),
            SummarizeWorkoutUseCase(),
            PrepareWorkoutUseCase(repository, SaveWorkoutUseCase(repository)),
        )

        viewModel.onEvent(WorkoutsUiEvent.Refresh)
        val state = viewModel.uiState.value
        assertEquals(listOf("Tempo"), state.workouts.map { it.workout.name })
        assertEquals(BuiltInWorkout.entries, state.templates.map { it.template })
        assertEquals(BuiltInWorkout.VO2_4X4, state.suggestion?.template)
        assertTrue(state.isLoaded)

        viewModel.effects.test {
            viewModel.onEvent(WorkoutsUiEvent.RideTemplate(BuiltInWorkout.VO2_4X4, "4x4"))
            viewModel.onEvent(WorkoutsUiEvent.RideTemplate(BuiltInWorkout.VO2_4X4, "4x4"))
            val copy = repository.workouts.value.single { it.name == "4x4" }
            assertEquals(WorkoutsEffect.Ride(copy.id), awaitItem())
            expectNoEvents()

            // Back on the list later: the same copy is ridden again.
            viewModel.onEvent(WorkoutsUiEvent.Refresh)
            viewModel.onEvent(WorkoutsUiEvent.RideTemplate(BuiltInWorkout.VO2_4X4, "4x4"))
            assertEquals(WorkoutsEffect.Ride(copy.id), awaitItem())
        }
        assertEquals(2, repository.workouts.value.size)

        plans.save(DailyPlan(1, calendar.today(), TrainingDayType.REST, 0, null, calendar.nowMs()))
        viewModel.onEvent(WorkoutsUiEvent.Refresh)
        assertNull(viewModel.uiState.value.suggestion)
    }

    @Test
    fun `a template opens as an unchanged copy and saves as a new workout`() = runTest {
        val viewModel = editor(WorkoutEditorArgs(template = BuiltInWorkout.VO2_4X4, templateName = "4x4"))
        assertEquals("4x4", viewModel.uiState.value.name)
        assertFalse(viewModel.uiState.value.isChanged)

        viewModel.effects.test {
            viewModel.onEvent(WorkoutEditorUiEvent.Save)
            assertEquals(WorkoutEditorEffect.Close, awaitItem())
        }
        assertEquals("4x4", repository.workouts.value.single().name)
    }

    @Test
    fun `a new step is typed in the sheet, checked and appended`() = runTest {
        val viewModel = editor()
        viewModel.onEvent(WorkoutEditorUiEvent.AddStep)
        val draft = assertNotNull(viewModel.uiState.value.editing).draft
        viewModel.onEvent(StepSheetUiEvent.DraftChanged(draft.copy(targetType = TargetType.POWER)))
        viewModel.onEvent(StepSheetUiEvent.SaveStep)
        assertEquals(setOf(DraftError.TARGET), viewModel.uiState.value.editing?.draft?.errors)

        viewModel.onEvent(
            StepSheetUiEvent.DraftChanged(
                draft.copy(targetType = TargetType.POWER, targetMin = "230", targetMax = "250"),
            ),
        )
        viewModel.onEvent(StepSheetUiEvent.SaveStep)

        val state = viewModel.uiState.value
        assertNull(state.editing)
        assertEquals(
            listOf<WorkoutItem>(
                WorkoutItem.Single(WorkoutStep(StepKind.WORK, StepEnd.Time(300), StepTarget.Power(230, 250))),
            ),
            state.items.toList(),
        )
    }

    @Test
    fun `blocks can be added, reordered, repeated and joined`() = runTest {
        val viewModel = editor(WorkoutEditorArgs(workoutId = saved()))
        viewModel.onEvent(WorkoutListUiEvent.AddBlock)
        viewModel.onEvent(WorkoutListUiEvent.MoveItem(from = 2, to = 0))
        viewModel.onEvent(WorkoutListUiEvent.ChangeRepeat(item = 0, delta = 1))
        viewModel.onEvent(WorkoutListUiEvent.MoveStepInBlock(item = 0, from = 0, to = 1))
        val block = viewModel.uiState.value.items[0] as WorkoutItem.Repeat
        assertEquals(3, block.count)
        assertEquals(StepKind.RECOVERY, block.steps[0].kind)
        assertEquals(8, viewModel.uiState.value.totals.stepCount)

        viewModel.onEvent(WorkoutEditorUiEvent.EditStep(StepRef(1)))
        assertEquals(true, viewModel.uiState.value.editing?.canJoinBlock)
        viewModel.onEvent(StepSheetUiEvent.JoinBlock)
        assertEquals(3, (viewModel.uiState.value.items[0] as WorkoutItem.Repeat).steps.size)

        viewModel.onEvent(WorkoutEditorUiEvent.EditStep(StepRef(0, 2)))
        viewModel.onEvent(StepSheetUiEvent.LeaveBlock)
        viewModel.onEvent(WorkoutEditorUiEvent.EditStep(StepRef(1)))
        viewModel.onEvent(StepSheetUiEvent.DeleteStep)
        assertEquals(2, viewModel.uiState.value.items.size)
    }

    @Test
    fun `riding from the editor saves changes first and leaves once`() = runTest {
        val id = saved()
        val viewModel = editor(WorkoutEditorArgs(workoutId = id))
        viewModel.onEvent(WorkoutEditorUiEvent.NameChanged("Harder"))
        viewModel.effects.test {
            viewModel.onEvent(WorkoutEditorUiEvent.Ride)
            viewModel.onEvent(WorkoutEditorUiEvent.Ride)
            assertEquals(WorkoutEditorEffect.Ride(id), awaitItem())
            expectNoEvents()
        }
        assertEquals("Harder", repository.workouts.value.single().name)

        val empty = editor()
        empty.onEvent(WorkoutEditorUiEvent.Ride)
        assertEquals(setOf(WorkoutIssue.EMPTY, WorkoutIssue.BLANK_NAME), empty.uiState.value.issues)
    }

    @Test
    fun `an invalid workout shows why and stays open`() = runTest {
        val viewModel = editor()
        viewModel.onEvent(WorkoutEditorUiEvent.Save)
        assertEquals(setOf(WorkoutIssue.EMPTY, WorkoutIssue.BLANK_NAME), viewModel.uiState.value.issues)
        assertFalse(viewModel.uiState.value.isBusy)

        viewModel.onEvent(WorkoutEditorUiEvent.NameChanged("x".repeat(WorkoutConfig.MAX_NAME_LENGTH + 5)))
        assertEquals(WorkoutConfig.MAX_NAME_LENGTH, viewModel.uiState.value.name.length)
        assertTrue(viewModel.uiState.value.issues.isEmpty())
    }

    @Test
    fun `leaving asks only when something changed`() = runTest {
        val viewModel = editor(WorkoutEditorArgs(workoutId = saved()))
        viewModel.onEvent(WorkoutEditorUiEvent.NameChanged("Other"))
        viewModel.onEvent(WorkoutEditorUiEvent.Back)
        assertEquals(WorkoutDialog.DISCARD, viewModel.uiState.value.dialog)

        viewModel.onEvent(WorkoutEditorUiEvent.DismissDialog)
        viewModel.onEvent(WorkoutEditorUiEvent.NameChanged("Tempo"))
        viewModel.effects.test {
            viewModel.onEvent(WorkoutEditorUiEvent.Back)
            assertEquals(WorkoutEditorEffect.Close, awaitItem())
        }
        assertEquals("Tempo", repository.workouts.value.single().name)
    }

    @Test
    fun `zones follow the profile while the editor stays open`() = runTest {
        val viewModel = editor()
        viewModel.onEvent(WorkoutEditorUiEvent.NameChanged("Tempo"))
        profiles.save(RiderProfile(hrMaxBpm = 190, ftpW = 300))
        assertEquals(300, viewModel.uiState.value.zones.ftpW)
        assertEquals(ListZoneTargetsUseCase()(190, 300), viewModel.uiState.value.zoneTargets)
        assertEquals("Tempo", viewModel.uiState.value.name)
    }

    /** Holds every write until [gate] opens, like a slow phone. */
    private class SlowRepository(private val real: WorkoutRepository, private val gate: CompletableDeferred<Unit>) :
        WorkoutRepository by real {
        override suspend fun save(workout: Workout): Long {
            gate.await()
            return real.save(workout)
        }

        override suspend fun delete(id: Long) {
            gate.await()
            real.delete(id)
        }
    }

    @Test
    fun `nothing changes while saving`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = editor(WorkoutEditorArgs(workoutId = saved()), SlowRepository(repository, gate))
        viewModel.effects.test {
            viewModel.onEvent(WorkoutEditorUiEvent.Save)
            viewModel.onEvent(WorkoutEditorUiEvent.NameChanged("Too late"))
            viewModel.onEvent(WorkoutEditorUiEvent.Back)
            assertEquals("Tempo", viewModel.uiState.value.name)
            assertNull(viewModel.uiState.value.dialog)
            expectNoEvents()
            gate.complete(Unit)
            assertEquals(WorkoutEditorEffect.Close, awaitItem())
        }
    }

    @Test
    fun `saving during a delete does not bring the workout back`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val viewModel = editor(WorkoutEditorArgs(workoutId = saved()), SlowRepository(repository, gate))
        viewModel.onEvent(WorkoutEditorUiEvent.AskDelete)
        viewModel.onEvent(WorkoutEditorUiEvent.ConfirmDialog)
        viewModel.onEvent(WorkoutEditorUiEvent.Save)
        gate.complete(Unit)
        assertTrue(repository.workouts.value.isEmpty())
    }

    @Test
    fun `a double tap closes the editor only once`() = runTest {
        val viewModel = editor()
        viewModel.effects.test {
            viewModel.onEvent(WorkoutEditorUiEvent.Back)
            viewModel.onEvent(WorkoutEditorUiEvent.Back)
            assertEquals(WorkoutEditorEffect.Close, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `deleting asks first, and a missing workout closes the editor`() = runTest {
        val id = saved()
        val viewModel = editor(WorkoutEditorArgs(workoutId = id))
        viewModel.onEvent(WorkoutEditorUiEvent.AskDelete)
        assertEquals(1, repository.workouts.value.size)
        viewModel.effects.test {
            viewModel.onEvent(WorkoutEditorUiEvent.ConfirmDialog)
            assertEquals(WorkoutEditorEffect.Close, awaitItem())
        }
        assertTrue(repository.workouts.value.isEmpty())

        editor(WorkoutEditorArgs(workoutId = id)).effects.test {
            assertEquals(WorkoutEditorEffect.Close, awaitItem())
        }
    }
}
