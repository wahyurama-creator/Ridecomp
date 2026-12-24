package com.ridecomp.core.source

import com.ridecomp.core.engine.wayback.RoadTiles

/** Roads in the offline maps on this phone (T27.0). */
public interface RoadTileSource {
    /** Opens the maps around a position while [use] runs; null when none covers it. */
    public suspend fun <T : Any> read(latDeg: Double, lonDeg: Double, use: (RoadTiles) -> T?): T?
}
