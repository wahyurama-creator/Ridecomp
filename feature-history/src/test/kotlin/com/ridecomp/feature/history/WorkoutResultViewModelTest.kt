package com.ridecomp.feature.history

import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.LapTrigger
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.LoadWorkoutResultUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.feature.history.viewmodel.WorkoutResultViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutResultViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = FakeActivityRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(id: Long) = WorkoutResultViewModel(
        id,
        ObserveActivityUseCase(repository),
        LoadWorkoutResultUseCase(repository),
        ObserveRideSettingsUseCase(FakeSettingsRepository()),
        TestDispatcherProvider(dispatcher),
    )

    @Test
    fun `the result of the ride is shown`() = runTest {
        val step = WorkoutStep(StepKind.WORK, StepEnd.Time(4), StepTarget.HeartRate(140, 160))
        val workout = Workout(name = "Tempo", items = listOf(WorkoutItem.Single(step)))
        val id = repository.create(NewActivity("u", "Ride", 0, workout = workout))
        repository.saveLap(id, Lap(0, 0, 4_000, 30.0, 4, 8.0, 9.0, 0.0, LapTrigger.TIME))
        repository.appendSamples(id, (1..4).map { RideSample(it * 1_000L, heartRateBpm = if (it == 1) 120 else 150) })

        val state = viewModel(id).uiState.value

        assertEquals("Ride", state.activity?.name)
        assertEquals(75, state.result?.seconds?.percent)
        assertEquals(142.5, state.result?.steps?.single()?.actual)
    }

    @Test
    fun `a ride without a workout ends in the empty state`() = runTest {
        val state = viewModel(repository.create(NewActivity("u", "Ride", 0))).uiState.value

        assertTrue(state.isLoaded)
        assertNull(state.result)
    }
}
