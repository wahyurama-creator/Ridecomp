package com.ridecomp.core.testing

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.repository.BadgeRepository

/** In-memory [BadgeRepository] over the saved rides of [activities]. */
public class FakeBadgeRepository(private val activities: FakeActivityRepository = FakeActivityRepository()) :
    BadgeRepository {
    public val stored: MutableMap<String, EarnedBadge> = linkedMapOf()
    public var isMarked: Boolean = false

    /** Runs before badges are stored, e.g. to fail or to wait there. */
    public var beforeAdd: suspend () -> Unit = {}
    public var beforeMark: () -> Unit = {}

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

    override suspend fun earned(): List<EarnedBadge> = stored.values.toList()

    override suspend fun add(badges: List<EarnedBadge>) {
        beforeAdd()
        badges.forEach { stored.putIfAbsent(it.id, it) }
    }

    override suspend fun remove(ids: Set<String>) {
        stored -= ids
    }

    override suspend fun isStarted(): Boolean = isMarked

    override suspend fun markStarted() {
        beforeMark()
        isMarked = true
    }
}
