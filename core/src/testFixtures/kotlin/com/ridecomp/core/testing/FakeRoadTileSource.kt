package com.ridecomp.core.testing

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.wayback.RoadTiles
import com.ridecomp.core.source.RoadTileSource

/** Serves [tiles]; null = no offline map here. */
public class FakeRoadTileSource(public var tiles: RoadTiles? = null) : RoadTileSource {
    public var reads: Int = 0

    override suspend fun <T : Any> read(bounds: MapBounds, use: (RoadTiles) -> T?): T? {
        reads++
        return tiles?.let(use)
    }
}
