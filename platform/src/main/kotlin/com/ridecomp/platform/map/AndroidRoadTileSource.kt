package com.ridecomp.platform.map

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.wayback.FileBytes
import com.ridecomp.core.engine.wayback.PmTilesReader
import com.ridecomp.core.engine.wayback.RoadTiles
import com.ridecomp.core.repository.OfflineMapRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RoadTileSource
import java.io.IOException
import java.io.RandomAccessFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Roads from the offline maps (T27.0); the files are open only while they are read. */
class AndroidRoadTileSource(
    private val maps: OfflineMapRepository,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : RoadTileSource {
    override suspend fun <T : Any> read(bounds: MapBounds, use: (RoadTiles) -> T?): T? {
        val covering = maps.observeAll().first().filter { it.info.bounds.touches(bounds) }
        if (covering.isEmpty()) return null
        return withContext(dispatchers.io) {
            val files = mutableListOf<RandomAccessFile>()
            try {
                val readers = covering.mapNotNull { map ->
                    PmTilesReader.open(RandomAccessFile(map.path, "r").also(files::add).asFileBytes())
                }
                if (readers.isEmpty()) null else use { x, y -> readers.firstNotNullOfOrNull { it.tile(x, y) } }
            } catch (error: IOException) {
                // The map was deleted meanwhile, or its storage failed: no way back, the ride goes on.
                logger.warn(TAG, error) { "Offline map unreadable" }
                null
            } finally {
                files.forEach { it.close() }
            }
        }
    }

    private companion object {
        const val TAG = "RoadTiles"
    }
}

private fun RandomAccessFile.asFileBytes() = FileBytes { offset, length ->
    if (offset + length > length()) {
        null
    } else {
        ByteArray(length).also {
            seek(offset)
            readFully(it)
        }
    }
}
