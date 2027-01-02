package com.ridecomp.core.usecase

import com.ridecomp.core.engine.backup.BackupArchiveConfig
import com.ridecomp.core.model.DriveBackupFile
import com.ridecomp.core.model.DriveError
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.asSuccess
import com.ridecomp.core.util.flatMap
import com.ridecomp.core.util.map
import kotlinx.coroutines.withContext

/** Backups of all phones on the connected account, newest first. */
public class ListDriveBackupsUseCase(private val calls: DriveCalls) {
    public suspend operator fun invoke(): Outcome<List<DriveBackupFile>, DriveError> =
        calls.run { list(it) }.map { files -> files.sortedByDescending { it.createdAtMs } }
}

/**
 * Brings one backup to the phone, whole and checked, and returns its address for the normal restore
 * ([ReadBackupSummaryUseCase], [RestoreBackupUseCase]). The rides on the phone are not touched.
 */
public class DownloadDriveBackupUseCase(
    private val calls: DriveCalls,
    private val files: BackupFiles,
    private val dispatchers: DispatcherProvider,
) {
    public suspend operator fun invoke(file: DriveBackupFile): Outcome<String, DriveError> =
        withContext(dispatchers.io) {
            val target = files.downloadFile()
            val isDone = when {
                file.sizeBytes > BackupArchiveConfig.MAX_TOTAL_BYTES -> DriveError.BAD_RESPONSE.asFailure()
                files.freeBytes() < file.sizeBytes + BackupArchiveConfig.WORK_SPACE_MARGIN_BYTES ->
                    DriveError.PHONE_FULL.asFailure()
                else -> calls.run { download(it, file, target) }.flatMap {
                    if (target.length() == file.sizeBytes) Unit.asSuccess() else DriveError.BAD_RESPONSE.asFailure()
                }
            }
            if (isDone is Outcome.Failure) target.delete()
            isDone.map { files.uriOf(target) }
        }

    /** At the start of the app: the file is of no use after a restore, and until then it is locked. */
    public suspend fun clear() {
        withContext(dispatchers.io) { files.downloadFile().delete() }
    }
}
