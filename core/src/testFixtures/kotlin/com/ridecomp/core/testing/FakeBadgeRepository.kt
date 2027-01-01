package com.ridecomp.core.testing

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.repository.BadgeRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [BadgeRepository] over the saved rides of [activities]. */
public class FakeBadgeRepository(private val activities: FakeActivityRepository = FakeActivityRepository()) :
    BadgeRepository {
    public val stored: MutableMap<String, EarnedBadge> = linkedMapOf()
    private val changes = MutableStateFlow(0)
    public var isMarked: Boolean = false
    private val isSummaryDue = MutableStateFlow(false)
    public var streakShown: LocalDate? = null

    /** Runs before badges are stored, e.g. to fail or to wait there. */
    public var beforeAdd: suspend () -> Unit = {}
    public var beforeMark: () -> Unit = {}

    /** Runs before the badges are read. */
    public var beforeRead: suspend () -> Unit = {}

    override suspend fun rides(): List<BadgeRide> = activities.finishedBetween(0, Long.MAX_VALUE)
        .filter { (activities.analyzedVersions[it.id] ?: 0) > 0 }
        .map { ride ->
            val start = activities.samples[ride.id]?.firstOrNull { it.latDeg != null }
            BadgeRide(
                id = ride.id,
                startedAtMs = ride.startedAtMs,
                distanceM = ride.totals.distanceM,
                ascentM = ride.totals.ascentM,
                movingS = ride.totals.movingS,
                bikeId = ride.bikeId,
                startLatDeg = start?.latDeg,
                startLonDeg = start?.lonDeg,
            )
        }

    override fun observeRides(): Flow<List<BadgeRide>> = activities.observeFinished(Int.MAX_VALUE, 0)
        .map { rides().map { it.copy(startLatDeg = null, startLonDeg = null) } }

    override suspend fun earned(): List<EarnedBadge> {
        beforeRead()
        return stored.values.toList()
    }

    override fun observeEarned(): Flow<List<EarnedBadge>> = changes.map {
        earned().map { badge -> badge.copy(rideName = badge.rideId?.let { activities.get(it) }?.name) }
    }

    /** Of event badges, by badge id. */
    public val pictures: MutableMap<String, ByteArray> = mutableMapOf()

    override suspend fun add(badges: List<EarnedBadge>, pictures: Map<String, ByteArray>) {
        beforeAdd()
        badges.forEach { stored.putIfAbsent(it.id, it) }
        pictures.forEach { (id, picture) -> this.pictures.putIfAbsent(id, picture) }
        changes.value++
    }

    override suspend fun picture(id: String): ByteArray? = pictures[id]

    override suspend fun remove(ids: Set<String>) {
        stored -= ids
        changes.value++
    }

    override suspend fun markOpened(ids: Set<String>, atMs: Long) {
        ids.forEach { id -> stored.computeIfPresent(id) { _, it -> it.copy(openedAtMs = it.openedAtMs ?: atMs) } }
        changes.value++
    }

    override suspend fun isStarted(): Boolean = isMarked

    override suspend fun markStarted(isSummaryDue: Boolean) {
        beforeMark()
        isMarked = true
        this.isSummaryDue.value = isSummaryDue
    }

    override fun observeIsSummaryDue(): Flow<Boolean> = isSummaryDue

    private val missions = MutableStateFlow(MissionLog())

    override fun observeMissions(): Flow<MissionLog> = missions

    override suspend fun saveMissions(log: MissionLog) {
        missions.value = log
    }

    override suspend fun isStreakShown(monday: LocalDate): Boolean = streakShown == monday

    override suspend fun markStreakShown(monday: LocalDate) {
        streakShown = monday
    }

    public val isReminderOn: MutableStateFlow<Boolean> = MutableStateFlow(true)

    override fun observeIsReminderOn(): Flow<Boolean> = isReminderOn

    override suspend fun setReminderOn(isOn: Boolean) {
        isReminderOn.value = isOn
    }

    private val closedStreakWeek = MutableStateFlow<LocalDate?>(null)

    override fun observeClosedStreakWeek(): Flow<LocalDate?> = closedStreakWeek

    override suspend fun closeStreakWeek(monday: LocalDate) {
        closedStreakWeek.value = monday
    }
}
