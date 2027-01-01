package com.ridecomp.feature.history

import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.BadgeBook
import com.ridecomp.core.usecase.ObserveBadgesUseCase
import com.ridecomp.core.usecase.ObserveEventsUseCase
import com.ridecomp.core.usecase.PickMissionUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

    private val calendar = TrainingCalendar(FakeClock())
    private val events = FakeEvents(calendar).book
    private val cities = FakeCities(calendar).book
    private val dispatchers = TestDispatcherProvider(dispatcher)

    private fun viewModel(badges: BadgeRepository) = BadgesViewModel(
        ObserveBadgesUseCase(
            badges,
            FakeBikeRepository(),
            ObserveEventsUseCase(events, calendar, dispatchers),
            cities,
            calendar,
            dispatchers,
        ),
        PickMissionUseCase(BadgeBook(badges, events, cities, calendar, dispatchers)),
    )

    @Test
    fun `the picked mission is shown, and a full phone does not stop the app`() = runTest(dispatcher) {
        val badges = FakeBadgeRepository()
        val full = object : BadgeRepository by badges {
            override suspend fun saveMissions(log: MissionLog) = error("no room")
        }
        val mission = Mission(MissionKind.RIDES, 2)

        viewModel(full).pickMission(calendar.weekStart(), mission)
        assertNull(badges.observeMissions().first().picked)

        val viewModel = viewModel(badges)
        val screen = launch { viewModel.overview.collect {} }
        viewModel.pickMission(calendar.weekStart(), mission)
        assertEquals(mission, viewModel.overview.value?.mission?.picked?.mission)
        screen.cancel()
    }

    @Test
    fun `nothing is read once no badge is on screen`() = runTest(dispatcher) {
        var reads = 0
        val badges = FakeBadgeRepository().apply { beforeRead = { reads++ } }
        val viewModel = viewModel(badges)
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
