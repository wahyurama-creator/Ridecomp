package com.ridecomp.platform.map

import android.content.Context
import com.ridecomp.core.engine.map.OfflineMapConfig
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.core.repository.PlacePackRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

/** Place names in `files/places` (T27.7): internal storage (SEC-STO-01), left out of cloud backups. */
class AndroidPlacePackStore internal constructor(
    private val filesDir: () -> File,
    private val allocatableIn: (File) -> Long,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : PlacePackRepository,
    PackFiles {
    constructor(context: Context, dispatchers: DispatcherProvider, logger: Logger) :
        this({ context.filesDir }, { context.allocatableBytes(it) }, dispatchers, logger)

    private val packs = MutableStateFlow<List<PlacePack>>(emptyList())

    @Volatile
    private var isLoaded = false

    // Resolved on the IO thread: `filesDir` touches the disk (STB-01).
    private val directory by lazy { File(filesDir(), DIRECTORY).apply { mkdirs() } }

    override fun observeAll(): Flow<List<PlacePack>> = packs.onStart { if (!isLoaded) refresh() }

    /** Also deletes packs of provinces no longer in the index: they could not be seen or deleted on the screen. */
    override suspend fun cleanTemporary(keepDownloads: Set<String>) {
        // An unreadable index must not cost the rider their packs.
        if (keepDownloads.isEmpty()) return
        withContext(dispatchers.io) {
            directory.listFiles().orEmpty().filterNot {
                it.nameWithoutExtension in keepDownloads
            }.forEach { it.delete() }
            refresh()
        }
    }

    override suspend fun delete(name: String) {
        withContext(dispatchers.io) {
            File(directory, name + OfflineMapConfig.FILE_EXTENSION).delete()
            refresh()
        }
    }

    override fun downloadFile(name: String): File = File(directory, name + DOWNLOAD_SUFFIX)

    override suspend fun adopt(file: File, name: String): Boolean = withContext(dispatchers.io) {
        val isAdded = read(file) != null && file.renameTo(File(directory, name + OfflineMapConfig.FILE_EXTENSION))
        refresh()
        isAdded
    }

    override fun allocatableBytes(): Long = allocatableIn(directory)

    private suspend fun refresh() {
        packs.value = withContext(dispatchers.io) {
            directory.listFiles { file -> file.name.endsWith(OfflineMapConfig.FILE_EXTENSION) }
                .orEmpty()
                .mapNotNull(::read)
                .sortedBy { it.name }
        }
        isLoaded = true
    }

    /** Null when the header does not parse: never shown to the renderer. */
    private fun read(file: File): PlacePack? = try {
        val info = file.pmTilesInfo()
        if (info == null) logger.warn(TAG) { "Place names file has a damaged header, skipped" }
        info?.let {
            PlacePack(file.name.removeSuffix(OfflineMapConfig.FILE_EXTENSION), file.length(), it.bounds, file.path)
        }
    } catch (error: IOException) {
        logger.warn(TAG, error) { "Place names file unreadable, skipped" }
        null
    }

    private companion object {
        const val TAG = "PlacePacks"
        const val DIRECTORY = "places"
    }
}
