package com.ridecomp.core.usecase

import com.ridecomp.core.engine.training.DailyTraining
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.core.model.ActivityProfile
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDailyPlanRepository
import com.ridecomp.core.testing.FakeTrainingGoalRepository
import com.ridecomp.core.testing.FakeTrainingRepository
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

class GenerateDailyPlanUseCaseTest {
    private val dispatcher = StandardTestDispatcher()

    /** A Wednesday, not the scheduled rest day. */
    private val clock =
        FakeClock(nowMs = LocalDate.of(2026, 12, 9).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    private val calendar = TrainingCalendar(clock) { ZoneOffset.UTC }
    private val activities = FakeActivityRepository()
    private val training = FakeTrainingRepository(activities)
    private val profiles =
        FakeActivityProfileRepository(seed = listOf(ActivityProfile(id = 1, kind = ActivityKind.ROAD)))
    private val goals = FakeTrainingGoalRepository()
    private val dailyPlans = FakeDailyPlanRepository()
    private val useCase = GenerateDailyPlanUseCase(
        profiles,
        goals,
        training,
        dailyPlans,
        activities,
        calendar,
    )

    @Test
    fun `profiles without a goal are skipped`() = runTest(dispatcher) {
        useCase()

        assertNull(dailyPlans.get(1, calendar.today()))
    }

    @Test
    fun `a goal set profile gets today and tomorrow's plan`() = runTest(dispatcher) {
        goals.set(TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.WEIGHT_LOSS))

        useCase()

        val today = dailyPlans.get(1, calendar.today())
        val tomorrow = dailyPlans.get(1, calendar.today().plusDays(1))
        assertEquals(TrainingDayType.EASY, today?.dayType)
        assertEquals(PlanReason.EASY_LOW_FORM, today?.reason)
        assertEquals(TrainingDayType.EASY, tomorrow?.dayType)
    }

    @Test
    fun `regenerating replaces the previous plan for the same day`() = runTest(dispatcher) {
        // Fresh form so WEIGHT_LOSS picks its own reason instead of the low-form branch.
        training.days.value = mapOf(calendar.today() to DailyTraining(calendar.today(), 0.0, 10.0, 0.0, 10.0))
        goals.set(TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.ENDURANCE))

        useCase()
        goals.set(TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.WEIGHT_LOSS))
        useCase()

        assertEquals(PlanReason.EASY_WEIGHT_LOSS, dailyPlans.get(1, calendar.today())?.reason)
    }

    @Test
    fun `today's plan stays once it was ridden, tomorrow follows the lower form`() = runTest(dispatcher) {
        val today = calendar.today()
        training.days.value = mapOf(today to DailyTraining(today, 0.0, 10.0, 0.0, 10.0))
        goals.set(TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.WEIGHT_LOSS))
        useCase()

        val startedAtMs = clock.nowMs()
        val totals = RideTotals(movingS = 1_800)
        activities.put(
            Activity(1, "u1", "Ride", ActivityStatus.FINISHED, startedAtMs, null, totals, startedAtMs, profileId = 1),
        )
        training.days.value = mapOf(today to DailyTraining(today, 100.0, 10.0, 40.0, -30.0))
        useCase()

        assertEquals(PlanReason.EASY_WEIGHT_LOSS, dailyPlans.get(1, today)?.reason)
        assertEquals(TrainingDayType.REST, dailyPlans.get(1, today.plusDays(1))?.dayType)

        activities.delete(1)
        useCase()
        assertEquals(TrainingDayType.REST, dailyPlans.get(1, today)?.dayType)
    }

    @Test
    fun `tomorrow's plan knows today's ride`() = runTest(dispatcher) {
        val today = calendar.today()
        // Fresh this morning (+10), then a hard ride: fitness 14, fatigue 34.
        training.days.value = mapOf(today to DailyTraining(today, load = 250.0, ctl = 14.0, atl = 34.0, tsb = 10.0))
        goals.set(TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.PERFORMANCE))

        useCase()

        assertEquals(TrainingDayType.INTERVAL, dailyPlans.get(1, today)?.dayType)
        assertEquals(TrainingDayType.REST, dailyPlans.get(1, today.plusDays(1))?.dayType)
    }

    @Test
    fun `days since the last stored one are rest`() = runTest(dispatcher) {
        val today = calendar.today()
        // Fresh before a hard ride three days ago; the trend was not extended since. Form -12 the day after, -6 today.
        val hard = today.minusDays(3)
        training.days.value = mapOf(hard to DailyTraining(hard, load = 150.0, ctl = 14.0, atl = 26.0, tsb = 10.0))
        goals.set(TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.PERFORMANCE))

        useCase()

        assertEquals(TrainingDayType.EASY, dailyPlans.get(1, today)?.dayType)
    }
}
