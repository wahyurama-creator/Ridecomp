package com.ridecomp.platform.site

import android.content.Context
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.SiteFiles
import java.io.File
import java.io.IOException
import kotlinx.coroutines.withContext

/**
 * Downloaded files of the site in the [folder] of `noBackupFilesDir` (T39.5, T39.10): a new phone gets them from
 * the site again. Every name is made by the app itself (SEC-IN-04).
 */
class AndroidSiteFiles(
    private val parent: () -> File,
    private val folder: String,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : SiteFiles {
    constructor(context: Context, folder: String, dispatchers: DispatcherProvider, logger: Logger) :
        this({ context.noBackupFilesDir }, folder, dispatchers, logger)

    // Resolved on the IO thread: `noBackupFilesDir` creates the folder (STB-01).
    private val directory by lazy { File(parent(), folder).apply { mkdirs() } }

    override suspend fun names(): Set<String> = withContext(dispatchers.io) { directory.list().orEmpty().toSet() }

    override suspend fun read(name: String): ByteArray? = withContext(dispatchers.io) {
        try {
            File(directory, name).takeIf { it.exists() }?.readBytes()
        } catch (error: IOException) {
            logger.warn(TAG, error) { "$name unreadable" }
            null
        }
    }

    override suspend fun write(name: String, bytes: ByteArray): Boolean = withContext(dispatchers.io) {
        val new = File(directory, name + NEW)
        try {
            new.writeBytes(bytes)
            new.renameTo(File(directory, name))
        } catch (error: IOException) {
            logger.warn(TAG, error) { "$name not stored" }
            new.delete()
            false
        }
    }

    override suspend fun delete(name: String) {
        withContext(dispatchers.io) { File(directory, name).delete() }
    }

    companion object {
        const val EVENTS = "events"
        const val CITIES = "cities"
        private const val TAG = "Site"

        /** While a file is written; one that stays behind is deleted with the old files. */
        private const val NEW = ".new"
    }
}
