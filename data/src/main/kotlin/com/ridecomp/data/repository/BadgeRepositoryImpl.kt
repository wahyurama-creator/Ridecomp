package com.ridecomp.data.repository

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.data.db.dao.BadgeDao
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.BadgeEntity
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys

/** Room implementation of [BadgeRepository] (T39.2). */
class BadgeRepositoryImpl(private val dao: BadgeDao, private val settings: SettingsDao) : BadgeRepository {
    override suspend fun rides(): List<BadgeRide> = dao.getRides().map {
        BadgeRide(
            id = it.id,
            startedAtMs = it.startedAt,
            distanceM = it.distanceM,
            ascentM = it.ascentM,
            movingS = it.movingS,
            bikeId = it.bikeId,
            startLatDeg = it.startLat,
            startLonDeg = it.startLon,
        )
    }

    override suspend fun earned(): List<EarnedBadge> =
        dao.getAll().map { EarnedBadge(it.id, it.earnedAt, it.activityId, it.openedAt) }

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
}
