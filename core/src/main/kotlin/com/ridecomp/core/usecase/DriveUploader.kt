package com.ridecomp.core.usecase

import com.ridecomp.core.config.DriveConfig
import com.ridecomp.core.engine.backup.BackupArchiveException
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.engine.backup.BackupKey
import com.ridecomp.core.engine.backup.DriveRetention
import com.ridecomp.core.engine.backup.sha256
import com.ridecomp.core.model.DriveBackupInfo
import com.ridecomp.core.model.DriveBackupState
import com.ridecomp.core.model.DriveError
import com.ridecomp.core.model.DriveStamps
import com.ridecomp.core.model.DriveUpload
import com.ridecomp.core.model.PendingDriveUpload
import com.ridecomp.core.source.DriveBackupStore
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.asSuccess
import com.ridecomp.core.util.flatMap
import com.ridecomp.core.util.getOrNull
import com.ridecomp.core.util.runCatchingCancellable
import java.io.File
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Archive and safety steps of one upload, grouped to keep the constructor short (KT-05). */
public class DriveArchiver(
    private val writer: BackupWriter,
    private val database: BackupDatabase,
    private val files: BackupFiles,
) {
    public val phoneName: String get() = files.phoneName

    public suspend fun stamp(scope: StampScope): String = database.changeStamp(scope)

    public suspend fun hasSpace(): Boolean = writer.hasSpace()

    /** Runs [block] with a finished, locked archive that is deleted afterwards. */
    public suspend fun <T> withArchive(
        key: BackupKey,
        block: suspend (File, BackupWritten) -> Outcome<T, DriveError>,
    ): Outcome<T, DriveError> {
        val work = files.newWorkDir()
        return try {
            val archive = File(work, ARCHIVE_NAME)
            val written = writer.write(archive.outputStream(), key)
            block(archive, written)
        } catch (e: BackupArchiveException) {
            val isDamaged = e.error == BackupError.INVALID_DATABASE
            (if (isDamaged) DriveError.DAMAGED_DATABASE else DriveError.WRITE_FAILED).asFailure()
        } catch (_: IOException) {
            DriveError.WRITE_FAILED.asFailure()
        } finally {
            work.deleteRecursively()
        }
    }

    private companion object {
        const val ARCHIVE_NAME = "drive.rcbackup"
    }
}

/**
 * Sends the locked archive and proves that it arrived. Nothing old is deleted before the new file is known to be
 * whole, and an upload whose end was not seen is looked up first, so no file is sent twice.
 */
public class DriveUploader(
    private val calls: DriveCalls,
    private val store: DriveBackupStore,
    private val archiver: DriveArchiver,
    private val zone: ZoneId,
    private val logger: Logger,
) {
    internal suspend fun stamp(scope: StampScope): String = archiver.stamp(scope)

    /** The rider emptied the folder: a new backup is needed, although nothing changed on the phone. */
    internal suspend fun isGoneFromDrive(fileId: String?): Boolean {
        val reply = fileId?.let { id -> calls.run { find(it, id) } } ?: return false
        return reply == Outcome.Success(null) || reply == Outcome.Failure(DriveError.NOT_FOUND)
    }

    /** The backup, with its result noted for the screen. */
    internal suspend fun upload(state: DriveBackupState, stamps: DriveStamps): DriveRunResult =
        when (val outcome = send(state, stamps)) {
            is Outcome.Success -> DriveRunResult.Done(outcome.value)
            is Outcome.Failure -> failed(state, outcome.error)
        }

    private suspend fun failed(state: DriveBackupState, error: DriveError): DriveRunResult {
        logger.info(TAG) { "Drive backup failed: $error" }
        store.save(state) { it.copy(problem = error) }
        return DriveRunResult.Failed(error)
    }

    /** Something nobody foresaw (a broken database, a key store that fails): told, never a crash at every start. */
    internal suspend fun crashed(cause: Throwable): DriveRunResult {
        logger.warn(TAG, cause) { "Drive backup crashed" }
        return runCatchingCancellable { failed(store.get(), DriveError.WRITE_FAILED) }
            .getOrDefault(DriveRunResult.Failed(DriveError.WRITE_FAILED))
    }

    @Suppress("ReturnCount") // One early-out per reason not to send.
    private suspend fun send(state: DriveBackupState, stamps: DriveStamps): Outcome<DriveBackupInfo, DriveError> {
        val key = state.key ?: return DriveError.ACCESS_LOST.asFailure()
        val earlier = when (val reply = settlePending(state, stamps)) {
            is Outcome.Failure -> return reply
            is Outcome.Success -> reply.value
        }
        if (earlier.done != null && earlier.done.stamps == stamps) return earlier.done.info.asSuccess()
        if (!archiver.hasSpace()) return DriveError.PHONE_FULL.asFailure()
        // Asked first: making the archive is a lot of work for nothing when Drive is full or cannot be reached.
        val space = when (val reply = calls.run { account(it) }) {
            is Outcome.Failure -> return reply
            is Outcome.Success -> reply.value.freeBytes ?: Long.MAX_VALUE
        }
        if (space < (state.last?.sizeBytes ?: 0)) return DriveError.DRIVE_FULL.asFailure()
        return archiver.withArchive(key) { archive, written ->
            val info = DriveBackupInfo(written.createdAtMs, written.activityCount, archive.length())
            if (space < info.sizeBytes) return@withArchive DriveError.DRIVE_FULL.asFailure()
            prepare(state, earlier.freeId, stamps, info, archive).flatMap { transfer(state, it, archive) }
        }
    }

    /** What became of an upload whose end was not seen; [freeId] can be used for the next one. */
    private class Earlier(val done: PendingDriveUpload? = null, val freeId: String? = null)

    @Suppress("ReturnCount") // Nothing pending, no answer, or an answer.
    private suspend fun settlePending(
        state: DriveBackupState,
        stamps: DriveStamps,
    ): Outcome<Earlier, DriveError> {
        val pending = state.pending ?: return Earlier().asSuccess()
        val found = when (val reply = calls.run { find(it, pending.fileId) }) {
            // The id is taken by something that is no backup (in the bin, for example): use a new one.
            is Outcome.Failure -> return if (reply.error == DriveError.NOT_FOUND) Earlier().asSuccess() else reply
            is Outcome.Success -> reply.value
        }
        return when {
            found == null -> Earlier(freeId = pending.fileId)
            found.sha256 == pending.sha256 && found.sizeBytes == pending.info.sizeBytes -> {
                record(state, pending, isCurrent = pending.stamps.rides == stamps.rides)
                Earlier(done = pending)
            }
            // Damaged: gone before the next one is sent, or it would count as a good backup.
            else -> when (val reply = calls.run { delete(it, pending.fileId) }) {
                is Outcome.Failure -> return reply
                is Outcome.Success -> Earlier()
            }
        }.asSuccess()
    }

    private suspend fun prepare(
        state: DriveBackupState,
        freeId: String?,
        stamps: DriveStamps,
        info: DriveBackupInfo,
        archive: File,
    ): Outcome<PendingDriveUpload, DriveError> {
        val context = currentCoroutineContext()
        val id = freeId?.asSuccess() ?: calls.run { newId(it) }
        return id.flatMap { fileId ->
            val pending = PendingDriveUpload(fileId, stamps, info, archive.sha256 { context.ensureActive() })
            // Before sending: a lost reply must not lead to a second file.
            store.save(state) { it.copy(pending = pending) }
            pending.asSuccess()
        }
    }

    private suspend fun transfer(
        state: DriveBackupState,
        pending: PendingDriveUpload,
        archive: File,
    ): Outcome<DriveBackupInfo, DriveError> {
        val phoneId = state.phoneId ?: return DriveError.ACCESS_LOST.asFailure()
        val upload = { folderId: String ->
            DriveUpload(
                fileId = pending.fileId,
                folderId = folderId,
                fileName = BackupFileNames.suggest(pending.info.atMs, zone),
                phoneId = phoneId,
                phoneName = archiver.phoneName,
                rideCount = pending.info.rideCount,
                sizeBytes = pending.info.sizeBytes,
            )
        }
        val session = calls.run { token -> folder(token).flatMap { startUpload(token, upload(it)) } }
        return session.flatMap { sendWithRetries(it, archive) }
            .flatMap { calls.run { token -> find(token, pending.fileId) } }
            .flatMap { file ->
                if (file?.sha256 == pending.sha256 && file.sizeBytes == pending.info.sizeBytes) {
                    record(state, pending, isCurrent = true)
                    deleteOld(phoneId)
                    pending.info.asSuccess()
                } else {
                    dropDamaged(state, pending.fileId)
                    DriveError.CHECKSUM_MISMATCH.asFailure()
                }
            }
    }

    private suspend fun sendWithRetries(session: String, archive: File): Outcome<Unit, DriveError> {
        repeat(DriveConfig.MAX_RESUMES) {
            val reply = calls.api.send(session, archive)
            if (reply != Outcome.Failure(DriveError.OFFLINE)) return reply
            delay(DriveConfig.RESUME_DELAY_MS)
        }
        return calls.api.send(session, archive)
    }

    /** Not cancelled halfway: the file is on Drive, so this phone must know it. Rides are safe if it [isCurrent]. */
    private suspend fun record(state: DriveBackupState, pending: PendingDriveUpload, isCurrent: Boolean) =
        withContext(NonCancellable) {
            store.save(state) {
                it.copy(
                    last = pending.info,
                    lastFileId = pending.fileId,
                    stamps = pending.stamps,
                    pending = null,
                    problem = null,
                    unsafeSinceMs = if (isCurrent) null else it.unsafeSinceMs,
                )
            }
        }

    /** A failure here costs only some space; the next backup tidies up. */
    private suspend fun deleteOld(phoneId: String) {
        val files = calls.run { list(it) }.getOrNull().orEmpty()
        DriveRetention.toDelete(files, phoneId).forEach { file -> calls.run { delete(it, file.id) } }
    }

    private suspend fun dropDamaged(state: DriveBackupState, fileId: String) {
        // Not deleted: it stays noted, and the next run removes it first.
        if (calls.run { delete(it, fileId) } is Outcome.Success) store.save(state) { it.copy(pending = null) }
    }

    private companion object {
        const val TAG = "DriveBackup"
    }
}

/**
 * Nothing is noted when the rider disconnected or changed the password since [started]: that run then says
 * nothing about the new account or password.
 */
internal suspend fun DriveBackupStore.save(started: DriveBackupState, change: (DriveBackupState) -> DriveBackupState) {
    update { if (it.account == started.account && it.key == started.key) change(it) else it }
}
