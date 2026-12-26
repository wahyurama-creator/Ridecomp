package com.ridecomp.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.entity.SettingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT value FROM ${DbNames.TABLE_SETTINGS} WHERE `key` = :key")
    fun observe(key: String): Flow<String?>

    @Query("SELECT value FROM ${DbNames.TABLE_SETTINGS} WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM ${DbNames.TABLE_SETTINGS}")
    fun observeAll(): Flow<List<SettingEntity>>

    @Query("SELECT * FROM ${DbNames.TABLE_SETTINGS}")
    suspend fun getAll(): List<SettingEntity>

    @Upsert
    suspend fun upsert(setting: SettingEntity)

    @Upsert
    suspend fun upsertAll(settings: List<SettingEntity>)

    /** Stores [value] only while the setting [flagKey] is on, in one step. */
    @Query(
        "INSERT OR REPLACE INTO ${DbNames.TABLE_SETTINGS} (`key`, value) SELECT :key, :value " +
            "WHERE EXISTS (SELECT 1 FROM ${DbNames.TABLE_SETTINGS} WHERE `key` = :flagKey AND value = 'true')",
    )
    suspend fun upsertIfOn(key: String, value: String, flagKey: String)

    @Transaction
    suspend fun upsertAllAndDelete(settings: List<SettingEntity>, key: String) {
        upsertAll(settings)
        delete(key)
    }

    /** Stores what [change] makes of the stored settings, in one step: nothing else is written in between. */
    @Transaction
    suspend fun change(change: (List<SettingEntity>) -> List<SettingEntity>) {
        upsertAll(change(getAll()))
    }

    @Query("DELETE FROM ${DbNames.TABLE_SETTINGS} WHERE `key` = :key")
    suspend fun delete(key: String)
}
