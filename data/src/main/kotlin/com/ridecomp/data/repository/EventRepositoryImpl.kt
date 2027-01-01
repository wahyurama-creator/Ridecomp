package com.ridecomp.data.repository

import com.ridecomp.core.repository.EventRepository
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** [EventRepository] in the `settings` table (T39.5, no migration). */
class EventRepositoryImpl(private val dao: SettingsDao) : EventRepository {
    override fun observeIsOn(): Flow<Boolean> =
        dao.observe(SettingsKeys.EVENTS_ENABLED).map { it != false.toString() }.distinctUntilChanged()

    override suspend fun setOn(isOn: Boolean) {
        dao.upsert(SettingEntity(SettingsKeys.EVENTS_ENABLED, isOn.toString()))
    }

    override suspend fun nextCheckMs(): Long? = dao.get(SettingsKeys.EVENTS_NEXT_CHECK_MS)?.toLongOrNull()

    override suspend fun setNextCheckMs(atMs: Long) {
        dao.upsert(SettingEntity(SettingsKeys.EVENTS_NEXT_CHECK_MS, atMs.toString()))
    }

    override fun observeClosed(): Flow<List<String>> = dao.observe(SettingsKeys.EVENTS_CLOSED)
        .map { it.orEmpty().split(SEPARATOR).filter(String::isNotEmpty) }
        .distinctUntilChanged()

    override suspend fun setClosed(ids: List<String>) {
        dao.upsert(SettingEntity(SettingsKeys.EVENTS_CLOSED, ids.joinToString(SEPARATOR)))
    }

    private companion object {
        /** Not part of an event id. */
        const val SEPARATOR = ","
    }
}
