package com.ridecomp.ui.map

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import kotlinx.collections.immutable.ImmutableList

/** How much of the names a map shows (T27.7). */
enum class MapLabelLevel {
    /** Cities, districts and villages only. */
    OFF,

    /** With large roads and the most important places. */
    LIGHT,

    /** With all roads and common places. */
    MEDIUM,

    /** With every place. */
    FULL,
}

/** A file with the places of one province (PMTiles in internal storage) and the box it covers, in degrees. */
@Immutable
data class PlaceSource(
    val path: String,
    val minLon: Double,
    val minLat: Double,
    val maxLon: Double,
    val maxLat: Double,
)

/** The names a map shows (kept free of :core types, D-06). */
@Immutable
data class MapLabelSources(val level: MapLabelLevel, val places: ImmutableList<PlaceSource>)

/**
 * Reads what the maps should name, once each time a map opens; provided by the app. Null: maps without text.
 * Another reader makes the open maps read again, so the app gives a new one only when the rider changed the level.
 * Called on the main thread, so it must be main-safe, and it must not throw: names are optional, the reader handles
 * its own errors (e.g. returns no places) and logs them. If it throws anyway, the map opens without names.
 */
val LocalMapLabels = compositionLocalOf<(suspend () -> MapLabelSources)?> { null }
