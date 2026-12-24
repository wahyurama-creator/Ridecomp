package com.ridecomp.core.engine.map

/** A region found by its own name, or by [places] in it (at most [MapRegionSearch.MAX_PLACES]). */
public data class MapRegionMatch(val state: MapRegionState, val places: List<String>)

/** Finds regions by province, city or regency without internet (T27.3b, D-255). */
public object MapRegionSearch {
    public const val MAX_PLACES: Int = 3
    private const val LONG_REGENCY = "kabupaten"
    private const val SHORT_REGENCY = "kab"
    private val KIND = Regex("^(Kota|Kab\\.) ")

    /** Regions named like [query] first, then those with a place starting with it, then the rest. */
    public fun find(query: String, regions: List<MapRegionState>): List<MapRegionMatch> {
        val wanted = query.simplified().replace(LONG_REGENCY, SHORT_REGENCY)
        if (wanted.isEmpty()) return emptyList()
        val (byName, others) = regions.partition { wanted in it.region.name.simplified() }
        val byPlace = others.mapNotNull { state ->
            val (starting, containing) = state.region.places
                .filter { wanted in it.simplified() }
                .partition { it.startsWithName(wanted) }
            val places = (starting + containing).take(MAX_PLACES)
            if (places.isEmpty()) null else MapRegionMatch(state, places) to starting.isEmpty()
        }
        return byName.sortedBy { !it.region.name.startsWithName(wanted) }.map { MapRegionMatch(it, emptyList()) } +
            byPlace.sortedBy { it.second }.map { it.first }
    }

    private fun String.startsWithName(wanted: String): Boolean =
        simplified().startsWith(wanted) || replace(KIND, "").simplified().startsWith(wanted)

    /** Letters and digits only, so "Bau-Bau" and "baubau" are the same. */
    private fun String.simplified(): String = lowercase().filter { it.isLetterOrDigit() }
}
