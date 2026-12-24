package com.ridecomp.core.engine.map

/** What to fetch for a province that has nothing on this phone yet (T27.4). */
public enum class ProvinceDownload { MAP_AND_CLIMBS, MAP, CLIMBS }

/**
 * A province's map and climb data as one item (T27.4, D-258). [climbs] is null where it is not offered: on a
 * phone with a barometer, unless it is already there.
 */
public data class Province(
    val id: String,
    val name: String,
    /** Its cities and regencies, to search. */
    val places: List<String>,
    val isHere: Boolean,
    val map: MapRegionState?,
    val climbs: MapRegionState?,
) {
    /** Climb data first: it is small, so a download cut short is only the map to resume. */
    val parts: List<MapRegionState> get() = listOfNotNull(climbs, map)

    val stored: List<MapRegionState> get() = parts.filter { it.status != MapRegionStatus.NOT_INSTALLED }

    /** Of both parts together; a failure hides a pause because it says what to do. */
    val download: MapDownload?
        get() {
            val all = parts.mapNotNull { it.download }
            val paused = all.filterIsInstance<MapDownload.Paused>()
            return all.firstOrNull { it is MapDownload.Running }
                ?: all.firstOrNull { it is MapDownload.Failed }
                ?: MapDownload.Paused(paused.sumOf { it.downloadedBytes }, paused.sumOf { it.totalBytes })
                    .takeIf { paused.isNotEmpty() }
        }

    /** Parts to add to what is stored; one that was started is resumed instead. */
    val missing: List<MapRegionState>
        get() = parts.filter { it.status == MapRegionStatus.NOT_INSTALLED && it.download == null }

    /** Stopped, or older than the index. */
    val unfinished: List<MapRegionState>
        get() = parts.filter { it.download != null || it.status == MapRegionStatus.UPDATE_AVAILABLE }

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
            val hasChoice = stored.isEmpty() && parts.size > 1
            val isRefusedForSize = (download as? MapDownload.Failed)?.error in TOO_BIG
            return unfinished.ifEmpty { missing }.takeUnless { hasChoice && (unfinished.isEmpty() || isRefusedForSize) }
        }

    public fun partsFor(what: ProvinceDownload): List<MapRegionState> = when (what) {
        ProvinceDownload.MAP_AND_CLIMBS -> parts
        ProvinceDownload.MAP -> listOfNotNull(map)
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
            hasBarometer: Boolean,
        ): List<Province> {
            val mapById = maps.associateBy { it.region.id }
            val climbsById = climbs.associateBy { it.region.id.removePrefix(CLIMBS_ID_PREFIX) }
            return (mapById.keys + climbsById.keys).mapNotNull { id ->
                val map = mapById[id]
                val climb = climbsById[id]
                val offered = climb?.takeIf {
                    !hasBarometer || it.status != MapRegionStatus.NOT_INSTALLED || it.download != null
                }
                val region = (map ?: offered)?.region ?: return@mapNotNull null
                val places = climb?.region?.places ?: region.places
                Province(id, region.name, places, (map ?: climb)?.isHere == true, map, offered)
            }.sortedWith(compareByDescending<Province> { it.isHere }.thenBy { it.name })
        }
    }
}
