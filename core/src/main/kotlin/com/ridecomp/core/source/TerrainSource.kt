package com.ridecomp.core.source

import com.ridecomp.core.engine.elevation.TerrainHeights

/** The terrain heights downloaded to this phone (T27.3c). */
public interface TerrainSource {
    /**
     * Runs [use] off the main thread over all stored heights, open only that long. Null when [use] returns it
     * or when nothing is stored; throws when the files cannot be read.
     */
    public suspend fun <T : Any> read(use: (TerrainHeights) -> T?): T?
}
