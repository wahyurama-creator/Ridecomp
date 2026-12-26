package com.ridecomp.ui.map

import com.ridecomp.ui.R
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** A map names the sources of what it draws, and only those (T11.14, T27.7). */
class MapCreditsTest {
    private val jakarta = PlaceSource("/files/places/places-dki-jakarta.pmtiles", 106.3, -6.4, 107.0, -5.0)
    private val sources = listOf(MapSource(isOnline = true), MapSource(isCached = true), MapSource())

    private fun credits(source: MapSource, hasRegions: Boolean, labels: MapLabelSources? = null) =
        creditsOf(source, hasRegions, labels)

    @Test
    fun `the map itself is credited by where its tiles come from`() {
        assertEquals(listOf(R.string.map_attribution_online), credits(MapSource(isOnline = true), hasRegions = true))
        assertEquals(listOf(R.string.map_attribution_both), credits(MapSource(isCached = true), hasRegions = true))
        assertEquals(listOf(R.string.map_attribution_online), credits(MapSource(isCached = true), hasRegions = false))
        assertEquals(listOf(R.string.map_attribution), credits(MapSource(), hasRegions = true))
    }

    @Test
    fun `Overture is credited on every map that draws a place file`() {
        MapLabelLevel.entries.filter { it != MapLabelLevel.OFF }.forEach { level ->
            sources.forEach { source ->
                val labels = MapLabelSources(level, persistentListOf(jakarta))
                val expected = credits(source, hasRegions = true) + R.string.map_attribution_places
                assertEquals(expected, credits(source, hasRegions = true, labels), "$level $source")
            }
        }
    }

    @Test
    fun `Overture is not credited without a place file, with area names only or without names`() {
        listOf(
            null,
            MapLabelSources(MapLabelLevel.FULL, persistentListOf()),
            // The file is on the phone, but this level does not open it.
            MapLabelSources(MapLabelLevel.OFF, persistentListOf(jakarta)),
        ).forEach { labels ->
            sources.forEach { source ->
                assertEquals(credits(source, hasRegions = true), credits(source, hasRegions = true, labels))
            }
        }
    }
}
