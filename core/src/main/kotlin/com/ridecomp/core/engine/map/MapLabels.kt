package com.ridecomp.core.engine.map

/** What a map names (T27.7): the level, and the files with places on this phone. */
public data class MapLabels(val detail: MapDetail, val places: List<PlacePack>)
