package com.ridecomp.platform.backup

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.StatFs
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.ridecomp.core.usecase.BackupFiles
import com.ridecomp.platform.export.ExportPaths
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Files of backup & restore (12-FEATURE-SPECS §12): work folders in internal cache, deleted by the use
 * cases; documents only where the rider chose them with SAF (SEC-BK-04); the pre-restore safety copy in
 * internal storage (SEC-STO-01).
 */
class AndroidBackupFiles(private val context: Context) : BackupFiles {
    // Lazy: filesDir touches the disk, and this class is made while the first screen is drawn.
    private val exportDir by lazy { File(context.filesDir, ExportPaths.EXPORT_DIRECTORY) }

    override val appVersion: String by lazy {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        } catch (_: PackageManager.NameNotFoundException) {
            ""
        }
    }

    override val phoneName: String =
        if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) {
            Build.MODEL
        } else {
            "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        }

    // Without the 500 MB Android keeps back: a phone that is nearly full needs its backup most (T10.24).
    override fun freeBytes(): Long = StatFs(context.cacheDir.path).availableBytes

    override fun downloadFile(): File = File(File(context.cacheDir, WORK_DIRECTORY).apply { mkdirs() }, DOWNLOAD_FILE)

    override fun uriOf(file: File): String = file.toUri().toString()

    /** Folders of an earlier process that was killed halfway; read once, before the first new one. */
    private val hasClearedLeftovers by lazy {
        File(context.cacheDir, WORK_DIRECTORY).listFiles { file -> file.isDirectory }.orEmpty()
            .all { it.deleteRecursively() }
    }

    override fun newWorkDir(): File {
        hasClearedLeftovers
        return File(File(context.cacheDir, WORK_DIRECTORY), UUID.randomUUID().toString()).apply { mkdirs() }
    }

    override fun exportedFitFiles(): List<File> =
        exportDir.listFiles { file -> file.isFile && file.extension.equals(FIT_EXTENSION, ignoreCase = true) }
            .orEmpty()
            .sortedBy { it.name }

    override fun restoreFitFiles(files: List<File>) {
        exportDir.mkdirs()
        files.filter { it.isFile }.forEach { it.copyTo(File(exportDir, it.name), overwrite = true) }
    }

    override fun openOutput(uri: String): OutputStream =
        context.contentResolver.openOutputStream(uri.toUri(), WRITE_TRUNCATE)
            ?: throw FileNotFoundException("Document not writable")

    override fun openInput(uri: String): InputStream =
        context.contentResolver.openInputStream(uri.toUri()) ?: throw FileNotFoundException("Document not readable")

    // Not every place can delete, and each answers with its own exception.
    override fun delete(uri: String): Boolean =
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri.toUri()) }.getOrDefault(false)

    override fun emergencyBackupFile(): File =
        File(File(context.filesDir, BACKUP_DIRECTORY).apply { mkdirs() }, EMERGENCY_FILE)

    private companion object {
        const val WORK_DIRECTORY = "backup-work"
        const val DOWNLOAD_FILE = "from-drive.rcbackup"
        const val BACKUP_DIRECTORY = "backups"
        const val EMERGENCY_FILE = "before-restore.rcbackup"
        const val FIT_EXTENSION = "fit"

        /** "wt": replace the document content instead of writing over its beginning. */
        const val WRITE_TRUNCATE = "wt"
    }
}
