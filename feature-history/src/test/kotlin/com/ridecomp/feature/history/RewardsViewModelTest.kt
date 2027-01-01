package com.ridecomp.feature.history

import app.cash.turbine.test
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.BadgeBook
import com.ridecomp.core.usecase.GetRideRewardsUseCase
import com.ridecomp.core.usecase.MarkRewardsShownUseCase
import com.ridecomp.core.usecase.MissionReward
import com.ridecomp.core.usecase.ObserveBadgesUseCase
import com.ridecomp.core.usecase.ObserveEventsUseCase
import com.ridecomp.core.usecase.OpenBadgesUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.history.viewmodel.RewardPage
import com.ridecomp.feature.history.viewmodel.RewardsEffect
import com.ridecomp.feature.history.viewmodel.RewardsUiEvent
import com.ridecomp.feature.history.viewmodel.RewardsViewModel
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** The pages after a ride (T39.4). */
@OptIn(ExperimentalCoroutinesApi::class)
class RewardsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val activities = FakeActivityRepository()
    private val badges = FakeBadgeRepository(activities)

    /** Not New Year's Day: that has a badge of its own. */
    private val clock = FakeClock(FakeClock.DEFAULT_START_MS + 5.days.inWholeMilliseconds)
    private val calendar = TrainingCalendar(clock)
    private val events = FakeEvents(calendar).book
    private val book =
        BadgeBook(badges, events, FakeCities(calendar).book, calendar, TestDispatcherProvider(dispatcher))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun savedRide(km: Double): Long {
        val id = activities.create(NewActivity("u1", "Ride", clock.nowMs()))
        activities.finish(id, "Ride", RideTotals(distanceM = km * 1_000), clock.nowMs() + 1_000)
        activities.analyzedVersions[id] = 1
        book.update()
        return id
    }

    private fun viewModel(rideId: Long?, streakMarks: BadgeRepository = badges) = RewardsViewModel(
        rideId,
        GetRideRewardsUseCase(
            ObserveBadgesUseCase(
                badges,
                FakeBikeRepository(),
                ObserveEventsUseCase(events, calendar, TestDispatcherProvider(dispatcher)),
                FakeCities(calendar).book,
                calendar,
                TestDispatcherProvider(dispatcher),
            ),
            book,
            badges,
        ),
        OpenBadgesUseCase(badges, clock),
        MarkRewardsShownUseCase(streakMarks, book),
    )

    private val RewardsViewModel.badgesOnPage: List<String>
        get() = assertIs<RewardPage.Badges>(uiState.value.page).slots.map { it.group.id(it.key) }

    @Test
    fun `the streak comes first, then up to three badges one by one`() = runTest(dispatcher) {
        book.update()
        // 10 km and the first ride.
        val viewModel = viewModel(savedRide(km = 12.0))
        assertIs<RewardPage.Streak>(viewModel.uiState.value.page)
        assertNotNull(badges.streakShown)

        viewModel.onEvent(RewardsUiEvent.Next)
        assertEquals(1, viewModel.badgesOnPage.size)
        assertFalse(viewModel.uiState.value.isOpen)
        viewModel.onEvent(RewardsUiEvent.Open)
        assertTrue(viewModel.uiState.value.isOpen)
        assertEquals(1, badges.stored.values.count { it.openedAtMs != null })

        viewModel.onEvent(RewardsUiEvent.Next)
        assertFalse(viewModel.uiState.value.isOpen)
        viewModel.effects.test {
            viewModel.onEvent(RewardsUiEvent.Next)
            assertEquals(RewardsEffect.Done, awaitItem())

            // A double tap would close the page below it too.
            viewModel.onEvent(RewardsUiEvent.Next)
            expectNoEvents()
        }
        assertEquals(1, badges.stored.values.count { it.openedAtMs == null })
    }

    @Test
    fun `a mission that is done comes after the streak, and only once`() = runTest(dispatcher) {
        badges.saveMissions(MissionLog(done = 1))
        book.update()
        book.pickMission(calendar.weekStart(), Mission(MissionKind.RIDES, 1))
        val ride = savedRide(km = 5.0)

        val viewModel = viewModel(ride)
        viewModel.onEvent(RewardsUiEvent.Next)

        val page = assertIs<RewardPage.Mission>(viewModel.uiState.value.page)
        assertEquals(MissionReward(Mission(MissionKind.RIDES, 1), 1.0, done = 2, next = 5), page.reward)
        viewModel.onEvent(RewardsUiEvent.Next)
        assertEquals(listOf("rides:1"), viewModel.badgesOnPage)
        assertIs<RewardPage.Badges>(viewModel(ride).uiState.value.page)
    }

    @Test
    fun `a mission with a badge of its own has no page beside it`() = runTest(dispatcher) {
        book.update()
        book.pickMission(calendar.weekStart(), Mission(MissionKind.RIDES, 1))

        val viewModel = viewModel(savedRide(km = 5.0))

        assertEquals(1, viewModel.uiState.value.mission?.done)
        assertTrue(viewModel.uiState.value.pages.none { it is RewardPage.Mission })
        val shown = viewModel.uiState.value.pages.filterIsInstance<RewardPage.Badges>().flatMap { it.slots }
        assertEquals(1, shown.count { it.group == BadgeGroup.MISSION })
    }

    @Test
    fun `more than three badges are opened together`() = runTest(dispatcher) {
        book.update()
        // 10, 25 and 50 km, the first ride and the first stamp.
        val viewModel = viewModel(savedRide(km = 60.0))

        viewModel.onEvent(RewardsUiEvent.Next)

        assertEquals(
            setOf("longest:10", "longest:25", "longest:50", "rides:1", "stamp:banda_aceh"),
            viewModel.badgesOnPage.toSet(),
        )
        viewModel.onEvent(RewardsUiEvent.Open)
        assertTrue(badges.stored.values.all { it.openedAtMs != null })
    }

    @Test
    fun `from the badge page only the badges come, without the streak`() = runTest(dispatcher) {
        badges.add(
            listOf(
                EarnedBadge("rides:1", 1, rideId = 7, openedAtMs = null),
                EarnedBadge("longest:10", 2, rideId = 8, openedAtMs = 3),
            ),
        )

        val viewModel = viewModel(rideId = null)

        assertEquals(listOf(BadgeGroup.RIDES.id(1)), viewModel.badgesOnPage)
        assertNull(badges.streakShown)
    }

    @Test
    fun `with nothing left to show the page closes`() = runTest(dispatcher) {
        viewModel(rideId = null).effects.test { assertEquals(RewardsEffect.Done, awaitItem()) }
    }

    @Test
    fun `a full phone still shows the streak and the badges`() = runTest(dispatcher) {
        book.update()
        val full = object : BadgeRepository by badges {
            override suspend fun markStreakShown(monday: LocalDate) = error("no room")
        }

        val viewModel = viewModel(savedRide(km = 12.0), streakMarks = full)

        assertIs<RewardPage.Streak>(viewModel.uiState.value.page)
        viewModel.onEvent(RewardsUiEvent.Next)
        assertEquals(1, viewModel.badgesOnPage.size)
    }

    @Test
    fun `a damaged database closes the page instead of the app`() = runTest(dispatcher) {
        badges.beforeRead = { error("damaged") }

        viewModel(rideId = null).effects.test { assertEquals(RewardsEffect.Done, awaitItem()) }
    }
}
