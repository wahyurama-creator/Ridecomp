package com.ridecomp.ui.map

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.ridecomp.ui.theme.DarkRideCompColors
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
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
    fun `every kind of the place files has an icon and is found in the map tiles`() {
        val kinds = Regex("""^[A-Z_]+ = \(\d, \d, "(\w+)"\)""", RegexOption.MULTILINE)
            .findAll(File("../scripts/places/places.py").readText()).map { it.groupValues[1] }.toSet()
        val icons = style(labels(MapLabelLevel.FULL)).textLayersOf("poi")
            .map { it.getAsJsonObject("layout").get("icon-image").toString() }

        assertEquals(kinds, MapLabelIcons.SHAPES.keys)
        kinds.forEach { kind -> assertTrue(icons.any { it.contains("\"$kind\"") }, kind) }
    }

    @Test
    fun `a bicycle shop does not look like a motorcycle workshop`() {
        assertNotEquals(MapLabelIcons.SHAPES["bike"], MapLabelIcons.SHAPES["repair"])
    }

    @Test
    fun `places of the map get the tier, rank and icon of the place files`() {
        listOf(
            Triple("bicycle", 1 to 0, "place_bike"),
            Triple("tyres", 1 to 1, "place_repair"),
            Triple("car_repair", 1 to 3, "place_car_repair"),
            Triple("pharmacy", 2 to 4, "place_health"),
            Triple("copyshop", 3 to 5, "place_other"),
        ).forEach { (value, tierAndRank, icon) ->
            val online = place("Uji", "class" to "shop", "subclass" to value)
            val offline = place("Uji", "kind" to value)
            assertEquals(Shown(tierAndRank.first, tierAndRank.second, icon), online(online), value)
            assertEquals(Shown(tierAndRank.first, tierAndRank.second, icon), offline(offline), value)
        }
        assertNull(online(place("Pintu", "class" to "gate", "subclass" to "gate")))
        assertNull(online(place(null, "class" to "shop", "subclass" to "bicycle")))
    }

    @Test
    fun `a place of worship without a religion is told by its name`() {
        mapOf(
            "Masjid Al-Falah" to "worship_muslim",
            "MUSHOLA Nurul Iman" to "worship_muslim",
            "Langgar Wakaf" to "worship_muslim",
            "Gereja Santa Maria" to "worship_christian",
            "Vihara Dhanagun" to "worship_other",
        ).forEach { (name, kind) ->
            val expected = Shown(tier = 1, rank = 2, icon = "place_$kind")
            assertEquals(expected, online(place(name, "class" to "place_of_worship")), name)
            assertEquals(expected, offline(place(name, "kind" to "place_of_worship")), name)
        }
        val tagged = place("Masjid Uji", "class" to "place_of_worship", "subclass" to "christian")
        assertEquals("place_worship_christian", online(tagged)?.icon)
    }

    @Test
    fun `roads are named from zoom 13, places from 14`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta))

        assertEquals(setOf(13), style.textLayersOf("transportation_name").map { it.get("minzoom").asInt }.toSet())
        val places = style.textLayersOf("poi", "places_1", "places_2", "places_3")
        assertEquals(setOf(14), places.map { it.get("minzoom").asInt }.toSet())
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

    /** How a place of the map tiles is drawn. */
    private data class Shown(val tier: Int, val rank: Int, val icon: String)

    private fun place(name: String?, vararg tags: Pair<String, String>) = JsonObject().apply {
        name?.let { addProperty("name", it) }
        tags.forEach { (key, value) -> addProperty(key, value) }
    }

    private fun online(place: JsonObject) = shown(style(labels(MapLabelLevel.FULL)), "poi", place)

    private fun offline(place: JsonObject) =
        shown(style(labels(MapLabelLevel.FULL), isOnline = false, listOf("/files/maps/a.pmtiles")), "pois", place)

    /** Null when no layer draws [place]. */
    private fun shown(style: JsonObject, sourceLayer: String, place: JsonObject): Shown? {
        val layer = style.textLayersOf(sourceLayer).filter { evaluate(it.get("filter"), place) == true }
            .also { assertTrue(it.size <= 1, "drawn twice: $place") }.firstOrNull() ?: return null
        val layout = layer.getAsJsonObject("layout")
        return Shown(
            tier = layer.id.last().digitToInt(),
            rank = (evaluate(layout.get("symbol-sort-key"), place) as Number).toInt(),
            icon = evaluate(layout.get("icon-image"), place) as String,
        )
    }

    /** The few MapLibre expressions the place layers use, for one feature. */
    @Suppress("CyclomaticComplexMethod") // One branch per expression.
    private fun evaluate(expression: JsonElement, place: JsonObject): Any? {
        if (expression is JsonPrimitive) return if (expression.isNumber) expression.asNumber else expression.asString
        val parts = expression.asJsonArray.toList()
        val args = parts.drop(1)
        fun value(index: Int) = evaluate(args[index], place)
        return when (val operator = parts.first().asString) {
            "get" -> place.get(args[0].asString)?.asString
            "has" -> place.has(args[0].asString)
            "literal" -> args[0].asJsonArray.map { it.asString }
            "==" -> value(0) == value(1)
            "!" -> value(0) == false
            "all" -> args.all { evaluate(it, place) == true }
            "any" -> args.any { evaluate(it, place) == true }
            "in" -> when (val whole = value(1)) {
                is List<*> -> value(0) in whole
                else -> (whole as String).contains(value(0) as String)
            }
            "coalesce" -> args.firstNotNullOfOrNull { evaluate(it, place) }
            "downcase" -> (value(0) as String).lowercase()
            "concat" -> args.joinToString("") { evaluate(it, place).toString() }
            "case" -> args.dropLast(1).chunked(2).firstOrNull { evaluate(it[0], place) == true }
                .let { evaluate(it?.get(1) ?: args.last(), place) }
            "match" -> args.drop(1).dropLast(1).chunked(2).firstOrNull { (label, _) ->
                val labels = (label as? JsonArray)?.map { it.asString } ?: listOf(label.asString)
                value(0) in labels
            }.let { evaluate(it?.get(1) ?: args.last(), place) }
            else -> error("Unknown expression $operator")
        }
    }
}
