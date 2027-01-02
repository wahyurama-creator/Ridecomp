package com.ridecomp.data.backup

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.os.CancellationSignal
import android.os.OperationCanceledException
import com.ridecomp.core.engine.backup.BackupArchiveException
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.engine.backup.forEachPiece
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.usecase.BackupDatabase
import com.ridecomp.core.usecase.StampScope
import com.ridecomp.data.db.DamagedDatabase
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.RideCompDatabase
import com.ridecomp.data.mapper.SettingsKeys
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Database side of backup & restore (12-FEATURE-SPECS §12).
 *
 * Snapshot: the database file and its WAL are copied while a write transaction blocks writers, so the pair
 * is consistent on every Android version (no `VACUUM INTO` before Android 11). The copy is then opened on
 * its own: the WAL is folded in, emergency contacts are deleted and the file is vacuumed so their old pages
 * are gone too (SEC-BK-01, SEC-SMS-05).
 *
 * Restore: the candidate is checked (integrity, schema version, expected tables) and staged next to the
 * live database; [PendingRestore] swaps it before Room opens on the next start (SEC-BK-03).
 */
class RoomBackupDatabase(
    private val context: Context,
    private val database: RideCompDatabase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : BackupDatabase {
    override val schemaVersion: Int = RideCompDatabase.VERSION

    override suspend fun sizeBytes(): Long = withContext(dispatchers.io) {
        val live = context.getDatabasePath(DbNames.DATABASE_FILE)
        live.length() + File(live.path + WAL_SUFFIX).length()
    }

    override suspend fun changeStamp(scope: StampScope): String = withContext(dispatchers.io) {
        val digest = MessageDigest.getInstance(DIGEST)
        val readable = database.openHelper.readableDatabase
        val queries = when (scope) {
            StampScope.RIDES -> listOf(RIDES_STAMP)
            StampScope.ALL -> readable.query(TABLES).use { tables ->
                buildList { while (tables.moveToNext()) add(tables.getString(0)) }
            }.filterNot { it in NOT_IN_STAMP }.map { "SELECT * FROM `$it` ORDER BY rowid" }
        }
        queries.forEach { query -> readable.query(query).use { digest.updateWith(it) } }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Every value with its length, so "ab"+"c" and "a"+"bc" differ. */
    private fun MessageDigest.updateWith(rows: Cursor) {
        while (rows.moveToNext()) {
            repeat(rows.columnCount) { column ->
                val value = when (rows.getType(column)) {
                    Cursor.FIELD_TYPE_NULL -> null
                    Cursor.FIELD_TYPE_BLOB -> rows.getBlob(column)
                    else -> rows.getString(column).toByteArray()
                }
                update("${value?.size}:".toByteArray())
                value?.let(::update)
            }
        }
    }

    override suspend fun isIntact(snapshot: File): Boolean = withContext(dispatchers.io) {
        stoppable { signal -> validate(snapshot, signal) } == null
    }

    override suspend fun snapshot(target: File): Unit = withContext(dispatchers.io) {
        try {
            copyLive(target)
            stoppable { signal -> clean(target, signal) }
        } catch (e: SQLiteFullException) {
            throw notCopied(e, BackupError.WRITE_FAILED)
        } catch (e: SQLiteDiskIOException) {
            throw notCopied(e, BackupError.WRITE_FAILED)
        } catch (e: SQLiteException) {
            throw notCopied(e, BackupError.INVALID_DATABASE)
        }
        listOf(WAL_SUFFIX, SHM_SUFFIX).forEach { File(target.path + it).delete() }
    }

    private fun notCopied(cause: SQLiteException, error: BackupError): BackupArchiveException {
        logger.warn(TAG, cause) { "Database cannot be copied" }
        return BackupArchiveException(error)
    }

    private suspend fun copyLive(target: File) {
        val live = context.getDatabasePath(DbNames.DATABASE_FILE)
        val liveWal = File(live.path + WAL_SUFFIX)
        val job = currentCoroutineContext()
        val writable = database.openHelper.writableDatabase
        writable.beginTransaction()
        try {
            live.copyInPieces(target) { job.ensureActive() }
            if (liveWal.exists()) liveWal.copyInPieces(File(target.path + WAL_SUFFIX)) { job.ensureActive() }
        } finally {
            writable.endTransaction()
        }
    }

    private fun File.copyInPieces(target: File, checkpoint: () -> Unit) {
        target.outputStream().use { output ->
            forEachPiece(checkpoint) { buffer, size -> output.write(buffer, 0, size) }
        }
    }

    private fun clean(target: File, signal: CancellationSignal) {
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READWRITE).use { copy ->
            copy.execSQL("DELETE FROM `${DbNames.TABLE_EMERGENCY_CONTACTS}`")
            copy.execSQL(
                "UPDATE `${DbNames.TABLE_SETTINGS}` SET value = ? WHERE `key` = ?",
                arrayOf(false.toString(), SettingsKeys.SAFETY_ENABLED),
            )
            // Measured on this phone; a backup may be restored on another one (T27.7).
            copy.execSQL(
                "DELETE FROM `${DbNames.TABLE_SETTINGS}` WHERE `key` IN (?, ?, ?, ?)",
                arrayOf(
                    SettingsKeys.MAP_STUTTER_SEEN,
                    SettingsKeys.MAP_STUTTER_ASKING,
                    SettingsKeys.MAP_STUTTER_KEPT,
                    SettingsKeys.MAP_STUTTER_PHONE,
                ),
            )
            // Single-file archive member, and deleted rows physically removed. Without a journal: a copy that
            // is not finished is thrown away, and the journal made this step 100 times slower (T10.24).
            copy.rawQuery(JOURNAL_MODE_OFF, null).use { it.moveToFirst() }
            // As a query: only those can be stopped halfway.
            copy.rawQuery(VACUUM, null, signal).use { it.moveToFirst() }
        }
    }

    /** Long SQLite work that ends at once when the coroutine is cancelled, e.g. because a ride starts. */
    private suspend fun <T> stoppable(block: (CancellationSignal) -> T): T = coroutineScope {
        val signal = CancellationSignal()
        val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                signal.cancel()
            }
        }
        try {
            block(signal)
        } catch (e: OperationCanceledException) {
            throw CancellationException("Stopped").apply { initCause(e) }
        } finally {
            watcher.cancel()
        }
    }

    override suspend fun stageRestore(candidate: File): BackupError? = withContext(dispatchers.io) {
        val error = validate(candidate)
        if (error == null) PendingRestore.stage(context, candidate)
        error
    }

    private fun validate(candidate: File, signal: CancellationSignal? = null): BackupError? = try {
        SQLiteDatabase.openDatabase(candidate.path, null, SQLiteDatabase.OPEN_READONLY).use { inspect(it, signal) }
    } catch (e: SQLiteException) {
        logger.warn(TAG, e) { "Backup database cannot be opened" }
        BackupError.INVALID_DATABASE
    }

    private fun inspect(db: SQLiteDatabase, signal: CancellationSignal?): BackupError? {
        val integrity = db.rawQuery(INTEGRITY_CHECK, null, signal).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        val version = db.version
        val hasActivities = db.rawQuery(TABLE_EXISTS, arrayOf(DbNames.TABLE_ACTIVITIES)).use { it.moveToFirst() }
        return when {
            integrity != INTEGRITY_OK || !hasActivities || version < 1 -> BackupError.INVALID_DATABASE
            version > RideCompDatabase.VERSION -> BackupError.NEWER_SCHEMA
            else -> null
        }
    }

    private companion object {
        const val TAG = "BackupDatabase"
        const val DIGEST = "SHA-256"

        /** What the rider sees of a ride. Values worked out later (training load, file paths) are left out. */
        const val RIDES_STAMP = "SELECT uuid, name, ended_at, moving_s, distance_m, bike_id, note " +
            "FROM `${DbNames.TABLE_ACTIVITIES}` WHERE status = '${DbNames.ActivityStatus.FINISHED}' ORDER BY id"
        const val TABLES = "SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name"

        /** Large or not in a backup. */
        val NOT_IN_STAMP = setOf(
            DbNames.TABLE_TRACK_POINTS,
            DbNames.TABLE_EMERGENCY_CONTACTS,
            "sqlite_sequence",
            "android_metadata",
            "room_master_table",
        )
        const val WAL_SUFFIX = "-wal"
        const val SHM_SUFFIX = "-shm"
        const val INTEGRITY_CHECK = "PRAGMA integrity_check"
        const val INTEGRITY_OK = "ok"
        const val JOURNAL_MODE_OFF = "PRAGMA journal_mode = OFF"
        const val VACUUM = "VACUUM"
        const val TABLE_EXISTS = "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?"
    }
}

/**
 * The restored database waits next to the live one until the next start, then replaces it before Room
 * opens. A rename within one folder is atomic: either the old or the new data, never a mix.
 */
object PendingRestore {
    internal const val PENDING_SUFFIX = ".pending"
    private const val STAGING_SUFFIX = ".staging"
    private val SIDE_FILES = listOf("-wal", "-shm", "-journal")

    internal fun stage(context: Context, candidate: File) {
        val live = context.getDatabasePath(DbNames.DATABASE_FILE)
        val staging = File(live.path + STAGING_SUFFIX)
        candidate.copyTo(staging, overwrite = true)
        if (!staging.renameTo(File(live.path + PENDING_SUFFIX))) error("Cannot stage restored database")
        // The missing rides come back with it.
        DamagedDatabase.notice(live).delete()
    }

    /** Called once before the database is first opened (`RestoringOpenHelperFactory`). True when applied. */
    fun applyIfPresent(context: Context): Boolean {
        val live = context.getDatabasePath(DbNames.DATABASE_FILE)
        val pending = File(live.path + PENDING_SUFFIX)
        if (!pending.exists()) return false
        SIDE_FILES.forEach { File(live.path + it).delete() }
        return pending.renameTo(live)
    }
}
