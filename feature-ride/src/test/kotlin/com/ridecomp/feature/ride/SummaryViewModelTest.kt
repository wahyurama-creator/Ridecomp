package com.ridecomp.feature.ride

import app.cash.turbine.test
import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.ActivityRoutePreviewRepository
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.RoutePoint
import com.ridecomp.core.source.RideController
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.usecase.ContinueFinishedRideUseCase
import com.ridecomp.core.usecase.GetBikeUseCase
import com.ridecomp.core.usecase.LoadRoutePreviewUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.PerformRideActionUseCase
import com.ridecomp.core.usecase.RenameActivityUseCase
import com.ridecomp.core.usecase.SaveBikeUseCase
import com.ridecomp.feature.ride.viewmodel.SummaryEffect
import com.ridecomp.feature.ride.viewmodel.SummaryUiEvent
import com.ridecomp.feature.ride.viewmodel.SummaryUseCases
import com.ridecomp.feature.ride.viewmodel.SummaryViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** The summary page: save, continue (T37.2). */
@OptIn(ExperimentalCoroutinesApi::class)
class SummaryViewModelTest {
    private val controller = FakeRideController()
    private val repository = FakeActivityRepository()
    private val settings = FakeSettingsRepository()
    private val bikes = FakeBikeRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun summaryViewModel(id: Long, continuing: RideController = controller) = SummaryViewModel(
        ObserveLiveRideUseCase(controller),
        ObserveActivityUseCase(repository),
        ObserveRideSettingsUseCase(settings),
        LoadRoutePreviewUseCase(
            object : ActivityRoutePreviewRepository {
                override suspend fun getRoutePreview(activityId: Long, maxPoints: Int) =
                    if (activityId == id) listOf(RoutePoint(-6.9, 107.6), RoutePoint(-6.8, 107.7)) else emptyList()
            },
        ),
        SummaryUseCases(
            RenameActivityUseCase(repository),
            PerformRideActionUseCase(controller),
            ContinueFinishedRideUseCase(continuing),
            GetBikeUseCase(bikes),
            SaveBikeUseCase(bikes),
        ),
    )

    /** A ride on the summary page. */
    private suspend fun finishedRide(): Long {
        val id = repository.create(NewActivity("u", "Morning ride", 0))
        controller.activityId.value = id
        controller.live.value = LiveRide(status = RideStatus.FINISHED)
        return id
    }

    @Test
    fun `summary renames before saving`() = runTest {
        val id = repository.create(NewActivity("u", "Morning ride", 0))
        controller.activityId.value = id
        val viewModel = summaryViewModel(id)
        assertEquals("Morning ride", viewModel.uiState.value.name)
        assertEquals(2, viewModel.uiState.value.points?.size)

        viewModel.effects.test {
            viewModel.onEvent(SummaryUiEvent.NameChanged("Kaliurang"))
            viewModel.onEvent(SummaryUiEvent.Save)
            assertEquals(SummaryEffect.Saved(id), awaitItem())
        }
        assertEquals("Kaliurang", repository.get(id)?.name)
        assertEquals(listOf("SAVE"), controller.commands)
        assertEquals(ActivityStatus.RECORDING, repository.get(id)?.status)
    }

    @Test
    fun `the measured wheel size goes to the bike of the ride only when the rider asks for it`() = runTest {
        bikes.save(Bike(name = "MTB", profileId = 3, weightKg = 13.5, wheelCircumferenceMm = 2_200))
        val id = repository.create(NewActivity("u", "Morning ride", 0, bikeId = 2))
        controller.activityId.value = id
        controller.live.value = LiveRide(status = RideStatus.FINISHED, suggestedWheelMm = 2_273)
        val viewModel = summaryViewModel(id)
        assertEquals(2_200, viewModel.uiState.value.bike?.wheelCircumferenceMm)
        assertEquals(2_200, bikes.get(2)?.wheelCircumferenceMm)

        viewModel.onEvent(SummaryUiEvent.UseMeasuredWheel)

        val fixed = Bike(2, "MTB", 3, weightKg = 13.5, wheelCircumferenceMm = 2_273)
        assertEquals(listOf(fixed, fixed), listOf(viewModel.uiState.value.bike, bikes.get(2)))
        assertEquals(ProfileDefaults.WHEEL_CIRCUMFERENCE_MM, bikes.get(1)?.wheelCircumferenceMm)
    }

    @Test
    fun `a ride without a bike or a measured wheel changes nothing`() = runTest {
        val viewModel = summaryViewModel(finishedRide())

        viewModel.onEvent(SummaryUiEvent.UseMeasuredWheel)

        assertNull(viewModel.uiState.value.bike)
        assertEquals(ProfileDefaults.WHEEL_CIRCUMFERENCE_MM, bikes.get(1)?.wheelCircumferenceMm)
    }

    @Test
    fun `continuing from the summary keeps the typed name and opens the ride once it records`() = runTest {
        val id = finishedRide()
        val viewModel = summaryViewModel(id)

        viewModel.effects.test {
            viewModel.onEvent(SummaryUiEvent.NameChanged("Kaliurang"))
            viewModel.onEvent(SummaryUiEvent.Continue)
            assertTrue(viewModel.uiState.value.isWorking)
            expectNoEvents()

            controller.live.value = LiveRide(status = RideStatus.RECORDING)
            assertEquals(SummaryEffect.Continued, awaitItem())
        }
        assertEquals("Kaliurang", repository.get(id)?.name)
        assertEquals(listOf("${FakeRideController.RESUME_PREFIX}$id", "RESUME"), controller.commands)
    }

    @Test
    fun `a ride that does not continue in time stays on the summary with a message`() = runTest {
        val viewModel = summaryViewModel(finishedRide())

        viewModel.onEvent(SummaryUiEvent.Continue)
        advanceTimeBy(RecordingConfig.CONTINUE_TIMEOUT_MS + 1)

        assertFalse(viewModel.uiState.value.isWorking)
        assertTrue(viewModel.uiState.value.hasContinueFailed)
    }

    @Test
    fun `a broken database is reported at once and the ride is not touched`() = runTest {
        val viewModel = summaryViewModel(finishedRide())
        repository.isFailing = true

        viewModel.onEvent(SummaryUiEvent.Continue)

        assertTrue(viewModel.uiState.value.hasContinueFailed)
        assertTrue(controller.commands.isEmpty())
    }

    @Test
    fun `a service that cannot start is reported, not thrown`() = runTest {
        val broken = object : RideController by controller {
            override fun resumeRecovered(activityId: Long) = error("simulated start failure")
        }
        val viewModel = summaryViewModel(finishedRide(), broken)

        viewModel.onEvent(SummaryUiEvent.Continue)

        assertTrue(viewModel.uiState.value.hasContinueFailed)
        assertFalse(viewModel.uiState.value.isWorking)
    }
}
