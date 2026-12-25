package com.ridecomp.core.testing

import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.source.TerrainSource

/** Terrain of [heights]; null = nothing downloaded. */
public class FakeTerrainSource(public var heights: TerrainHeights? = null) : TerrainSource {
    override suspend fun <T : Any> read(use: (TerrainHeights) -> T?): T? = heights?.let(use)
}
