package com.ridecomp.data.repository

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.data.db.dao.BadgeDao
import com.ridecomp.data.db.dao.BadgeRideRow
import com.ridecomp.data.db.dao.BadgeRow
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.BadgeEntity
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys
import com.ridecomp.data.mapper.missionLogOf
import com.ridecomp.data.mapper.toSetting
import java.time.LocalDate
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

    override suspend fun add(badges: List<EarnedBadge>, pictures: Map<String, ByteArray>) {
        dao.insertAll(
            badges.map { badge ->
                val title = badge.title?.let { it.id + LANGUAGE_SEPARATOR + it.en }
                BadgeEntity(badge.id, badge.earnedAtMs, badge.rideId, badge.openedAtMs, title, pictures[badge.id])
            },
        )
    }

    override suspend fun picture(id: String): ByteArray? = dao.getImage(id)

    override suspend fun remove(ids: Set<String>) {
        dao.delete(ids)
    }

    override suspend fun markOpened(ids: Set<String>, atMs: Long) {
        dao.markOpened(ids, atMs)
    }

    override suspend fun isStarted(): Boolean = settings.get(SettingsKeys.BADGES_STARTED) != null

    override suspend fun markStarted(isSummaryDue: Boolean) {
        settings.upsert(
            SettingEntity(SettingsKeys.BADGES_STARTED, if (isSummaryDue) SUMMARY_DUE else true.toString()),
        )
    }

    override fun observeIsSummaryDue(): Flow<Boolean> =
        settings.observe(SettingsKeys.BADGES_STARTED).map { it == SUMMARY_DUE }.distinctUntilChanged()

    override fun observeMissions(): Flow<MissionLog> =
        settings.observe(SettingsKeys.BADGES_MISSIONS).distinctUntilChanged().map(::missionLogOf)

    override suspend fun saveMissions(log: MissionLog) {
        settings.upsert(SettingEntity(SettingsKeys.BADGES_MISSIONS, log.toSetting()))
    }

    override suspend fun isStreakShown(monday: LocalDate): Boolean =
        settings.get(SettingsKeys.BADGES_STREAK_SHOWN) == monday.toString()

    override suspend fun markStreakShown(monday: LocalDate) {
        settings.upsert(SettingEntity(SettingsKeys.BADGES_STREAK_SHOWN, monday.toString()))
    }

    override fun observeIsReminderOn(): Flow<Boolean> =
        settings.observe(SettingsKeys.BADGES_REMINDER_ENABLED).map { it != false.toString() }.distinctUntilChanged()

    override suspend fun setReminderOn(isOn: Boolean) {
        settings.upsert(SettingEntity(SettingsKeys.BADGES_REMINDER_ENABLED, isOn.toString()))
    }

    override fun observeClosedStreakWeek(): Flow<LocalDate?> = settings.observe(SettingsKeys.BADGES_STREAK_CLOSED)
        .map { stored -> stored?.toLongOrNull()?.let(LocalDate::ofEpochDay) }
        .distinctUntilChanged()

    override suspend fun closeStreakWeek(monday: LocalDate) {
        settings.upsert(SettingEntity(SettingsKeys.BADGES_STREAK_CLOSED, monday.toEpochDay().toString()))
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

    private fun BadgeRow.toBadge() = EarnedBadge(
        id = id,
        earnedAtMs = earnedAt,
        rideId = activityId,
        openedAtMs = openedAt,
        rideName = rideName,
        title = title?.split(LANGUAGE_SEPARATOR)?.let { EventText(id = it.first(), en = it.last()) },
    )

    private companion object {
        /** Value of [SettingsKeys.BADGES_STARTED] until the rider is told of the badges from before. */
        const val SUMMARY_DUE = "summary_due"

        /** Between the Indonesian and the English name of an event badge; the names are one line each. */
        const val LANGUAGE_SEPARATOR = "\n"
    }
}
