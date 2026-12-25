package com.ridecomp.core.source

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.wayback.RoadTiles

/** Roads in the offline maps on this phone (T27.0). */
public interface RoadTileSource {
    /** Opens the maps that touch [bounds] while [use] runs; null when there is none. */
    public suspend fun <T : Any> read(bounds: MapBounds, use: (RoadTiles) -> T?): T?
}
