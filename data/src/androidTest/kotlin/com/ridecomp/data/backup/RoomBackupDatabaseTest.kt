package com.ridecomp.data.backup

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ridecomp.core.engine.backup.BackupArchiveException
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.model.EmergencyContact
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.RideEdit
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.usecase.StampScope
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.RideCompDatabase
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys
import com.ridecomp.data.repository.ActivityRepositoryImpl
import com.ridecomp.data.repository.SafetyRepositoryImpl
import com.ridecomp.data.repository.SettingsRepositoryImpl
import java.io.File
import java.io.RandomAccessFile
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** Device test: a snapshot is a valid single-file database without emergency contacts (SEC-BK-01). */
@RunWith(AndroidJUnit4::class)
class RoomBackupDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val dispatchers = object : DispatcherProvider {
        override val main = Dispatchers.Main
        override val default = Dispatchers.Default
        override val io = Dispatchers.IO
    }

    private val logger = object : Logger {
        override fun debug(tag: String, message: () -> String) = Unit

        override fun info(tag: String, message: () -> String) = Unit

        override fun warn(tag: String, throwable: Throwable?, message: () -> String) = Unit

        override fun error(tag: String, throwable: Throwable?, message: () -> String) = Unit
    }

    @Test
    fun snapshot_has_no_emergency_contacts_and_passes_integrity_check() = runTest {
        val database = RideCompDatabase.build(context)
        val safety = SafetyRepositoryImpl(database.emergencyContactDao(), database.settingsDao())
        safety.addContact(EmergencyContact(displayName = "Ibu", phone = "0811000000"))
        val settings = SettingsRepositoryImpl(database.settingsDao(), phoneModel = "Test phone")
        settings.changeMapStutter(MapDetailChoice.FULL) { it.found(MapDetail.FULL) }
        val target = File(context.cacheDir, SNAPSHOT_NAME).apply { delete() }

        RoomBackupDatabase(context, database, dispatchers, logger).snapshot(target)

        // Not in the free pages either, and nothing beside the file is needed to read it.
        assertFalse("0811000000" in target.readText(Charsets.ISO_8859_1))
        assertEquals(listOf(SNAPSHOT_NAME), context.cacheDir.list().orEmpty().filter { it.startsWith(SNAPSHOT_NAME) })
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY).use { copy ->
            copy.rawQuery("SELECT COUNT(*) FROM ${DbNames.TABLE_EMERGENCY_CONTACTS}", null).use {
                it.moveToFirst()
                assertEquals(0, it.getInt(0))
            }
            copy.rawQuery("PRAGMA integrity_check", null).use {
                it.moveToFirst()
                assertEquals("ok", it.getString(0))
            }
            assertEquals(RideCompDatabase.VERSION, copy.version)
            // The chosen level goes along, what stuttered on this phone does not (T27.7).
            copy.rawQuery("SELECT `key` FROM ${DbNames.TABLE_SETTINGS} WHERE `key` LIKE '%map%'", null).use {
                val keys = buildList { while (it.moveToNext()) add(it.getString(0)) }
                assertTrue(SettingsKeys.MAP_DETAIL in keys)
                assertTrue(keys.none { key -> key.startsWith("map.stutter") })
            }
        }
        database.settingsDao().delete(SettingsKeys.MAP_DETAIL)
        settings.changeMapStutter { MapStutter() }
        safety.getContacts().forEach { safety.removeContact(it.id) }
        database.close()
        target.delete()
    }

    /** A broken page must become an answer, not a crash at every start of the app (Phase 30). */
    @Test
    fun a_damaged_database_is_an_error_of_the_backup() = runTest {
        val database = RideCompDatabase.build(context)
        val notes = "x".repeat(LARGE_VALUE)
        repeat(LARGE_ROWS) { database.settingsDao().upsert(SettingEntity("$DAMAGED_KEY$it", notes)) }
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val live = context.getDatabasePath(DbNames.DATABASE_FILE)
        val good = live.readBytes()
        RandomAccessFile(live, "rw").use { file ->
            // Every page behind the first ones, so also the ones the copy has to read.
            var at = PAGE * SPARED_PAGES
            while (at < file.length()) {
                file.seek(at)
                file.write(ByteArray(PAGE_HEAD) { 0x7F })
                at += PAGE
            }
        }
        val target = File(context.cacheDir, SNAPSHOT_NAME)
        try {
            val error = assertFailsWith<BackupArchiveException> {
                RoomBackupDatabase(context, database, dispatchers, logger).snapshot(target)
            }
            assertEquals(BackupError.INVALID_DATABASE, error.error)
        } finally {
            database.close()
            live.writeBytes(good)
            target.delete()
            RideCompDatabase.build(context).run {
                repeat(LARGE_ROWS) { settingsDao().delete("$DAMAGED_KEY$it") }
                close()
            }
        }
    }

    /** Decides if a backup is needed (Phase 30): every change of a ride counts, a setting only for the button. */
    @Test
    fun change_stamp_follows_rides_and_settings() = runTest {
        val database = RideCompDatabase.build(context)
        val rides = ActivityRepositoryImpl(
            database.activityDao(),
            database.trackPointDao(),
            database.eventDao(),
            database.lapDao(),
            dispatchers,
        )
        val backup = RoomBackupDatabase(context, database, dispatchers, logger)
        suspend fun stamps() = backup.changeStamp(StampScope.RIDES) to backup.changeStamp(StampScope.ALL)

        val empty = stamps()
        assertEquals(empty, stamps())
        val id = rides.create(NewActivity("stamp-test", "Ride", 1))
        assertEquals(empty.first, stamps().first)
        rides.finish(id, "Ride", RideTotals(), 2)
        val finished = stamps()
        assertNotEquals(empty.first, finished.first)
        assertNotEquals(empty.second, finished.second)
        rides.edit(id, RideEdit("Ride", bikeId = null, note = "Rem bunyi"))
        assertNotEquals(finished.first, stamps().first)
        val renamed = stamps()
        database.settingsDao().upsert(SettingEntity("stamp.test", "1"))
        assertEquals(renamed.first, stamps().first)
        assertNotEquals(renamed.second, stamps().second)
        database.settingsDao().delete("stamp.test")
        rides.delete(id)
        assertEquals(empty.first, stamps().first)
        assertTrue(backup.sizeBytes() > 0)
        database.close()
    }

    private companion object {
        const val SNAPSHOT_NAME = "snapshot-test.db"
        const val DAMAGED_KEY = "test.damaged."
        const val LARGE_VALUE = 3_000
        const val LARGE_ROWS = 200
        const val PAGE = 4_096L
        const val PAGE_HEAD = 64
        const val SPARED_PAGES = 100
    }
}
