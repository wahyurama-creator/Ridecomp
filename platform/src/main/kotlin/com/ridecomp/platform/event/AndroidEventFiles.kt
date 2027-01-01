package com.ridecomp.platform.event

import android.content.Context
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.EventFiles
import com.ridecomp.core.source.Logger
import java.io.File
import java.io.IOException
import kotlinx.coroutines.withContext

/**
 * Downloaded events in `noBackupFilesDir` (T39.5): a new phone gets them from the site again. Every name is made by
 * the app itself (SEC-IN-04).
 */
class AndroidEventFiles(
    private val parent: () -> File,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : EventFiles {
    constructor(context: Context, dispatchers: DispatcherProvider, logger: Logger) :
        this({ context.noBackupFilesDir }, dispatchers, logger)

    // Resolved on the IO thread: `noBackupFilesDir` creates the folder (STB-01).
    private val directory by lazy { File(parent(), DIRECTORY).apply { mkdirs() } }

    override suspend fun names(): Set<String> = withContext(dispatchers.io) { directory.list().orEmpty().toSet() }

    override suspend fun read(name: String): ByteArray? = withContext(dispatchers.io) {
        try {
            File(directory, name).takeIf { it.exists() }?.readBytes()
        } catch (error: IOException) {
            logger.warn(TAG, error) { "Event file unreadable" }
            null
        }
    }

    override suspend fun write(name: String, bytes: ByteArray): Boolean = withContext(dispatchers.io) {
        val new = File(directory, name + NEW)
        try {
            new.writeBytes(bytes)
            new.renameTo(File(directory, name))
        } catch (error: IOException) {
            logger.warn(TAG, error) { "Event file not stored" }
            new.delete()
            false
        }
    }

    override suspend fun delete(name: String) {
        withContext(dispatchers.io) { File(directory, name).delete() }
    }

    private companion object {
        const val TAG = "Events"
        const val DIRECTORY = "events"

        /** While a file is written; one that stays behind is deleted with the old images. */
        const val NEW = ".new"
    }
}
