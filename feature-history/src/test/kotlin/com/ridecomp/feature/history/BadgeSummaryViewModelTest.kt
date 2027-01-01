package com.ridecomp.feature.history

import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.usecase.MarkBadgeSummaryShownUseCase
import com.ridecomp.core.usecase.ObserveBadgeSummaryDueUseCase
import com.ridecomp.feature.history.viewmodel.BadgeSummaryViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** "Kamu sudah punya 14 badge", once after the update (T39.4). */
@OptIn(ExperimentalCoroutinesApi::class)
class BadgeSummaryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val badges = FakeBadgeRepository()
    private val rides = FakeRideController()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        BadgeSummaryViewModel(ObserveBadgeSummaryDueUseCase(badges, rides), MarkBadgeSummaryShownUseCase(badges))

    @Test
    fun `due until it was shown, also for the next start`() = runTest(dispatcher) {
        badges.markStarted(isSummaryDue = true)
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.isDue.collect {} }
        assertEquals(true, viewModel.isDue.value)

        viewModel.onShown()

        assertEquals(false, viewModel.isDue.value)
        val next = viewModel()
        backgroundScope.launch { next.isDue.collect {} }
        assertEquals(false, next.isDue.value)
    }

    @Test
    fun `back on Home it does not open again`() = runTest(dispatcher) {
        badges.markStarted(isSummaryDue = true)
        val viewModel = viewModel()
        val home = launch { viewModel.isDue.collect {} }
        assertEquals(true, viewModel.isDue.value)
        // Home is gone before the database has answered.
        home.cancel()
        viewModel.onShown()

        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { viewModel.isDue.toList(seen) }

        assertEquals(listOf(false), seen)
    }

    @Test
    fun `it waits for the end of a ride`() = runTest(dispatcher) {
        badges.markStarted(isSummaryDue = true)
        rides.live.value = LiveRide(status = RideStatus.RECORDING)
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.isDue.collect {} }
        assertEquals(false, viewModel.isDue.value)

        rides.live.value = LiveRide()

        assertEquals(true, viewModel.isDue.value)
    }
}
