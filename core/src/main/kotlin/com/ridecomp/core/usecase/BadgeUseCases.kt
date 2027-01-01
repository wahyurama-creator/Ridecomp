package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.BadgeRules
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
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
            val rides = badges.rides()
            val lost = earnedBy(rides).keys - earnedBy(rides.filter { it.id != activityId }).keys
            if (lost.isNotEmpty()) badges.remove(lost)
            delete()
        }
    }

    private suspend fun earnedBy(rides: List<BadgeRide>): Map<String, BadgeRide> =
        withContext(dispatchers.default) { BadgeRules.earned(rides, calendar::dateOf) }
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
