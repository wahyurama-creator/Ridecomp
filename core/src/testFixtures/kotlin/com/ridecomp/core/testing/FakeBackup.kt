package com.ridecomp.core.testing

import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.source.AppRestarter
import com.ridecomp.core.usecase.BackupDatabase
import com.ridecomp.core.usecase.BackupFiles
import com.ridecomp.core.usecase.BackupStateRepository
import com.ridecomp.core.usecase.StampScope
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** "Database" = a text file; staging copies the candidate to [staged]. */
public class FakeBackupDatabase(private val root: File, override val schemaVersion: Int = 4) : BackupDatabase {
    public var content: String = "rides"
    public var staged: String? = null
    public var stageError: BackupError? = null
    public var isIntact: Boolean = true
    public var snapshotError: Exception? = null
    public var snapshots: Int = 0

    /** A snapshot waits for this, as a large database takes long. */
    public var gate: CompletableDeferred<Unit>? = null
    public var ridesStamp: String = "rides-1"
    public var allStamp: String = "all-1"
    public var size: Long = 100

    override suspend fun sizeBytes(): Long = size

    override suspend fun changeStamp(scope: StampScope): String = when (scope) {
        StampScope.RIDES -> ridesStamp
        StampScope.ALL -> allStamp
    }

    override suspend fun isIntact(snapshot: File): Boolean = isIntact

    override suspend fun snapshot(target: File) {
        snapshots++
        gate?.await()
        snapshotError?.let { throw it }
        target.writeText(content)
    }

    override suspend fun stageRestore(candidate: File): BackupError? {
        stageError?.let { return it }
        staged = candidate.readText()
        return null
    }
}

/** Documents are files named by their "uri" inside [root]. */
public class FakeBackupFiles(private val root: File) : BackupFiles {
    override val appVersion: String = "test"
    override val phoneName: String = "Test phone"
    public var free: Long = Long.MAX_VALUE

    override fun freeBytes(): Long = free

    override fun downloadFile(): File = File(root, "download.rcbackup")

    override fun uriOf(file: File): String = file.name

    public val fitDir: File = File(root, "fit").apply { mkdirs() }
    public val restoredFit: MutableList<String> = mutableListOf()
    private var workDirs = 0

    override fun newWorkDir(): File = File(root, "work${workDirs++}").apply { mkdirs() }

    override fun exportedFitFiles(): List<File> = fitDir.listFiles().orEmpty().sortedBy { it.name }

    override fun restoreFitFiles(files: List<File>) {
        restoredFit += files.map { it.readText() }
    }

    public var openError: Exception? = null

    override fun openOutput(uri: String): OutputStream {
        openError?.let { throw it }
        return File(root, uri).outputStream()
    }

    override fun openInput(uri: String): InputStream {
        openError?.let { throw it }
        return File(root, uri).inputStream()
    }

    /** False for a place that does not let apps delete. */
    public var canDelete: Boolean = true

    override fun delete(uri: String): Boolean = canDelete && File(root, uri).delete()

    override fun emergencyBackupFile(): File = File(root, "emergency.rcbackup")
}

public class FakeBackupStateRepository : BackupStateRepository {
    public val lastBackupAtMs: MutableStateFlow<Long?> = MutableStateFlow(null)
    public val countAtBackup: MutableStateFlow<Int> = MutableStateFlow(0)
    public val snoozedUntilMs: MutableStateFlow<Long?> = MutableStateFlow(null)

    override fun observeLastBackupAtMs(): Flow<Long?> = lastBackupAtMs

    override fun observeActivityCountAtBackup(): Flow<Int> = countAtBackup

    override fun observeReminderSnoozedUntilMs(): Flow<Long?> = snoozedUntilMs

    override suspend fun recordBackup(atMs: Long, activityCount: Int) {
        lastBackupAtMs.value = atMs
        countAtBackup.value = activityCount
    }

    override suspend fun snoozeReminder(untilMs: Long) {
        snoozedUntilMs.value = untilMs
    }
}

public class FakeAppRestarter : AppRestarter {
    public var restarts: Int = 0
        private set

    override fun restart() {
        restarts++
    }
}
