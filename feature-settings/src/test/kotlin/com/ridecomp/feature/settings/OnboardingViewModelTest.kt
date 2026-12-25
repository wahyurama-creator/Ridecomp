package com.ridecomp.feature.settings

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RiderLevel
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.repository.TrainingGoalRepository
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDailyPlanRepository
import com.ridecomp.core.testing.FakeGuideRepository
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTrainingGoalRepository
import com.ridecomp.core.testing.FakeTrainingRepository
import com.ridecomp.core.usecase.CompleteOnboardingUseCase
import com.ridecomp.core.usecase.GenerateDailyPlanUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveGpsStatusUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.SelectActivityProfileUseCase
import com.ridecomp.core.usecase.SetOnboardingGoalUseCase
import com.ridecomp.core.usecase.SetRiderLevelUseCase
import com.ridecomp.core.usecase.SetTrainingGoalUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.settings.viewmodel.OnboardingEffect
import com.ridecomp.feature.settings.viewmodel.OnboardingStep
import com.ridecomp.feature.settings.viewmodel.OnboardingUiEvent
import com.ridecomp.feature.settings.viewmodel.OnboardingViewModel
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val clock = FakeClock()
    private val settings = FakeSettingsRepository()
    private val guide = FakeGuideRepository()
    private val profiles = FakeActivityProfileRepository()
    private val goals = FakeTrainingGoalRepository()
    private val dailyPlans = FakeDailyPlanRepository()

    /** The bike step comes before the goal: its bike is an MTB here. */
    private suspend fun viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        goals: TrainingGoalRepository = this.goals,
    ): OnboardingViewModel {
        val activities = FakeActivityRepository()
        return OnboardingViewModel(
            CompleteOnboardingUseCase(settings),
            ObserveGpsStatusUseCase(FakeLocationSource()),
            SetRiderLevelUseCase(guide),
            SetOnboardingGoalUseCase(
                ObserveBikeChoiceUseCase(FakeBikeRepository(listOf(Bike(id = 1, profileId = mtbId())))),
                ObserveProfileChoiceUseCase(profiles),
                SelectActivityProfileUseCase(profiles),
                SetTrainingGoalUseCase(goals, clock),
                GenerateDailyPlanUseCase(
                    profiles,
                    goals,
                    FakeTrainingRepository(activities),
                    dailyPlans,
                    activities,
                    TrainingCalendar(clock) { ZoneOffset.UTC },
                ),
            ),
            savedState,
        )
    }

    private suspend fun mtbId(): Long = profiles.observeAll().first().first { it.kind == ActivityKind.MTB }.id

    private fun OnboardingViewModel.goTo(step: OnboardingStep) {
        while (uiState.value != step) onEvent(OnboardingUiEvent.Next(uiState.value))
    }

    @Test
    fun `walks through every step and finishes`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(OnboardingUiEvent.Back)
        assertEquals(OnboardingStep.TOUR, viewModel.uiState.value)

        viewModel.goTo(OnboardingStep.READY)
        viewModel.effects.test {
            viewModel.onEvent(OnboardingUiEvent.Finished)
            assertEquals(OnboardingEffect.Done, awaitItem())
        }
        assertTrue(settings.observeOnboardingDone().first())
    }

    @Test
    fun `finishing twice leaves once`() = runTest {
        val viewModel = viewModel()
        viewModel.effects.test {
            repeat(2) { viewModel.onEvent(OnboardingUiEvent.Finished) }
            assertEquals(OnboardingEffect.Done, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `the step survives a killed process`() = runTest {
        val savedState = SavedStateHandle()
        viewModel(savedState).goTo(OnboardingStep.BIKE)

        assertEquals(OnboardingStep.BIKE, viewModel(savedState).uiState.value)
    }

    @Test
    fun `a goal that cannot be saved does not stop the rider`() = runTest {
        val broken = object : TrainingGoalRepository by goals {
            override suspend fun set(goal: TrainingGoal) = error("disk full")
        }
        val viewModel = viewModel(goals = broken)
        viewModel.goTo(OnboardingStep.GOAL)

        viewModel.onEvent(OnboardingUiEvent.SaveGoal(TrainingGoalType.ENDURANCE, null))

        assertEquals(OnboardingStep.READY, viewModel.uiState.value)
    }

    @Test
    fun `a double tap does not skip the next step`() = runTest {
        val viewModel = viewModel()
        viewModel.goTo(OnboardingStep.ABOUT)

        repeat(2) { viewModel.onEvent(OnboardingUiEvent.Skip(OnboardingStep.ABOUT)) }

        assertEquals(OnboardingStep.BIKE, viewModel.uiState.value)
    }

    @Test
    fun `about, bike and goal can be skipped without saving, permissions cannot`() = runTest {
        val viewModel = viewModel()
        viewModel.goTo(OnboardingStep.PERMISSIONS)
        viewModel.onEvent(OnboardingUiEvent.Skip(OnboardingStep.PERMISSIONS))
        assertEquals(OnboardingStep.PERMISSIONS, viewModel.uiState.value)

        viewModel.goTo(OnboardingStep.ABOUT)
        listOf(OnboardingStep.ABOUT, OnboardingStep.BIKE, OnboardingStep.GOAL).forEach {
            viewModel.onEvent(OnboardingUiEvent.Skip(it))
        }

        assertEquals(OnboardingStep.READY, viewModel.uiState.value)
        assertNull(guide.state.value.level)
        assertNull(goals.get(mtbId()))
        assertTrue(dailyPlans.plans.value.isEmpty())
    }

    @Test
    fun `the level is stored`() = runTest {
        viewModel().onEvent(OnboardingUiEvent.SaveLevel(RiderLevel.EXPERIENCED))

        assertEquals(RiderLevel.EXPERIENCED, guide.state.value.level)
    }

    @Test
    fun `the goal goes to the type of the saved bike, with a plan for today`() = runTest {
        val viewModel = viewModel()
        viewModel.goTo(OnboardingStep.GOAL)

        viewModel.onEvent(OnboardingUiEvent.SaveGoal(TrainingGoalType.PERFORMANCE, null))

        assertEquals(OnboardingStep.READY, viewModel.uiState.value)
        assertEquals(TrainingGoalType.PERFORMANCE, goals.get(mtbId())?.goal)
        assertEquals(mtbId(), ObserveProfileChoiceUseCase(profiles)().first().selected?.id)
        assertTrue(dailyPlans.plans.value.keys.all { (profileId, _) -> profileId == mtbId() })
        assertEquals(2, dailyPlans.plans.value.size)
    }
}
