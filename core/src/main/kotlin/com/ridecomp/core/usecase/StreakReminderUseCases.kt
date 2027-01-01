package com.ridecomp.core.usecase

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.badges.StreakReminder
import com.ridecomp.core.engine.badges.WeekStreak
import com.ridecomp.core.engine.badges.isCountedRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.RideController
import com.ridecomp.core.source.StreakReminderScheduler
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
        val counted = rides.finishedBetween(0, Long.MAX_VALUE)
            .filter { isCountedRide(it.totals.distanceM, it.totals.movingS) }
        WeekStreak.of(counted.map { calendar.dateOf(it.startedAtMs) }, calendar.today())
    }
}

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

/** What the reminder says now; null when there is nothing to remind of, also during a ride. */
public class GetStreakReminderUseCase(
    private val badges: BadgeRepository,
    private val weekStreak: GetWeekStreakUseCase,
    private val rides: RideController,
    private val calendar: TrainingCalendar,
) {
    public suspend operator fun invoke(): StreakReminder? {
        val isWanted = rides.liveRide.value.status == RideStatus.IDLE && badges.observeIsReminderOn().first()
        val streak = if (isWanted) weekStreak() else null
        if (streak == null || streak.isRiddenThisWeek || streak.weeks < BadgeConfig.REMINDER_MIN_WEEKS) return null
        return StreakReminder(streak.weeks, YearMonth.from(calendar.weekStart()).takeIf { streak.isWeekOffLeft })
    }
}
