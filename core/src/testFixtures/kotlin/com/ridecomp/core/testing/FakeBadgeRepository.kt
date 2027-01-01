package com.ridecomp.core.testing

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.repository.BadgeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [BadgeRepository] over the saved rides of [activities]. */
public class FakeBadgeRepository(private val activities: FakeActivityRepository = FakeActivityRepository()) :
    BadgeRepository {
    public val stored: MutableMap<String, EarnedBadge> = linkedMapOf()
    private val changes = MutableStateFlow(0)
    public var isMarked: Boolean = false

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

    override suspend fun add(badges: List<EarnedBadge>) {
        beforeAdd()
        badges.forEach { stored.putIfAbsent(it.id, it) }
        changes.value++
    }

    override suspend fun remove(ids: Set<String>) {
        stored -= ids
        changes.value++
    }

    override suspend fun isStarted(): Boolean = isMarked

    override suspend fun markStarted() {
        beforeMark()
        isMarked = true
    }
}
