package com.ridecomp.core.usecase

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.BadgeRules
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.FromSite
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionDone
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.engine.badges.NextBadge
import com.ridecomp.core.engine.badges.PickedMission
import com.ridecomp.core.engine.badges.StoredBadges
import com.ridecomp.core.engine.badges.StreakOverview
import com.ridecomp.core.engine.badges.WeekStreak
import com.ridecomp.core.engine.badges.progress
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
            finishMission(rides, isShown = false)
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
     * The rider's mission for the week of [monday]; the first pick stands. The rides of that week from before count
     * too, so it may be done at once: the rider sees that where they picked it.
     */
    public suspend fun pickMission(monday: LocalDate, mission: Mission) {
        mutex.withLock {
            val log = badges.observeMissions().first()
            if (log.picked?.monday == monday) return
            badges.saveMissions(log.copy(picked = PickedMission(monday, mission)))
            val rides = badges.rides()
            withContext(dispatchers.default) { finishMission(rides, isShown = true) }
        }
    }

    /**
     * Once done, a mission stays done: no rule looks at it again. Its badge goes first: cut off in between, the next
     * look does both again.
     */
    private suspend fun finishMission(rides: List<BadgeRide>, isShown: Boolean) {
        val log = badges.observeMissions().first()
        val picked = log.picked?.takeIf { it.done == null } ?: return
        val progress = picked.mission.progress(picked.monday, rides, calendar::dateOf)
        val ride = progress.doneBy ?: return
        val count = log.done + 1
        if (count in BadgeConfig.MISSIONS) {
            badges.add(listOf(EarnedBadge(BadgeGroup.MISSION.id(count), ride.startedAtMs, ride.id, openedAtMs = null)))
        }
        badges.saveMissions(MissionLog(count, picked.copy(done = MissionDone(ride.id, progress.value, isShown))))
    }

    /** The rider has been told of the mission that is done. */
    public suspend fun markMissionShown() {
        mutex.withLock {
            val log = badges.observeMissions().first()
            val picked = log.picked ?: return
            badges.saveMissions(log.copy(picked = picked.copy(done = picked.done?.copy(isShown = true))))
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
        val stored = combine(badges.observeEarned(), badges.observeMissions(), ::StoredBadges)
        return combine(badges.observeRides(), stored, bikes.observeAll(), site) { rides, stored, bikes, site ->
            val names = bikes.associate { it.id to it.name }
            BadgeOverview.of(rides, stored, names, calendar.today(), calendar::dateOf, site)
        }.distinctUntilChanged().flowOn(dispatchers.default)
    }
}

/** What to show after a ride: the streak first, the mission, then the badges not opened yet, oldest first. */
public data class RideRewards(
    val streak: StreakOverview?,
    val mission: MissionReward?,
    val badges: List<BadgeSlot>,
    val almostThere: NextBadge?,
    /** As in the overview. */
    val bikeNames: Map<String, String>,
) {
    public val isEmpty: Boolean get() = streak == null && mission == null && badges.isEmpty()
}

/** What a saved ride brought (T39.4). */
public class GetRideRewardsUseCase(
    private val observeBadges: ObserveBadgesUseCase,
    private val book: BadgeBook,
    private val badges: BadgeRepository,
) {
    /**
     * Waits until the badges of [rideId] are known. The streak is there for the first ride that counts of the
     * running week and the mission for the ride that completed it, until [MarkRewardsShownUseCase]. Without a ride:
     * every badge not opened yet.
     */
    public suspend operator fun invoke(rideId: Long?): RideRewards {
        if (rideId != null) book.awaitLookedAt(rideId)
        val overview = observeBadges().first()
        val isStreakDue = rideId != null &&
            overview.streak.firstRideId == rideId &&
            !badges.isStreakShown(overview.streak.monday)
        return RideRewards(
            streak = overview.streak.takeIf { isStreakDue },
            mission = missionOf(rideId),
            badges = overview.unopened.filter { rideId == null || it.earned?.rideId == rideId },
            almostThere = overview.almostThere,
            bikeNames = overview.bikeNames,
        )
    }

    /** From what is stored: a ride of Sunday night may be saved in the week after. */
    private suspend fun missionOf(rideId: Long?): MissionReward? {
        val log = badges.observeMissions().first()
        val done = log.picked?.done?.takeIf { it.rideId == rideId && !it.isShown } ?: return null
        return MissionReward(log.picked.mission, done.value, log.done, BadgeConfig.MISSIONS.find { it > log.done })
    }
}

/** The rider has seen these badges; one opened before keeps its time. */
public class OpenBadgesUseCase(private val badges: BadgeRepository, private val clock: Clock) {
    public suspend operator fun invoke(slots: List<BadgeSlot>) {
        badges.markOpened(slots.flatMap { it.ids }.toSet(), clock.nowMs())
    }
}

/** The streak and the mission of these rewards have been on screen; once is enough. */
public class MarkRewardsShownUseCase(private val badges: BadgeRepository, private val book: BadgeBook) {
    public suspend operator fun invoke(rewards: RideRewards) {
        rewards.streak?.let { badges.markStreakShown(it.monday) }
        rewards.mission?.let { book.markMissionShown() }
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
        badges.markStarted(isSummaryDue = false)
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
