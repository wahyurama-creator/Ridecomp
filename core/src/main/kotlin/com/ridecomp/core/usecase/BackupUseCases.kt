package com.ridecomp.core.usecase

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.backup.BackupArchiveConfig
import com.ridecomp.core.engine.backup.BackupArchiveException
import com.ridecomp.core.engine.backup.BackupArchiveReader
import com.ridecomp.core.engine.backup.BackupArchiveWriter
import com.ridecomp.core.engine.backup.BackupCrypto
import com.ridecomp.core.engine.backup.BackupCryptoConfig
import com.ridecomp.core.engine.backup.BackupDecryptionException
import com.ridecomp.core.engine.backup.BackupEntrySource
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.engine.backup.BackupKey
import com.ridecomp.core.engine.backup.BackupManifest
import com.ridecomp.core.engine.backup.BackupManifestCodec
import com.ridecomp.core.model.DriveBackupState
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.source.AppRestarter
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.DriveBackupStore
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideController
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.asSuccess
import com.ridecomp.core.util.runCatchingCancellable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Backup reminder rules (12-FEATURE-SPECS §12.4). */
public object BackupReminderConfig {
    public const val MIN_DAYS_SINCE_BACKUP: Long = 30
    public const val MIN_NEW_ACTIVITIES: Int = 5
    public const val SNOOZE_DAYS: Long = 7
    public const val MS_PER_DAY: Long = Units.SECONDS_PER_HOUR * HOURS_PER_DAY * Units.MS_PER_SECOND
}

private const val HOURS_PER_DAY = 24L

/** What a change stamp looks at. */
public enum class StampScope {
    /** The rides themselves: decides if an automatic backup is needed. */
    RIDES,

    /** Everything in a backup except recorded points, which only change together with their ride. */
    ALL,
}

/** The database side of a backup (implemented in :data). */
public interface BackupDatabase {
    public val schemaVersion: Int

    public suspend fun sizeBytes(): Long

    /** The same text as long as nothing in [scope] changed. */
    public suspend fun changeStamp(scope: StampScope): String

    /** False when [snapshot] is damaged: it must not replace good backups. */
    public suspend fun isIntact(snapshot: File): Boolean

    /** Consistent copy of the database into [target], without emergency contacts (SEC-BK-01). */
    public suspend fun snapshot(target: File)

    /** Validates [candidate] (integrity, schema version) and stages it to replace the database on next start. */
    public suspend fun stageRestore(candidate: File): BackupError?
}

/** Files and documents of a backup (implemented in :platform). */
public interface BackupFiles {
    public val appVersion: String

    /** Maker and model, to tell backups of several phones apart. */
    public val phoneName: String

    public fun freeBytes(): Long

    /** Where a backup from Drive is kept until the restore is done, and its address for [openInput]. */
    public fun downloadFile(): File

    public fun uriOf(file: File): String

    /** A fresh, empty folder in internal cache; the caller deletes it (SEC-BK-04). */
    public fun newWorkDir(): File

    /** FIT files already exported, included so the backup is useful outside the app. */
    public fun exportedFitFiles(): List<File>

    /** Puts restored FIT files back in the export folder. */
    public fun restoreFitFiles(files: List<File>)

    public fun openOutput(uri: String): OutputStream

    public fun openInput(uri: String): InputStream

    /** Removes a document this app could not finish; false when the place does not allow it. */
    public fun delete(uri: String): Boolean

    /** Local, unencrypted safety copy written before a restore (internal storage only). */
    public fun emergencyBackupFile(): File
}

/** Last backup facts, for the reminder (stored in `settings`). */
public interface BackupStateRepository {
    public fun observeLastBackupAtMs(): Flow<Long?>

    public fun observeActivityCountAtBackup(): Flow<Int>

    public fun observeReminderSnoozedUntilMs(): Flow<Long?>

    public suspend fun recordBackup(atMs: Long, activityCount: Int)

    public suspend fun snoozeReminder(untilMs: Long)
}

/** Result of writing one archive. */
public data class BackupWritten(val activityCount: Int, val createdAtMs: Long)

/** What the restore screen shows before the rider confirms (12-FEATURE-SPECS §12.5 step 1). */
public data class BackupSummary(val manifest: BackupManifest, val isEncrypted: Boolean)

/** Shared steps of creating an archive. */
public class BackupWriter(
    private val database: BackupDatabase,
    private val files: BackupFiles,
    private val activities: ActivityRepository,
    private val codec: BackupManifestCodec,
    private val clock: Clock,
) {
    /** Asked first: when the phone runs full, Android's own Downloads app stops and takes this one along (T10.24). */
    public suspend fun hasSpace(): Boolean = files.freeBytes() >=
        database.sizeBytes() * BackupArchiveConfig.WORK_SPACE_FACTOR + BackupArchiveConfig.WORK_SPACE_MARGIN_BYTES

    /** Streams a backup into [output] (closed at the end). */
    public suspend fun write(output: OutputStream, password: CharArray?): BackupWritten =
        write(output, isEncrypted = password != null) { raw ->
            password?.let { BackupCrypto.encrypt(raw, it) } ?: raw
        }

    /** As above for Drive: with a stored key, and only from an intact database. */
    public suspend fun write(output: OutputStream, key: BackupKey): BackupWritten =
        write(output, isEncrypted = true, isChecked = true) { BackupCrypto.encrypt(it, key) }

    private suspend fun write(
        output: OutputStream,
        isEncrypted: Boolean,
        isChecked: Boolean = false,
        wrap: (OutputStream) -> OutputStream,
    ): BackupWritten {
        val work = files.newWorkDir()
        try {
            val dbFile = File(work, DB_SNAPSHOT_NAME)
            database.snapshot(dbFile)
            if (isChecked && !database.isIntact(dbFile)) throw BackupArchiveException(BackupError.INVALID_DATABASE)
            val entries = listOf(BackupEntrySource(BackupArchiveConfig.DATABASE, dbFile)) + fitEntries()
            val count = activities.observeFinishedCount().first()
            val manifest = BackupManifest(
                appVersion = files.appVersion,
                dbSchemaVersion = database.schemaVersion,
                createdAtMs = clock.nowMs(),
                activityCount = count,
                isEncrypted = isEncrypted,
                checksums = emptyMap(),
            )
            val context = currentCoroutineContext()
            wrap(output.buffered(BackupArchiveConfig.COPY_BUFFER_BYTES)).use {
                BackupArchiveWriter(codec).write(it, manifest, entries) { context.ensureActive() }
            }
            return BackupWritten(count, manifest.createdAtMs)
        } finally {
            work.deleteRecursively()
        }
    }

    /** FIT names are made archive-safe and unique (the reader only accepts `[A-Za-z0-9_-]`). */
    private fun fitEntries(): List<BackupEntrySource> {
        val used = mutableSetOf<String>()
        return files.exportedFitFiles().map { file ->
            val base = file.nameWithoutExtension.replace(UNSAFE_CHARS, "_").take(MAX_NAME_LENGTH).ifEmpty { "ride" }
            var name = base
            var suffix = 1
            while (!used.add(name)) name = "${base}_${suffix++}"
            BackupEntrySource("${BackupArchiveConfig.FIT_DIR}$name$FIT_EXTENSION", file)
        }
    }

    private companion object {
        const val DB_SNAPSHOT_NAME = "snapshot.db"
        const val FIT_EXTENSION = ".fit"
        const val MAX_NAME_LENGTH = 90
        val UNSAFE_CHARS = Regex("[^A-Za-z0-9_-]")
    }
}

/** The backup to a file; [Finished] stays until the page has shown it. */
public sealed interface FileBackupStatus {
    public data object Idle : FileBackupStatus

    public data object Running : FileBackupStatus

    public data class Finished(val result: Outcome<Int, BackupError>) : FileBackupStatus
}

/**
 * "Create backup" to a document chosen with SAF (12-FEATURE-SPECS §12.3). Single instance with its own [scope]:
 * leaving the page does not stop it (T10.24).
 */
public class CreateBackupUseCase(
    private val writer: BackupWriter,
    private val files: BackupFiles,
    private val state: BackupStateRepository,
    private val controller: RideController,
    private val scope: CoroutineScope,
    private val logger: Logger,
) {
    private val current = MutableStateFlow<FileBackupStatus>(FileBackupStatus.Idle)

    public val status: StateFlow<FileBackupStatus> = current.asStateFlow()

    /** Does nothing while one runs. [password] is wiped after use. */
    public operator fun invoke(uri: String, password: CharArray?) {
        if (current.getAndUpdate { FileBackupStatus.Running } == FileBackupStatus.Running) return
        scope.launch {
            val result = try {
                create(uri, password)
            } finally {
                password?.fill(CLEARED)
            }
            current.value = FileBackupStatus.Finished(result)
        }
    }

    public fun resultShown() {
        current.update { if (it is FileBackupStatus.Finished) FileBackupStatus.Idle else it }
    }

    private suspend fun create(uri: String, password: CharArray?): Outcome<Int, BackupError> =
        when (val opened = open(uri)) {
            is Outcome.Success -> when (val result = opened.value.use { writeUnlessRiding(it, password) }) {
                is Outcome.Success -> {
                    state.recordBackup(result.value.createdAtMs, result.value.activityCount)
                    result.value.activityCount.asSuccess()
                }
                is Outcome.Failure -> if (files.delete(uri)) result else BackupError.BROKEN_FILE_LEFT.asFailure()
            }
            is Outcome.Failure -> opened.also { if (isEmpty(uri)) files.delete(uri) }
        }

    // Any error, here and while writing: the chosen place may be another app, with errors of its own.
    private suspend fun open(uri: String): Outcome<OutputStream, BackupError> = runCatchingCancellable {
        when {
            controller.liveRide.value.isRideInProgress() -> BackupError.RIDE_IN_PROGRESS.asFailure()
            !writer.hasSpace() -> BackupError.PHONE_FULL.asFailure()
            else -> files.openOutput(uri).asSuccess()
        }
    }.getOrElse(::failed)

    /** True for the file the picker just made. One with something in it may be an older backup. */
    private fun isEmpty(uri: String): Boolean =
        runCatching { files.openInput(uri).use { it.read() < 0 } }.getOrDefault(false)

    private suspend fun writeUnlessRiding(
        output: OutputStream,
        password: CharArray?,
    ): Outcome<BackupWritten, BackupError> = merge<Outcome<BackupWritten, BackupError>>(
        flow { emit(write(output, password)) },
        controller.liveRide.filter { it.isRideInProgress() }.map { BackupError.RIDE_IN_PROGRESS.asFailure() },
    ).first()

    private suspend fun write(output: OutputStream, password: CharArray?): Outcome<BackupWritten, BackupError> =
        runCatchingCancellable { writer.write(output, password).asSuccess() }.getOrElse(::failed)

    private fun failed(cause: Throwable): Outcome<Nothing, BackupError> {
        logger.warn(TAG, cause) { "Backup failed" }
        return BackupError.WRITE_FAILED.asFailure()
    }

    private companion object {
        const val TAG = "Backup"
    }
}

/** Reads the manifest of a chosen file; asks for the password first when the file is encrypted. */
public class ReadBackupSummaryUseCase(
    private val files: BackupFiles,
    private val codec: BackupManifestCodec,
    private val dispatchers: DispatcherProvider,
) {
    /** False for a file that is gone; reading its summary then says why. */
    public suspend fun isEncrypted(uri: String): Boolean = withContext(dispatchers.io) {
        try {
            hasLock(uri)
        } catch (_: IOException) {
            false
        }
    }

    private fun hasLock(uri: String): Boolean = files.openInput(uri).use { input ->
        val head = ByteArray(BackupCryptoConfig.MAGIC.size)
        val read = input.read(head)
        read == head.size && BackupCrypto.isEncrypted(head)
    }

    public suspend operator fun invoke(uri: String, password: CharArray?): Outcome<BackupSummary, BackupError> =
        withContext(dispatchers.io) {
            runBackupStep {
                val encrypted = hasLock(uri)
                files.openInput(uri).use { raw ->
                    val input = if (encrypted) BackupCrypto.decrypt(raw, password ?: CharArray(0)) else raw
                    BackupSummary(BackupArchiveReader(codec).readManifest(input), encrypted)
                }
            }
        }
}

/**
 * Restore (12-FEATURE-SPECS §12.5): an emergency copy of the current data first, then extract to a private
 * temporary folder, verify everything, and stage the database to be swapped atomically on the next app
 * start. Any failure leaves the current data untouched. Never during a ride.
 */
public class RestoreBackupUseCase(
    private val writer: BackupWriter,
    private val database: BackupDatabase,
    private val files: BackupFiles,
    private val codec: BackupManifestCodec,
    private val controller: RideController,
    private val dispatchers: DispatcherProvider,
) {
    public suspend operator fun invoke(uri: String, password: CharArray?): Outcome<BackupManifest, BackupError> {
        if (controller.liveRide.value.isRideInProgress()) return BackupError.RIDE_IN_PROGRESS.asFailure()
        return withContext(dispatchers.io) {
            val work = files.newWorkDir()
            try {
                runBackupStep {
                    val safetyCopy = File(work, SAFETY_COPY)
                    writer.write(safetyCopy.outputStream(), password = null)
                    val manifest = files.openInput(uri).use { raw ->
                        val input = if (password != null) BackupCrypto.decrypt(raw, password) else raw
                        BackupArchiveReader(codec).extract(input, work)
                    }
                    if (manifest.dbSchemaVersion > database.schemaVersion) {
                        throw BackupArchiveException(BackupError.NEWER_SCHEMA)
                    }
                    // Only now: the backup that was read may be the safety copy of the last restore itself.
                    safetyCopy.replace(files.emergencyBackupFile())
                    database.stageRestore(File(work, BackupArchiveConfig.DATABASE))?.let {
                        throw BackupArchiveException(it)
                    }
                    files.restoreFitFiles(File(work, BackupArchiveConfig.FIT_DIR).listFiles().orEmpty().toList())
                    manifest
                }
            } finally {
                work.deleteRecursively()
                password?.fill(CLEARED)
            }
        }
    }

    /** Whole or not at all, so a full phone never costs the older safety copy. */
    private fun File.replace(target: File) {
        val next = File(target.path + NEXT_SUFFIX)
        copyTo(next, overwrite = true)
        if (!next.renameTo(target)) throw IOException("Cannot keep the safety copy")
    }

    private companion object {
        const val SAFETY_COPY = "safety.rcbackup"
        const val NEXT_SUFFIX = ".next"
    }
}

/** The data as it was before the last restore. */
public data class SafetyCopy(val uri: String, val atMs: Long)

public class FindSafetyCopyUseCase(private val files: BackupFiles, private val dispatchers: DispatcherProvider) {
    /** Null when nothing was restored yet. */
    public suspend operator fun invoke(): SafetyCopy? = withContext(dispatchers.io) {
        files.emergencyBackupFile().takeIf { it.length() > 0 }?.let { SafetyCopy(files.uriOf(it), it.lastModified()) }
    }
}

/** Home card about backups; at most one at a time. */
public sealed interface BackupReminder {
    /** "Last backup 34 days ago" (12-FEATURE-SPECS §12.4), for riders without Drive backup. */
    public data class File(val daysSinceBackup: Long?, val newActivities: Int) : BackupReminder

    /** Rides have not reached Drive for a week. */
    public data class DriveBehind(val rideCount: Int) : BackupReminder

    /** "Do you still know your backup password?", once. */
    public data object DrivePassword : BackupReminder
}

public class ObserveBackupReminderUseCase(
    private val state: BackupStateRepository,
    private val activities: ActivityRepository,
    private val clock: Clock,
    private val drive: DriveBackupStore,
    private val rides: RideController,
) {
    public operator fun invoke(): Flow<BackupReminder?> = combine(
        file(),
        drive.observe(),
        state.observeReminderSnoozedUntilMs(),
        rides.followedAtRest(activities.observeFinishedCount()),
    ) { file, drive, snoozedUntil, count ->
        when {
            snoozedUntil != null && clock.nowMs() < snoozedUntil -> null
            drive.isConnected -> drive(drive, count)
            else -> file
        }
    }

    private fun drive(drive: DriveBackupState, count: Int): BackupReminder? = when {
        DriveReminders.isOverdue(drive, clock.nowMs()) ->
            // An edited or deleted ride counts as one.
            BackupReminder.DriveBehind(maxOf(1, count - (drive.last?.rideCount ?: 0)))
        DriveReminders.isPasswordDue(drive, clock.nowMs()) -> BackupReminder.DrivePassword
        else -> null
    }

    private fun file(): Flow<BackupReminder?> = combine(
        state.observeLastBackupAtMs(),
        state.observeActivityCountAtBackup(),
        rides.followedAtRest(activities.observeFinishedCount()),
    ) { lastAt, countAtBackup, count ->
        val now = clock.nowMs()
        val days = lastAt?.let { (now - it) / BackupReminderConfig.MS_PER_DAY }
        val newActivities = count - countAtBackup
        val isDue = (days == null || days > BackupReminderConfig.MIN_DAYS_SINCE_BACKUP) &&
            newActivities >= BackupReminderConfig.MIN_NEW_ACTIVITIES
        if (isDue) BackupReminder.File(days, newActivities) else null
    }
}

public class SnoozeBackupReminderUseCase(private val state: BackupStateRepository, private val clock: Clock) {
    public suspend operator fun invoke() {
        state.snoozeReminder(clock.nowMs() + BackupReminderConfig.SNOOZE_DAYS * BackupReminderConfig.MS_PER_DAY)
    }
}

/** Maps archive and crypto failures to user-facing errors; other I/O problems are WRITE_FAILED. */
private inline fun <T> runBackupStep(block: () -> T): Outcome<T, BackupError> = try {
    block().asSuccess()
} catch (e: BackupArchiveException) {
    e.error.asFailure()
} catch (_: BackupDecryptionException) {
    BackupError.WRONG_PASSWORD_OR_DAMAGED.asFailure()
} catch (_: java.util.zip.ZipException) {
    BackupError.NOT_A_BACKUP.asFailure()
} catch (_: IOException) {
    BackupError.WRITE_FAILED.asFailure()
}

private const val CLEARED = '\u0000'

/** After a successful restore the app restarts so the staged database replaces the old one (D-39). */
public class RestartAfterRestoreUseCase(private val restarter: AppRestarter) {
    public operator fun invoke() {
        restarter.restart()
    }
}

public object BackupFileNames {
    private val FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")
    private const val PREFIX = "RideComp_backup_"
    public const val EXTENSION: String = ".rcbackup"

    /** Shortest password accepted for an encrypted backup. */
    public const val MIN_PASSWORD_LENGTH: Int = 8

    /** `RideComp_backup_YYYYMMDD_HHMM.rcbackup` (12-FEATURE-SPECS §12.1). */
    public fun suggest(nowMs: Long, zone: ZoneId): String =
        PREFIX + FORMAT.format(Instant.ofEpochMilli(nowMs).atZone(zone)) + EXTENSION
}

public class SuggestBackupFileNameUseCase(private val clock: Clock, private val zone: ZoneId) {
    public operator fun invoke(): String = BackupFileNames.suggest(clock.nowMs(), zone)
}

public class ObserveLastBackupUseCase(private val state: BackupStateRepository) {
    public operator fun invoke(): Flow<Long?> = state.observeLastBackupAtMs()
}
