package com.ridecomp.ui.map

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.ridecomp.ui.theme.DarkRideCompColors
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** The text layers of the map style (T27.7), read back as JSON the way MapLibre does. */
class MapLabelStyleTest {
    private val jakarta = PlaceSource("/files/places/dki-jakarta.pmtiles", 106.3, -6.4, 107.0, -5.0)
    private val papua = PlaceSource("/files/places/papua.pmtiles", 134.0, -4.0, 141.0, -1.0)

    private fun style(
        labels: MapLabelSources?,
        isOnline: Boolean = true,
        regionPaths: List<String> = emptyList(),
    ): JsonObject = JsonParser.parseString(
        OfflineMapStyle.json(isOnline, isCached = false, regionPaths, DarkRideCompColors, isDetail = true, labels),
    ).asJsonObject

    private fun labels(level: MapLabelLevel, vararg places: PlaceSource) =
        MapLabelSources(level, places.toList().toImmutableList())

    private fun JsonObject.layers(): List<JsonObject> = getAsJsonArray("layers").map { it.asJsonObject }

    private val JsonObject.id: String get() = get("id").asString
    private val JsonObject.sourceLayer: String? get() = get("source-layer")?.asString

    private fun JsonObject.textLayers() = layers().filter { it.getAsJsonObject("layout")?.has("text-field") == true }

    private fun JsonObject.textLayersOf(vararg sourceLayers: String) =
        textLayers().filter { it.sourceLayer in sourceLayers }

    private fun JsonObject.hidesBoxes() = get("filter").toString().contains("\"within\"")

    @Test
    fun `without labels there is no text and no font`() {
        val style = style(labels = null, regionPaths = listOf("/files/maps/a.pmtiles"))

        assertTrue(style.textLayers().isEmpty())
        assertFalse(style.has("glyphs"))
    }

    @Test
    fun `off names areas only`() {
        val online = style(labels(MapLabelLevel.OFF, jakarta))
        val offline = style(labels(MapLabelLevel.OFF, jakarta), isOnline = false, listOf("/files/maps/a.pmtiles"))

        assertEquals(setOf("place"), online.textLayers().map { it.sourceLayer }.toSet())
        assertEquals(setOf("places"), offline.textLayers().map { it.sourceLayer }.toSet())
        // The file is not even opened.
        assertFalse(online.getAsJsonObject("sources").has("places_0"))
    }

    @Test
    fun `light names large roads and the first tier`() {
        val online = style(labels(MapLabelLevel.LIGHT, jakarta))
        val road = online.textLayersOf("transportation_name").single()

        assertTrue(road.get("filter").toString().contains("\"tertiary\""))
        assertFalse(road.get("filter").toString().contains("\"minor\""))
        assertEquals(1, online.textLayersOf("places_1").size)
        assertEquals(1, online.textLayersOf("poi").size)
        assertTrue(online.textLayersOf("places_2", "places_3").isEmpty())
    }

    @Test
    fun `medium adds small roads and the second tier`() {
        val online = style(labels(MapLabelLevel.MEDIUM, jakarta))
        val road = online.textLayersOf("transportation_name").single()

        assertTrue(road.get("filter").toString().contains("\"minor\""))
        assertEquals(2, online.textLayersOf("places_1", "places_2").size)
        assertTrue(online.textLayersOf("places_3").isEmpty())
    }

    @Test
    fun `full names all tiers of every source, the important ones on top`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta, papua))

        val tiers = style.textLayersOf("places_1", "places_2", "places_3").map { it.sourceLayer }
        assertEquals(listOf("places_3", "places_3", "places_2", "places_2", "places_1", "places_1"), tiers)
        assertEquals(3, style.textLayersOf("poi").size)
        val order = style.textLayers().map { it.sourceLayer }
        assertTrue(order.indexOf("transportation_name") < order.indexOf("places_3"))
        assertTrue(order.lastIndexOf("places_1") < order.indexOf("place"))
        val areas = style.textLayersOf("place").map { it.get("minzoom").asInt }
        assertEquals(listOf(12, 8, 3), areas)
    }

    @Test
    fun `route and position lie above all text, buildings below`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta))
        val ids = style.layers().map { it.id }
        val text = style.textLayers().map { ids.indexOf(it.id) }

        assertTrue(text.max() < ids.indexOf("route_edge"))
        assertTrue(text.min() > ids.indexOf("online_buildings_3d"))
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `places of the map are hidden inside the boxes of the files`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta, papua))

        assertEquals(3, style.textLayersOf("poi").size)
        style.textLayersOf("poi").forEach { layer ->
            assertTrue(layer.hidesBoxes(), layer.id)
            assertEquals(2, layer.get("filter").asJsonArray.within().size())
        }
        assertFalse(style.textLayersOf("place", "transportation_name", "places_1").any { it.hidesBoxes() })
        assertFalse(style(labels(MapLabelLevel.FULL)).textLayers().any { it.hidesBoxes() })
    }

    @Test
    fun `gates and boundaries are never named`() {
        val style = style(labels(MapLabelLevel.FULL), isOnline = false, listOf("/files/maps/a.pmtiles"))
        val other = style.textLayersOf("pois").first().get("filter").toString()

        listOf("gate", "lift_gate", "bollard", "administrative").forEach { assertTrue(other.contains("\"$it\""), it) }
    }

    @Test
    fun `quotes in a path keep the style valid`() {
        val path = "/files/places/a \"b\" \\ c.pmtiles"
        val style = style(labels(MapLabelLevel.LIGHT, jakarta.copy(path = path)))

        val url = style.getAsJsonObject("sources").getAsJsonObject("places_0").get("url").asString
        assertEquals("pmtiles://file://$path", url)
    }

    @Test
    fun `every kind has an icon`() {
        val icons = style(labels(MapLabelLevel.FULL)).textLayersOf("poi")
            .map { it.getAsJsonObject("layout").get("icon-image").toString() }

        assertEquals(KIND_COUNT, MapLabelIcons.SHAPES.size)
        MapLabelIcons.SHAPES.keys.forEach { kind -> assertTrue(icons.any { it.contains("\"$kind\"") }, kind) }
    }

    @Test
    fun `every range of both fonts has a file, so an unknown letter never holds back other names`() {
        listOf("Noto Sans Regular", "Noto Sans Bold").forEach { font ->
            val folder = File("src/main/assets/fonts/$font")
            val missing = (0..0xFFFF step 256).map { "$it-${it + 255}.pbf" }.filterNot { File(folder, it).isFile }
            assertEquals(emptyList(), missing, font)
            assertTrue(File(folder, "0-255.pbf").length() > 0)
        }
    }

    /** The boxes of the `within` expression somewhere in this filter. */
    private fun JsonArray.within(): JsonArray = checkNotNull(findWithin()).getAsJsonArray("coordinates")

    private fun JsonArray.findWithin(): JsonObject? {
        if (size() == 2 && get(0).toString() == "\"within\"") return get(1).asJsonObject
        return firstNotNullOfOrNull { (it as? JsonArray)?.findWithin() }
    }

    private companion object {
        /** Kinds in the place files (scripts/places/places.py). */
        const val KIND_COUNT = 15
    }
}
