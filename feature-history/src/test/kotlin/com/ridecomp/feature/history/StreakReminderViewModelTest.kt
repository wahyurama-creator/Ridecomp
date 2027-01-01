package com.ridecomp.feature.history

import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeStreakReminderScheduler
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.GetWeekStreakUseCase
import com.ridecomp.core.usecase.ObserveStreakReminderUseCase
import com.ridecomp.core.usecase.RearmStreakReminderUseCase
import com.ridecomp.core.usecase.SetStreakReminderUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.history.viewmodel.StreakReminderUiEvent
import com.ridecomp.feature.history.viewmodel.StreakReminderViewModel
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** The switch in the streak sheet (T39.12). */
@OptIn(ExperimentalCoroutinesApi::class)
class StreakReminderViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val activities = FakeActivityRepository()
    private val badges = FakeBadgeRepository(activities)
    private val scheduler = FakeStreakReminderScheduler()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): StreakReminderViewModel {
        val calendar = TrainingCalendar(FakeClock(ms("2027-02-17"))) { ZoneOffset.UTC }
        val streak = GetWeekStreakUseCase(activities, calendar, TestDispatcherProvider(dispatcher))
        return StreakReminderViewModel(
            ObserveStreakReminderUseCase(badges),
            SetStreakReminderUseCase(badges, RearmStreakReminderUseCase(badges, streak, calendar, scheduler)),
        )
    }

    private fun ms(date: String) = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun ride(id: Long, date: String) {
        val totals = RideTotals(distanceM = 12_000.0)
        activities.put(Activity(id, "u$id", "Ride", ActivityStatus.FINISHED, ms(date), ms(date) + 1, totals, ms(date)))
    }

    @Test
    fun `it starts on, and off takes the alarm away`() = runTest(dispatcher) {
        ride(1, "2027-02-03")
        ride(2, "2027-02-10")
        val viewModel = viewModel()
        assertEquals(true, viewModel.uiState.value.isOn)

        viewModel.onEvent(StreakReminderUiEvent.Switched(isOn = true))
        assertNotNull(scheduler.scheduledAtMs)

        viewModel.onEvent(StreakReminderUiEvent.Switched(isOn = false))
        assertEquals(false, viewModel.uiState.value.isOn)
        assertNull(scheduler.scheduledAtMs)
    }

    @Test
    fun `it opens as the rider left it`() = runTest(dispatcher) {
        badges.isReminderOn.value = false

        assertEquals(false, viewModel().uiState.value.isOn)
    }
}
