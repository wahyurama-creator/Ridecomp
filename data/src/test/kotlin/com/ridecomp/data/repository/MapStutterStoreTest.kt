package com.ridecomp.data.repository

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.model.RideSettings
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest

/** The map level and what is remembered about stutter are stored without the other settings (T27.7). */
class MapStutterStoreTest {
    private val dao = MemorySettingsDao()
    private val repository = SettingsRepositoryImpl(dao, PHONE)

    @Test
    fun `a level is stored alone, so other settings keep what they are`() = runTest {
        repository.saveRideSettings(RideSettings(autoPauseDelayS = 10))
        dao.written.clear()

        repository.changeMapStutter(MapDetailChoice.LIGHT) { it.chose(MapDetail.LIGHT) }

        assertEquals(
            RideSettings(autoPauseDelayS = 10, mapDetail = MapDetailChoice.LIGHT),
            repository.getRideSettings(),
        )
        val own = setOf(
            SettingsKeys.MAP_DETAIL,
            SettingsKeys.MAP_STUTTER_SEEN,
            SettingsKeys.MAP_STUTTER_ASKING,
            SettingsKeys.MAP_STUTTER_KEPT,
            SettingsKeys.MAP_STUTTER_PHONE,
        )
        assertEquals(emptySet(), dao.written - own)
    }

    @Test
    fun `what is remembered comes back, and changes build on it`() = runTest {
        assertEquals(MapStutter(), repository.observeMapStutter().first())

        repository.changeMapStutter { it.found(MapDetail.FULL).keep(MapDetail.FULL) }
        repository.changeMapStutter { it.found(MapDetail.LIGHT) }

        val both = MapStutter(setOf(MapDetail.LIGHT, MapDetail.FULL), asking = MapDetail.LIGHT, kept = MapDetail.FULL)
        assertEquals(both, repository.observeMapStutter().first())
        assertEquals(MapDetailChoice.AUTO, repository.getRideSettings().mapDetail)

        repository.changeMapStutter(MapDetailChoice.OFF) { it.chose(MapDetail.OFF) }
        assertEquals(MapStutter(both.seen), repository.observeMapStutter().first())
    }

    @Test
    fun `the same finding again writes nothing`() = runTest {
        repository.changeMapStutter { it.found(MapDetail.FULL) }
        dao.written.clear()

        repository.changeMapStutter { it.found(MapDetail.FULL) }

        assertEquals(emptySet(), dao.written)
    }

    @Test
    fun `an unknown level is ignored`() = runTest {
        dao.upsert(SettingEntity(SettingsKeys.MAP_STUTTER_SEEN, "ULTRA,FULL"))
        dao.upsert(SettingEntity(SettingsKeys.MAP_STUTTER_ASKING, "ULTRA"))
        dao.upsert(SettingEntity(SettingsKeys.MAP_STUTTER_PHONE, PHONE))

        assertEquals(MapStutter(setOf(MapDetail.FULL)), repository.observeMapStutter().first())
    }

    @Test
    fun `what stuttered on another phone does not count here, and is replaced by the first finding`() = runTest {
        val newPhone = SettingsRepositoryImpl(dao, "Other phone")
        repository.changeMapStutter { it.found(MapDetail.FULL).keep(MapDetail.FULL) }

        assertEquals(MapStutter(), newPhone.observeMapStutter().first())

        newPhone.changeMapStutter { it.found(MapDetail.LIGHT) }
        assertEquals(MapStutter().found(MapDetail.LIGHT), newPhone.observeMapStutter().first())
        assertEquals(MapStutter(), repository.observeMapStutter().first())
    }

    private companion object {
        const val PHONE = "Test phone"
    }
}

private class MemorySettingsDao : SettingsDao {
    private val rows = MutableStateFlow(emptyMap<String, String>())
    val written = mutableSetOf<String>()

    override fun observe(key: String): Flow<String?> = rows.map { it[key] }

    override suspend fun get(key: String): String? = rows.value[key]

    override fun observeAll(): Flow<List<SettingEntity>> = rows.map { all ->
        all.map { SettingEntity(it.key, it.value) }
    }

    override suspend fun getAll(): List<SettingEntity> = observeAll().first()

    override suspend fun upsert(setting: SettingEntity) = upsertAll(listOf(setting))

    override suspend fun upsertAll(settings: List<SettingEntity>) {
        written += settings.map { it.key }
        rows.update { it + settings.associate { row -> row.key to row.value } }
    }

    override suspend fun upsertIfOn(key: String, value: String, flagKey: String) {
        if (rows.value[flagKey] == true.toString()) upsert(SettingEntity(key, value))
    }

    override suspend fun delete(key: String) = rows.update { it - key }
}
