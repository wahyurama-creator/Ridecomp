package com.ridecomp.core.engine.map

/** The names of places of one province on this phone (T27.7): a PMTiles file drawn on top of any map. */
public data class PlacePack(
    override val name: String,
    override val sizeBytes: Long,
    val bounds: MapBounds,
    /** Absolute path of the file in internal storage, for the map renderer. */
    val path: String,
) : StoredPack {
    public companion object {
        /** Start of the file name and region id, followed by the province id. */
        public const val NAME_PREFIX: String = "places-"
    }
}
