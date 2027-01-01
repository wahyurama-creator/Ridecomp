package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.BadgeRules
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.FromSite
import com.ridecomp.core.engine.badges.NextBadge
import com.ridecomp.core.engine.badges.StreakOverview
import com.ridecomp.core.engine.badges.WeekStreak
import com.ridecomp.core.engine.badges.withMonthsOnce
import com.ridecomp.core.engine.cities.CityVisits
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.progress
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.repository.BikeRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideController
import com.ridecomp.core.util.runCatchingCancellable
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A streak that gets shorter with a deleted ride, in weeks. */
public data class StreakLoss(val from: Int, val to: Int)

/** What goes with a deleted ride: [badges] in the order they were earned, and [streak] when it gets shorter. */
public data class RideLoss(val badges: List<BadgeSlot> = emptyList(), val streak: StreakLoss? = null)

/**
 * Keeps the badges of the saved rides. A badge the rider has stays, also when a new formula lowers the ride; only
 * deleting a ride takes away what needed it. Single instance: one mutex, so looking at the rides and deleting one
 * never overlap.
 */
public class BadgeBook(
    private val badges: BadgeRepository,
    private val events: EventBook,
    private val cities: CityBook,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    private val mutex = Mutex()

    /** The rides whose badges are known. */
    private val lookedAt = MutableStateFlow(emptySet<Long>())

    /** Returns once the badges of [rideId] are known: some seconds after it was saved. */
    public suspend fun awaitLookedAt(rideId: Long) {
        lookedAt.first { rideId in it }
    }

    /**
     * Adds what the saved rides earn and is not there yet; safe to repeat. The first look, after the update that
     * brought the badges or after restoring an older backup, marks them as opened: the rider need not open each.
     */
    public suspend fun update() {
        mutex.withLock {
            val isFirstLook = !badges.isStarted()
            val rides = badges.rides()
            val known = badges.earned().map { it.id }.toSet()
            val visits = cities.visits()?.takeIf { it.isEveryRideLookedAt }
            val new = earnedBy(rides, visits).filterKeys { it !in known }.map { (id, ride) ->
                val openedAtMs = ride.startedAtMs.takeIf { isFirstLook }
                EarnedBadge(id, ride.startedAtMs, ride.id, openedAtMs, title = visits?.titleOf(id))
            }
            if (new.isNotEmpty()) badges.add(new)
            addEventBadges(rides, known, isFirstLook)
            if (isFirstLook) badges.markStarted(isSummaryDue = known.isNotEmpty() || new.isNotEmpty())
            lookedAt.value = rides.map { it.id }.toSet()
        }
    }

    /** The badges of events alone: new events may have come after the rides that count for them. */
    public suspend fun updateEvents() {
        mutex.withLock {
            // Before the first look the rides may still wait for their analysis.
            if (!badges.isStarted()) return
            // Live, as that leaves out the start positions, which are slow to read.
            addEventBadges(badges.observeRides().first(), badges.earned().map { it.id }.toSet(), isOpened = false)
        }
    }

    /** With name and picture, as the event goes away. They stay for good: no rule asks for them again. */
    private suspend fun addEventBadges(rides: List<BadgeRide>, known: Set<String>, isOpened: Boolean) {
        val new = events.observe().first().filter { BadgeGroup.EVENT.id(it.id) !in known }.mapNotNull { event ->
            val ride = event.progress(rides, calendar::dateOf).doneBy ?: return@mapNotNull null
            val picture = events.picture(event.id, EventImageKind.BADGE) ?: return@mapNotNull null
            val badge = EarnedBadge(
                id = BadgeGroup.EVENT.id(event.id),
                earnedAtMs = ride.startedAtMs,
                rideId = ride.id,
                openedAtMs = ride.startedAtMs.takeIf { isOpened },
                title = event.texts.badge,
            )
            badge to picture
        }.toMap()
        if (new.isNotEmpty()) badges.add(new.keys.toList(), new.mapKeys { it.key.id })
    }

    /**
     * Runs [delete] and takes away the badges the rides no longer earn without [activityId]. Those go first: cut
     * off in between, the next [update] gives them back.
     */
    public suspend fun deleteRide(activityId: Long, delete: suspend () -> Unit) {
        mutex.withLock {
            val lost = lost(badges.rides(), activityId)
            if (lost.isNotEmpty()) badges.remove(lost)
            delete()
        }
    }

    /** What the rider would lose with [activityId]; a month is one badge. */
    public suspend fun lostWith(activityId: Long): RideLoss {
        val rides = badges.rides()
        val lost = lost(rides, activityId)
        val from = weeksInARow(rides)
        val to = weeksInARow(rides.filter { it.id != activityId })
        return RideLoss(
            badges = badges.earned().filter { it.id in lost }.sortedBy { it.earnedAtMs }
                .mapNotNull(BadgeSlot::of).withMonthsOnce(),
            streak = StreakLoss(from, to).takeIf { to < from },
        )
    }

    private fun weeksInARow(rides: List<BadgeRide>): Int = WeekStreak.of(
        rides.filter { it.isCounted }.map { calendar.dateOf(it.startedAtMs) },
        calendar.today(),
    ).weeks

    private suspend fun lost(rides: List<BadgeRide>, activityId: Long): Set<String> {
        val visits = cities.visits()
        return earnedBy(rides, visits).keys - earnedBy(rides.filter { it.id != activityId }, visits).keys
    }

    private suspend fun earnedBy(rides: List<BadgeRide>, visits: CityVisits?): Map<String, BadgeRide> =
        withContext(dispatchers.default) {
            BadgeRules.earned(rides, calendar::dateOf) + visits?.earnedBy(rides).orEmpty()
        }
}

/** Everything the Badge and Passport pages and the streak on Home show, live (T39.3). */
public class ObserveBadgesUseCase(
    private val badges: BadgeRepository,
    private val bikes: BikeRepository,
    private val events: ObserveEventsUseCase,
    private val cities: CityBook,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    public operator fun invoke(): Flow<BadgeOverview> {
        val site = combine(events(), cities.observe(), ::FromSite)
        return combine(badges.observeRides(), badges.observeEarned(), bikes.observeAll(), site) {
                rides,
                earned,
                bikes,
                site,
            ->
            val names = bikes.associate { it.id to it.name }
            BadgeOverview.of(rides, earned, names, calendar.today(), calendar::dateOf, site)
        }.distinctUntilChanged().flowOn(dispatchers.default)
    }
}

/** What to show after a ride: the streak first, then the badges not opened yet, oldest first. */
public data class RideRewards(
    val streak: StreakOverview?,
    val badges: List<BadgeSlot>,
    val almostThere: NextBadge?,
    /** As in the overview. */
    val bikeNames: Map<String, String>,
) {
    public val isEmpty: Boolean get() = streak == null && badges.isEmpty()
}

/** What a saved ride brought (T39.4). */
public class GetRideRewardsUseCase(
    private val observeBadges: ObserveBadgesUseCase,
    private val book: BadgeBook,
    private val badges: BadgeRepository,
) {
    /**
     * Waits until the badges of [rideId] are known. The streak is there for the first ride that counts of the
     * running week, until [BadgeRepository.markStreakShown]. Without a ride: every badge not opened yet.
     */
    public suspend operator fun invoke(rideId: Long?): RideRewards {
        if (rideId != null) book.awaitLookedAt(rideId)
        val overview = observeBadges().first()
        val isStreakDue = rideId != null &&
            overview.streak.firstRideId == rideId &&
            !badges.isStreakShown(overview.streak.monday)
        return RideRewards(
            streak = overview.streak.takeIf { isStreakDue },
            badges = overview.unopened.filter { rideId == null || it.earned?.rideId == rideId },
            almostThere = overview.almostThere,
            bikeNames = overview.bikeNames,
        )
    }
}

/** The rider has seen these badges; one opened before keeps its time. */
public class OpenBadgesUseCase(private val badges: BadgeRepository, private val clock: Clock) {
    public suspend operator fun invoke(slots: List<BadgeSlot>) {
        badges.markOpened(slots.flatMap { it.ids }.toSet(), clock.nowMs())
    }
}

/** The streak has been on screen after a ride; once a week is enough. */
public class MarkStreakShownUseCase(private val badges: BadgeRepository) {
    public suspend operator fun invoke(monday: LocalDate) {
        badges.markStreakShown(monday)
    }
}

/** Whether to tell the rider now of the badges from before the update: once, and not during a ride. */
public class ObserveBadgeSummaryDueUseCase(private val badges: BadgeRepository, private val rides: RideController) {
    public operator fun invoke(): Flow<Boolean> =
        combine(badges.observeIsSummaryDue(), rides.liveRide) { isDue, ride -> isDue && ride.status == RideStatus.IDLE }
            .distinctUntilChanged()
}

public class MarkBadgeSummaryShownUseCase(private val badges: BadgeRepository) {
    public suspend operator fun invoke() {
        badges.markSummaryShown()
    }
}

/**
 * What saved rides still need: their analysis, then the badges, which count the climb it corrects (T27.3c), and the
 * streak reminder, which waits a week longer after a ride (T39.12). The spots of older rides come last (T39.10): who
 * just saved a ride waits for its badges.
 */
public class ProcessSavedRidesUseCase(
    private val analyze: AnalyzeActivitiesUseCase,
    private val findSpots: FindRideSpotsUseCase,
    private val badges: BadgeBook,
    private val rearmReminder: RearmStreakReminderUseCase,
    private val logger: Logger,
) {
    public suspend operator fun invoke() {
        analyze()
        attempt("Spots of the last ride") { findSpots(max = 1) }
        attempt("Badges") { badges.update() }
        attempt("Streak reminder") { rearmReminder() }
        attempt("Spots of older rides") { if (findSpots()) badges.update() }
    }

    /** As for the analysis: a database failure must not crash the app, the next time tries again. */
    private suspend fun attempt(what: String, work: suspend () -> Unit) {
        runCatchingCancellable { work() }
            .onFailure { error -> logger.error(TAG, error) { "$what not done; retried next time" } }
    }

    private companion object {
        const val TAG = "Badges"
    }
}
