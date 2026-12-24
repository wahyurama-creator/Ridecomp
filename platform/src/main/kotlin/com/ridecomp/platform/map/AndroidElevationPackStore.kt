package com.ridecomp.platform.map

import android.content.Context
import com.ridecomp.core.engine.elevation.ElevationBytes
import com.ridecomp.core.engine.elevation.ElevationPack
import com.ridecomp.core.engine.elevation.StoredElevationPack
import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.repository.ElevationPackRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.TerrainSource
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

/** Terrain height packs in `files/elevation` (T27.3b): internal storage (SEC-STO-01), left out of cloud backups. */
class AndroidElevationPackStore(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : ElevationPackRepository,
    TerrainSource,
    PackFiles {
    private val packs = MutableStateFlow<List<StoredElevationPack>>(emptyList())

    @Volatile
    private var isLoaded = false

    // Resolved on the IO thread: `filesDir` touches the disk (STB-01).
    private val directory by lazy { File(context.filesDir, DIRECTORY).apply { mkdirs() } }

    override fun observeAll(): Flow<List<StoredElevationPack>> = packs.onStart { if (!isLoaded) refresh() }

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
            File(directory, name + ElevationPack.FILE_EXTENSION).delete()
            refresh()
        }
    }

    override fun downloadFile(name: String): File = File(directory, name + DOWNLOAD_SUFFIX)

    override suspend fun adopt(file: File, name: String): Boolean = withContext(dispatchers.io) {
        val isAdded = isPack(file) && file.renameTo(File(directory, name + ElevationPack.FILE_EXTENSION))
        refresh()
        isAdded
    }

    override fun allocatableBytes(): Long = context.allocatableBytes(directory)

    override suspend fun <T : Any> read(use: (TerrainHeights) -> T?): T? = withContext(dispatchers.io) {
        val files = mutableListOf<RandomAccessFile>()
        try {
            val packs = packFiles().mapNotNull { file ->
                ElevationPack.open(RandomAccessFile(file, "r").also(files::add).asElevationBytes())
            }
            if (packs.isEmpty()) {
                null
            } else {
                use { latDeg, lonDeg -> packs.firstNotNullOfOrNull { it.heightM(latDeg, lonDeg) } }
            }
        } catch (error: IOException) {
            logger.warn(TAG, error) { "Elevation packs unreadable" }
            null
        } finally {
            files.forEach { it.close() }
        }
    }

    private fun packFiles(): List<File> =
        directory.listFiles { file -> file.name.endsWith(ElevationPack.FILE_EXTENSION) }.orEmpty().toList()

    private fun isPack(file: File): Boolean = try {
        RandomAccessFile(file, "r").use { ElevationPack.open(it.asElevationBytes()) != null }
    } catch (error: IOException) {
        logger.warn(TAG, error) { "Downloaded elevation pack unreadable" }
        false
    }

    private suspend fun refresh() {
        packs.value = withContext(dispatchers.io) {
            packFiles()
                .map { StoredElevationPack(it.name.removeSuffix(ElevationPack.FILE_EXTENSION), it.length()) }
                .sortedBy { it.name }
        }
        isLoaded = true
    }

    private companion object {
        const val TAG = "ElevationPacks"
        const val DIRECTORY = "elevation"
    }
}

private fun RandomAccessFile.asElevationBytes() = ElevationBytes { offset, length ->
    if (offset + length > length()) {
        null
    } else {
        ByteArray(length).also {
            seek(offset)
            readFully(it)
        }
    }
}
