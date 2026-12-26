package com.ridecomp.app.map

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapLabels
import com.ridecomp.ui.map.MapLabelLevel
import com.ridecomp.ui.map.MapLabelSources
import com.ridecomp.ui.map.PlaceSource
import kotlinx.collections.immutable.toImmutableList

/** For the maps of :ui-common, which does not know :core (D-06). */
internal fun MapLabels.toSources(): MapLabelSources = MapLabelSources(
    level = when (detail) {
        MapDetail.OFF -> MapLabelLevel.OFF
        MapDetail.LIGHT -> MapLabelLevel.LIGHT
        MapDetail.MEDIUM -> MapLabelLevel.MEDIUM
        MapDetail.FULL -> MapLabelLevel.FULL
    },
    places = places.map { pack ->
        with(pack.bounds) { PlaceSource(pack.path, minLon, minLat, maxLon, maxLat) }
    }.toImmutableList(),
)

/** The level a map of :ui-common reports about. */
internal fun MapLabelLevel.toDetail(): MapDetail = when (this) {
    MapLabelLevel.OFF -> MapDetail.OFF
    MapLabelLevel.LIGHT -> MapDetail.LIGHT
    MapLabelLevel.MEDIUM -> MapDetail.MEDIUM
    MapLabelLevel.FULL -> MapDetail.FULL
}
