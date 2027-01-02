package com.ridecomp.core.usecase

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.config.EventConfig
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.WeekStreak
import com.ridecomp.core.engine.events.EventProgress
import com.ridecomp.core.engine.events.progress
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.repository.EventRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.RideController
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** A streak whose week is still empty at the weekend; [daysLeft] counts today. */
public data class StreakNudge(val weeks: Int, val daysLeft: Int, val monday: LocalDate)

/** An event of today whose challenge is not done yet; [daysToGo] come after today, none on its last day. */
public data class EventNudge(val progress: EventProgress, val daysToGo: Int)

/** What Home suggests to ride for (T39.6a). */
public data class RideNudges(val streak: StreakNudge? = null, val event: EventNudge? = null)

public class ObserveRideNudgesUseCase(
    private val badges: BadgeRepository,
    private val events: ObserveEventsUseCase,
    private val settings: EventRepository,
    private val rides: RideController,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    /** Nothing during a ride, when Home may lie behind the ride screen (D-389). The day is that of the last change. */
    @OptIn(ExperimentalCoroutinesApi::class)
    public operator fun invoke(): Flow<RideNudges> = rides.liveRide.map { it.status == RideStatus.IDLE }
        .distinctUntilChanged()
        .flatMapLatest { isIdle -> if (isIdle) nudges() else flowOf(RideNudges()) }
        .flowOn(dispatchers.default)

    private fun nudges(): Flow<RideNudges> = combine(
        badges.observeRides(),
        badges.observeEarned(),
        events(),
        settings.observeClosed(),
        badges.observeClosedStreakWeek(),
    ) { rides, earned, events, closedEvents, closedWeek ->
        val known = earned.map { it.id }.toSet()
        RideNudges(
            streak = streak(rides).takeIf { it?.monday != closedWeek },
            event = events.filter { it.id !in closedEvents && BadgeGroup.EVENT.id(it.id) !in known }
                .map { it.progress(rides, calendar::dateOf) }
                .firstOrNull { it.doneBy == null }
                ?.let { EventNudge(it, daysUntil(it.event.days.endInclusive)) },
        )
    }

    private fun streak(rides: List<BadgeRide>): StreakNudge? {
        val today = calendar.today()
        if (today.dayOfWeek < BadgeConfig.REMINDER_DAY) return null
        val streak = WeekStreak.of(rides.filter { it.isCounted }.map { calendar.dateOf(it.startedAtMs) }, today)
        val monday = calendar.weekStart()
        return StreakNudge(streak.weeks, daysUntil(monday.plusWeeks(1)), monday)
            .takeIf { streak.weeks > 0 && !streak.isRiddenThisWeek }
    }

    private fun daysUntil(date: LocalDate): Int = ChronoUnit.DAYS.between(calendar.today(), date).toInt()
}

/** Not shown again before the next week. */
public class CloseStreakNudgeUseCase(private val badges: BadgeRepository) {
    public suspend operator fun invoke(nudge: StreakNudge) {
        badges.closeStreakWeek(nudge.monday)
    }
}

/** Not shown again for this event. */
public class CloseEventNudgeUseCase(private val settings: EventRepository) {
    public suspend operator fun invoke(eventId: String) {
        settings.setClosed((settings.observeClosed().first() - eventId + eventId).takeLast(EventConfig.MAX_EVENTS))
    }
}
