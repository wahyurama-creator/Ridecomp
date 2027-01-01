package com.ridecomp.feature.history

import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.ObserveBadgesUseCase
import com.ridecomp.core.usecase.ObserveEventsUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class BadgesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `nothing is read once no badge is on screen`() = runTest(dispatcher) {
        var reads = 0
        val calendar = TrainingCalendar(FakeClock())
        val badges = FakeBadgeRepository().apply { beforeRead = { reads++ } }
        val viewModel = BadgesViewModel(
            ObserveBadgesUseCase(
                badges,
                FakeBikeRepository(),
                ObserveEventsUseCase(FakeEvents(calendar).book, calendar, TestDispatcherProvider(dispatcher)),
                FakeCities(calendar).book,
                calendar,
                TestDispatcherProvider(dispatcher),
            ),
        )
        val screen = launch { viewModel.overview.collect {} }
        badges.add(listOf(EarnedBadge("rides:1", FakeClock.DEFAULT_START_MS, rideId = null, openedAtMs = null)))
        val whileShown = reads
        assertEquals(2, whileShown)

        // Home behind the ride screen: a recording changes the database every few seconds.
        screen.cancel()
        advanceTimeBy(10_000)
        badges.add(listOf(EarnedBadge("rides:10", FakeClock.DEFAULT_START_MS, rideId = null, openedAtMs = null)))

        assertEquals(whileShown, reads)
    }
}
