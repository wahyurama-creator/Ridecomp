package com.ridecomp.core.usecase

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.badges.StreakReminder
import com.ridecomp.core.engine.badges.WeekStreak
import com.ridecomp.core.engine.badges.isCountedRide
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.RideController
import com.ridecomp.core.source.StreakReminderScheduler
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The streak for the reminder (T39.12). Unlike the badges it also counts a ride that is not analyzed yet: the rider
 * may have closed the app right after saving, and must not be told that the week is empty.
 */
public class GetWeekStreakUseCase(
    private val rides: ActivityYearRepository,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    public suspend operator fun invoke(): WeekStreak = withContext(dispatchers.default) {
        WeekStreak.of(rides.finishedBetween(0, Long.MAX_VALUE).streakDates(calendar), calendar.today())
    }
}

/** The days of the rides that count for the streak. */
internal fun List<Activity>.streakDates(calendar: TrainingCalendar): List<LocalDate> =
    filter { isCountedRide(it.totals.distanceM, it.totals.movingS) }.map { calendar.dateOf(it.startedAtMs) }

public class ObserveStreakReminderUseCase(private val badges: BadgeRepository) {
    public operator fun invoke(): Flow<Boolean> = badges.observeIsReminderOn()
}

/** Switches the reminder on or off, with its alarm. */
public class SetStreakReminderUseCase(
    private val badges: BadgeRepository,
    private val rearm: RearmStreakReminderUseCase,
) {
    public suspend operator fun invoke(isOn: Boolean) {
        badges.setReminderOn(isOn)
        rearm()
    }
}

/**
 * Sets the one alarm to the next Saturday whose week may still be empty; a week with a ride needs none. No alarm at
 * all while the reminder is off or there is no streak to lose.
 */
public class RearmStreakReminderUseCase(
    private val badges: BadgeRepository,
    private val weekStreak: GetWeekStreakUseCase,
    private val calendar: TrainingCalendar,
    private val scheduler: StreakReminderScheduler,
) {
    public suspend operator fun invoke() {
        val streak = if (badges.observeIsReminderOn().first()) weekStreak() else null
        if (streak == null || streak.weeks < BadgeConfig.REMINDER_MIN_WEEKS) {
            scheduler.cancel()
            return
        }
        val thisWeek = calendar.weekStart().with(TemporalAdjusters.nextOrSame(BadgeConfig.REMINDER_DAY))
            .atTime(BadgeConfig.REMINDER_TIME)
        val isLater = streak.isRiddenThisWeek || calendar.msOf(thisWeek) <= calendar.nowMs()
        scheduler.schedule(calendar.msOf(if (isLater) thisWeek.plusWeeks(1) else thisWeek))
    }
}

/** The alarm went off: sets the next one and returns what to tell the rider, null when there is nothing. */
public class HandleStreakAlarmUseCase(
    private val badges: BadgeRepository,
    private val weekStreak: GetWeekStreakUseCase,
    private val rides: RideController,
    private val calendar: TrainingCalendar,
    private val rearm: RearmStreakReminderUseCase,
    private val scheduler: StreakReminderScheduler,
) {
    public suspend operator fun invoke(): StreakReminder? {
        if (rides.liveRide.value.status != RideStatus.IDLE) {
            scheduler.schedule(calendar.nowMs() + BadgeConfig.REMINDER_RETRY_MS)
            return null
        }
        rearm()
        // Held back by the phone until the next week, which has only just begun.
        val isTooLate = calendar.today().dayOfWeek < BadgeConfig.REMINDER_DAY
        return if (isTooLate || !badges.observeIsReminderOn().first()) null else reminder(weekStreak())
    }

    private fun reminder(streak: WeekStreak): StreakReminder? {
        val monday = calendar.weekStart()
        return StreakReminder(
            weeks = streak.weeks,
            monthOff = YearMonth.from(monday).takeIf { streak.isWeekOffLeft },
            weekLeftMs = calendar.startOfDayMs(monday.plusWeeks(1)) - calendar.nowMs(),
        ).takeIf { !streak.isRiddenThisWeek && streak.weeks >= BadgeConfig.REMINDER_MIN_WEEKS }
    }
}
