package com.ridecomp.data.repository

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.data.db.dao.BadgeDao
import com.ridecomp.data.db.dao.BadgeRideRow
import com.ridecomp.data.db.dao.BadgeRow
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.BadgeEntity
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Room implementation of [BadgeRepository] (T39.2). */
class BadgeRepositoryImpl(private val dao: BadgeDao, private val settings: SettingsDao) : BadgeRepository {
    override suspend fun rides(): List<BadgeRide> = dao.getRides().map { it.toRide() }

    override fun observeRides(): Flow<List<BadgeRide>> =
        dao.observeRides().distinctUntilChanged().map { rows -> rows.map { it.toRide() } }

    override suspend fun earned(): List<EarnedBadge> = dao.getAll().map { it.toBadge() }

    override fun observeEarned(): Flow<List<EarnedBadge>> =
        dao.observeAll().distinctUntilChanged().map { rows -> rows.map { it.toBadge() } }

    override suspend fun add(badges: List<EarnedBadge>) {
        dao.insertAll(badges.map { BadgeEntity(it.id, it.earnedAtMs, it.rideId, it.openedAtMs) })
    }

    override suspend fun remove(ids: Set<String>) {
        dao.delete(ids)
    }

    override suspend fun isStarted(): Boolean = settings.get(SettingsKeys.BADGES_STARTED) != null

    override suspend fun markStarted() {
        settings.upsert(SettingEntity(SettingsKeys.BADGES_STARTED, true.toString()))
    }

    private fun BadgeRideRow.toRide() = BadgeRide(
        id = id,
        startedAtMs = startedAt,
        distanceM = distanceM,
        ascentM = ascentM,
        movingS = movingS,
        bikeId = bikeId,
        startLatDeg = startLat,
        startLonDeg = startLon,
    )

    private fun BadgeRow.toBadge() = EarnedBadge(id, earnedAt, activityId, openedAt, rideName)
}
