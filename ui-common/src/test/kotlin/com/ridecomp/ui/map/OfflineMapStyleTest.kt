package com.ridecomp.ui.map

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.ridecomp.ui.theme.DarkRideCompColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What keeps the number of draw calls per frame low (T27.7), read back as JSON the way MapLibre does. */
class OfflineMapStyleTest {
    private val style: JsonObject = JsonParser.parseString(
        OfflineMapStyle.json(isOnline = true, isCached = false, emptyList(), DarkRideCompColors, isDetail = true),
    ).asJsonObject

    @Test
    fun `lines and points of a ride are cut into large tiles`() {
        val sources = style.getAsJsonObject("sources")

        (MapSourceIds.ALL + MapSourceIds.ROUTE_SPEED + MapSourceIds.ENDPOINTS).forEach { id ->
            val source = sources.getAsJsonObject(id)
            val maxZoom = source.get("maxzoom").asInt
            assertEquals(13, maxZoom, id)
            // MapLibre drops points closer than this to the line, in 1/512 of a tile, so large tiles cut corners.
            val tileM = EQUATOR_M / (1 shl maxZoom)
            assertTrue((source.get("tolerance")?.asDouble ?: DEFAULT_TOLERANCE) / 512 * tileM <= 0.25, id)
        }
        // Many rides: larger tiles would hold too many points.
        assertFalse(sources.getAsJsonObject(MapSourceIds.HEAT).has("maxzoom"))
    }

    @Test
    fun `only buildings draw an outline`() {
        val fills = style.getAsJsonArray("layers").map { it.asJsonObject }.filter { it.get("type").asString == "fill" }

        assertTrue(fills.size > 1)
        fills.forEach { layer ->
            val id = layer.get("id").asString
            val hasOutline = layer.getAsJsonObject("paint").get("fill-antialias")?.asBoolean ?: true
            assertEquals(id.endsWith(MapLayerIds.BUILDINGS_FLAT_SUFFIX), hasOutline, id)
        }
    }

    private companion object {
        const val EQUATOR_M = 40_075_016.7
        const val DEFAULT_TOLERANCE = 0.375
    }
}
