package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.BadgeRules
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.withMonthsOnce
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.repository.BikeRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps the badges of the saved rides. A badge the rider has stays, also when a new formula lowers the ride; only
 * deleting a ride takes away what needed it. Single instance: one mutex, so looking at the rides and deleting one
 * never overlap.
 */
public class BadgeBook(
    private val badges: BadgeRepository,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    private val mutex = Mutex()

    /**
     * Adds what the saved rides earn and is not there yet; safe to repeat. The first look, after the update that
     * brought the badges or after restoring an older backup, marks them as opened: the rider need not open each.
     */
    public suspend fun update() {
        mutex.withLock {
            val isFirstLook = !badges.isStarted()
            val known = badges.earned().map { it.id }.toSet()
            val new = earnedBy(badges.rides()).filterKeys { it !in known }.map { (id, ride) ->
                EarnedBadge(id, ride.startedAtMs, ride.id, openedAtMs = ride.startedAtMs.takeIf { isFirstLook })
            }
            if (new.isNotEmpty()) badges.add(new)
            if (isFirstLook) badges.markStarted()
        }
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

    /** The badges the rider would lose with [activityId], in the order they were earned; a month is one badge. */
    public suspend fun lostWith(activityId: Long): List<BadgeSlot> {
        val lost = lost(badges.rides(), activityId)
        return badges.earned().filter { it.id in lost }.sortedBy { it.earnedAtMs }
            .mapNotNull(BadgeSlot::of).withMonthsOnce()
    }

    private suspend fun lost(rides: List<BadgeRide>, activityId: Long): Set<String> =
        earnedBy(rides).keys - earnedBy(rides.filter { it.id != activityId }).keys

    private suspend fun earnedBy(rides: List<BadgeRide>): Map<String, BadgeRide> =
        withContext(dispatchers.default) { BadgeRules.earned(rides, calendar::dateOf) }
}

/** Everything the Badge and Passport pages and the streak on Home show, live (T39.3). */
public class ObserveBadgesUseCase(
    private val badges: BadgeRepository,
    private val bikes: BikeRepository,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    public operator fun invoke(): Flow<BadgeOverview> =
        combine(badges.observeRides(), badges.observeEarned(), bikes.observeAll()) { rides, earned, bikes ->
            BadgeOverview.of(rides, earned, bikes.associate { it.id to it.name }, calendar.today(), calendar::dateOf)
        }.distinctUntilChanged().flowOn(dispatchers.default)
}

/** What saved rides still need: their analysis, then the badges, which count the climb it corrects (T27.3c). */
public class ProcessSavedRidesUseCase(
    private val analyze: AnalyzeActivitiesUseCase,
    private val badges: BadgeBook,
    private val logger: Logger,
) {
    public suspend operator fun invoke() {
        analyze()
        // As for the analysis: a database failure must not crash the app, the next time tries again.
        runCatchingCancellable { badges.update() }
            .onFailure { error -> logger.error(TAG, error) { "Badges not updated; retried next time" } }
    }

    private companion object {
        const val TAG = "Badges"
    }
}
