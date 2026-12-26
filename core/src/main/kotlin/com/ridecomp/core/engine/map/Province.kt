package com.ridecomp.core.engine.map

/** What to fetch for a province that has nothing on this phone yet (T27.4); a map brings its place names (T27.7). */
public enum class ProvinceDownload { MAP_AND_CLIMBS, MAP, CLIMBS }

/**
 * A province's map, climb data and place names as one item (T27.4, D-258). [climbs] is null where there is none. Also
 * offered on a phone with a barometer: the route planner needs it (T31.4, D-267). [places] belong to the map (T27.7):
 * null without one, fetched with it, and offered alone for a map that is already here.
 */
public data class Province(
    val id: String,
    val name: String,
    /** Its cities and regencies, to search. */
    val cities: List<String>,
    val isHere: Boolean,
    val map: MapRegionState?,
    val climbs: MapRegionState?,
    val places: MapRegionState?,
) {
    /**
     * Climb data first: it is small, so a download cut short is only the map to resume. Place names last: whatever
     * goes wrong with them, the map is already here.
     */
    val parts: List<MapRegionState> get() = listOfNotNull(climbs, map, places)

    val stored: List<MapRegionState> get() = parts.filter { it.isStored }

    /** Neither map nor climb data is here. */
    val isEmpty: Boolean get() = !map.isStored && !climbs.isStored

    /** The map is here without the names of its places, as on phones that had it before T27.7. */
    val lacksPlaces: Boolean get() = map.isStored && places != null && !places.isStored

    /**
     * Of all parts together; a failure hides a pause because it says what to do. Failed place names show only once
     * nothing else is left: until then the map is what matters.
     */
    val download: MapDownload?
        get() {
            val main = listOfNotNull(climbs?.download, map?.download)
            val names = places?.download?.takeUnless { it is MapDownload.Failed && main.isNotEmpty() }
            val all = main + listOfNotNull(names)
            val paused = all.filterIsInstance<MapDownload.Paused>()
            return all.firstOrNull { it is MapDownload.Running }
                ?: all.firstOrNull { it is MapDownload.Failed }
                ?: MapDownload.Paused(paused.sumOf { it.downloadedBytes }, paused.sumOf { it.totalBytes })
                    .takeIf { paused.isNotEmpty() }
        }

    /** Parts to add to what is stored; one that was started is resumed instead. */
    val missing: List<MapRegionState>
        get() = parts.filter { !it.isStored && it.download == null } - unfinished.toSet()

    /** Stopped, older than the index, or place names that still belong to a stored or stopped map. */
    val unfinished: List<MapRegionState>
        get() = parts.filter {
            it.download != null ||
                it.status == MapRegionStatus.UPDATE_AVAILABLE ||
                (it == places && (lacksPlaces || (!it.isStored && map?.download != null)))
        }

    /** Stopped with a part of the file possibly kept, which can be deleted; a refused one kept nothing. */
    val isCutShort: Boolean
        get() = when (val stopped = download) {
            is MapDownload.Paused -> true
            is MapDownload.Failed -> stopped.error == MapPackError.DOWNLOAD_FAILED
            is MapDownload.Running, null -> false
        }

    /** What the download button fetches; null = the rider picks from [ProvinceDownload] first. */
    val nextDownload: List<MapRegionState>?
        get() {
            val hasChoice = isEmpty && map != null && climbs != null
            val isRefusedForSize = (download as? MapDownload.Failed)?.error in TOO_BIG
            return unfinished.ifEmpty { missing }.takeUnless { hasChoice && (unfinished.isEmpty() || isRefusedForSize) }
        }

    public fun partsFor(what: ProvinceDownload): List<MapRegionState> = when (what) {
        ProvinceDownload.MAP_AND_CLIMBS -> parts
        ProvinceDownload.MAP -> listOfNotNull(map, places)
        ProvinceDownload.CLIMBS -> listOfNotNull(climbs)
    }

    public companion object {
        private const val CLIMBS_ID_PREFIX = "elevation-"

        /** Another try would fail the same way; a smaller choice may fit. */
        private val TOO_BIG = setOf(MapPackError.TOTAL_LIMIT, MapPackError.NO_SPACE)

        /** One item per province, the rider's first, then by name. */
        public fun pair(
            maps: List<MapRegionState>,
            climbs: List<MapRegionState>,
            places: List<MapRegionState>,
        ): List<Province> {
            val mapById = maps.associateBy { it.region.id }
            val climbsById = climbs.associateBy { it.region.id.removePrefix(CLIMBS_ID_PREFIX) }
            val placesById = places.associateBy { it.region.id.removePrefix(PlacePack.NAME_PREFIX) }
            return (mapById.keys + climbsById.keys).mapNotNull { id ->
                val map = mapById[id]
                val climb = climbsById[id]
                val region = (map ?: climb)?.region ?: return@mapNotNull null
                Province(
                    id = id,
                    name = region.name,
                    cities = climb?.region?.places ?: region.places,
                    isHere = (map ?: climb)?.isHere == true,
                    map = map,
                    climbs = climb,
                    places = placesById[id].takeIf { map != null },
                )
            }.sortedWith(compareByDescending<Province> { it.isHere }.thenBy { it.name })
        }
    }
}
