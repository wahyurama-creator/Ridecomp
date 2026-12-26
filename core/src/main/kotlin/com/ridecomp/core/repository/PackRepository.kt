package com.ridecomp.core.repository

import com.ridecomp.core.engine.elevation.StoredElevationPack
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.core.engine.map.StoredPack
import kotlinx.coroutines.flow.Flow

/** Files of one kind in internal storage that region packs are downloaded into (SEC-STO-01). */
public interface PackRepository {
    public fun observeAll(): Flow<List<StoredPack>>

    /**
     * Deletes leftover temporary files (T11.14), among them partial pack downloads whose file is not in
     * [keepDownloads] (stored names of the current index).
     */
    public suspend fun cleanTemporary(keepDownloads: Set<String>)

    public suspend fun delete(name: String)
}

/** Terrain height packs per province (T27.3b). */
public interface ElevationPackRepository : PackRepository {
    override fun observeAll(): Flow<List<StoredElevationPack>>
}

/** Place names per province (T27.7). A file that cannot be read is left out, so it is offered for download again. */
public interface PlacePackRepository : PackRepository {
    override fun observeAll(): Flow<List<PlacePack>>
}
