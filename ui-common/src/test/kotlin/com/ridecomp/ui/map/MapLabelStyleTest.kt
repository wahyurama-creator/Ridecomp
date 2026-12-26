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

    private val JsonObject.minZoom: Int get() = get("minzoom").asInt

    /** The `rank` values of a place file this layer shows. */
    private fun JsonObject.ranks(zoom: Int) = (0..5).filter { rank ->
        evaluate(get("filter"), JsonObject().apply { addProperty("rank", rank) }, zoom) == true
    }

    /** First zoom of each road name layer of the online map. */
    private fun JsonObject.roadNameZooms() =
        textLayersOf("transportation_name").associate { it.id.substringAfterLast("_") to it.minZoom }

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
    fun `light names small roads from zoom 16 only`() {
        val style = style(labels(MapLabelLevel.LIGHT, jakarta))

        assertEquals(mapOf("minor" to 16, "major" to 13), style.roadNameZooms())
    }

    @Test
    fun `medium and full name all roads from zoom 13`() {
        listOf(MapLabelLevel.MEDIUM, MapLabelLevel.FULL).forEach { level ->
            assertEquals(mapOf("minor" to 13, "major" to 13), style(labels(level, jakarta)).roadNameZooms())
        }
    }

    @Test
    fun `names win in this order, areas, large roads, important places, small roads, other places`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta), isOnline = false, listOf("/files/maps/a.pmtiles"))
        val ids = style.textLayers().map { it.id.removePrefix("region_0_") }

        // The last layer is on top, and MapLibre places the top one first.
        assertEquals(
            listOf(
                "places_other",
                "places_common",
                "places_0_other",
                "road_names_minor",
                "places_important",
                "places_workshop",
                "places_0_important",
                "road_names_major",
                "villages",
                "towns",
                "cities",
            ),
            ids,
        )
    }

    @Test
    fun `only large road and area names lie above the lines of a route, positions on top`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta))
        val ids = style.layers().map { it.id }
        val lines = listOf("route_edge", "route", "ridden", "way_back", "heat", "route_speed").map { ids.indexOf(it) }
        val points = listOf("way_back_end", "marker", "ghost", "position", "endpoint").map { ids.indexOf(it) }
        val (above, below) = style.textLayers().map { it.id }.partition { ids.indexOf(it) > lines.min() }

        assertEquals(listOf("road_names_major", "villages", "towns", "cities").map { "online_$it" }, above)
        assertTrue(below.minOf { ids.indexOf(it) } > ids.indexOf("online_buildings_3d"))
        assertTrue(above.minOf { ids.indexOf(it) } > lines.max())
        assertTrue(above.maxOf { ids.indexOf(it) } < points.min())
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `important places of a file are one layer at every level`() {
        listOf(MapLabelLevel.LIGHT, MapLabelLevel.MEDIUM, MapLabelLevel.FULL).forEach { level ->
            val layer = style(labels(level, jakarta)).textLayersOf("places").last()

            assertEquals("places_0_important", layer.id)
            assertEquals(listOf(0, 1, 2, 3), layer.ranks(zoom = 14))
            assertEquals(14, layer.minZoom)
        }
    }

    @Test
    fun `other places of a file follow the level and the zoom`() {
        fun layer(level: MapLabelLevel) =
            style(labels(level, jakarta)).textLayersOf("places").singleOrNull { it.id == "places_0_other" }
        fun ranks(level: MapLabelLevel) = listOf(15, 16).map { checkNotNull(layer(level)).ranks(it) }

        assertNull(layer(MapLabelLevel.LIGHT))
        assertEquals(listOf(listOf(4), listOf(4)), ranks(MapLabelLevel.MEDIUM))
        assertEquals(listOf(listOf(4), listOf(4, 5)), ranks(MapLabelLevel.FULL))
        assertEquals(15, layer(MapLabelLevel.FULL)?.minZoom)
    }

    /** The app and the script that makes the files must agree; the numbers are written in both. */
    @Test
    fun `tiers, ranks and the layer are those of places py`() {
        val script = File("../scripts/places/places.py").readText()
        val layer = Regex("""^LAYER = "(\w+)"""", RegexOption.MULTILINE).find(script)?.groupValues?.get(1)
        val tiersOfRank = Regex("""^[A-Z_]+ = \((\d), (\d), "\w+"\)""", RegexOption.MULTILINE).findAll(script)
            .map { it.groupValues[2].toInt() to it.groupValues[1].toInt() }.toSet()
        val layers = style(labels(MapLabelLevel.FULL, jakarta)).textLayers()
            .filter { it.get("source").asString == "places_0" }
        fun shownAt(rank: Int, zoom: Int) = layers.filter { it.minZoom <= zoom && rank in it.ranks(zoom) }

        assertEquals((0..5).toList(), tiersOfRank.map { it.first }.sorted())
        tiersOfRank.forEach { (rank, tier) ->
            val firstZoom = 13 + tier
            assertEquals(0, shownAt(rank, firstZoom - 1).size, "rank $rank")
            val expected = if (tier == 1) "places_0_important" else "places_0_other"
            assertEquals(expected, shownAt(rank, firstZoom).single().id, "rank $rank")
        }
        assertEquals(setOf(layer), layers.map { it.sourceLayer }.toSet())
    }

    @Test
    fun `places of the map follow the level and the zoom`() {
        fun zooms(level: MapLabelLevel) = style(labels(level)).textLayersOf("poi").map { it.minZoom }

        assertEquals(listOf(14, 14), zooms(MapLabelLevel.LIGHT))
        assertEquals(listOf(15, 14, 14), zooms(MapLabelLevel.MEDIUM))
        assertEquals(listOf(16, 15, 14, 14), zooms(MapLabelLevel.FULL))
    }

    /** Every extra draw call of text slows the map down, see EVALUATION.md of T27.7. */
    @Test
    fun `a file is at most two layers that draw icon and name together and never sort`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta, papua))

        assertEquals(4, style.textLayersOf("places").size)
        assertEquals(2, style(labels(MapLabelLevel.LIGHT, jakarta, papua)).textLayersOf("places").size)
        style.textLayers().forEach { layer ->
            assertFalse(layer.getAsJsonObject("layout").has("symbol-sort-key"), layer.id)
            assertFalse(layer.getAsJsonObject("layout").has("icon-image"), layer.id)
        }
    }

    @Test
    fun `places of the map are hidden inside the boxes of the files`() {
        val style = style(labels(MapLabelLevel.FULL, jakarta, papua))

        assertEquals(4, style.textLayersOf("poi").size)
        style.textLayersOf("poi").forEach { layer ->
            assertTrue(layer.hidesBoxes(), layer.id)
            assertEquals(2, layer.get("filter").asJsonArray.within().size())
        }
        assertFalse(style.textLayersOf("place", "transportation_name", "places").any { it.hidesBoxes() })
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
            .map { it.getAsJsonObject("layout").get("text-field").toString() }

        assertEquals(kinds, MapLabelIcons.SHAPES.keys)
        kinds.forEach { kind -> assertTrue(icons.any { it.contains("\"$kind\"") }, kind) }
    }

    @Test
    fun `the kinds told to the rider are the icons the level draws`() {
        // One place of every kind of the place files, as the map tiles tag them.
        val tags =
            listOf("bicycle", "tyres", "convenience", "fuel", "hospital", "car_repair", "cafe", "school", "hotel") +
                listOf("bank", "park", "police", "copyshop")
        val places = tags.map { place("Uji", "class" to "shop", "subclass" to it) } +
            place("Masjid Uji", "class" to "place_of_worship")

        MapLabelLevel.entries.forEach { level ->
            val style = style(labels(level))
            val drawn = places.mapNotNull { shown(style, "poi", it)?.icon }.toSet()
            assertEquals(drawn, placeKinds(level).map { MapLabelIcons.ID_PREFIX + it.icon }.toSet(), "$level")
        }
    }

    @Test
    fun `each level adds kinds, workshops first and other places only in full`() {
        val (light, medium, full) = MapLabelLevel.entries.drop(1).map(::placeKinds)

        assertTrue(placeKinds(MapLabelLevel.OFF).isEmpty())
        assertEquals(listOf(PlaceKind.BIKE, PlaceKind.REPAIR), light.take(2))
        assertEquals(light, medium.take(light.size))
        assertEquals(listOf(PlaceKind.OTHER), full - medium.toSet())
        assertEquals(PlaceKind.entries.toList(), full)
    }

    @Test
    fun `a bicycle shop does not look like a motorcycle workshop`() {
        assertNotEquals(MapLabelIcons.SHAPES["bike"], MapLabelIcons.SHAPES["repair"])
    }

    @Test
    fun `places of the map get the tier and icon of the place files, workshops apart`() {
        listOf(
            Triple("bicycle", "workshop", "place_bike"),
            Triple("tyres", "workshop", "place_repair"),
            Triple("car_repair", "important", "place_car_repair"),
            Triple("pharmacy", "common", "place_health"),
            Triple("copyshop", "other", "place_other"),
        ).forEach { (value, tier, icon) ->
            assertEquals(Shown(tier, icon), online(place("Uji", "class" to "shop", "subclass" to value)), value)
            assertEquals(Shown(tier, icon), offline(place("Uji", "kind" to value)), value)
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
            val expected = Shown(tier = "important", icon = "place_$kind")
            assertEquals(expected, online(place(name, "class" to "place_of_worship")), name)
            assertEquals(expected, offline(place(name, "kind" to "place_of_worship")), name)
        }
        val tagged = place("Masjid Uji", "class" to "place_of_worship", "subclass" to "christian")
        assertEquals("place_worship_christian", online(tagged)?.icon)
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
    private data class Shown(val tier: String, val icon: String)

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
        // ["format", ["image", icon], {}, "\n", {}, name, {}]
        val image = layer.getAsJsonObject("layout").getAsJsonArray("text-field").get(1).asJsonArray
        return Shown(tier = layer.id.substringAfterLast("_"), icon = evaluate(image.get(1), place) as String)
    }

    /** The few MapLibre expressions the place layers use, for one feature. */
    @Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per expression.
    private fun evaluate(expression: JsonElement, place: JsonObject, zoom: Int = MAX_ZOOM): Any? {
        if (expression is JsonPrimitive) return if (expression.isNumber) expression.asNumber else expression.asString
        val parts = expression.asJsonArray.toList()
        val args = parts.drop(1)
        fun value(index: Int) = evaluate(args[index], place, zoom)
        return when (val operator = parts.first().asString) {
            "get" -> place.get(args[0].asString)?.asJsonPrimitive?.let { if (it.isNumber) it.asNumber else it.asString }
            "has" -> place.has(args[0].asString)
            "literal" -> args[0].asJsonArray.map { it.asString }
            "==" -> value(0) == value(1)
            ">" -> (value(0) as Number).toInt() > (value(1) as Number).toInt()
            "<=" -> (value(0) as Number).toInt() <= (value(1) as Number).toInt()
            "zoom" -> zoom
            "step" -> args.drop(2).chunked(2).lastOrNull { (from, _) -> zoom >= from.asInt }
                .let { evaluate(it?.get(1) ?: args[1], place, zoom) }
            "!" -> value(0) == false
            "all" -> args.all { evaluate(it, place, zoom) == true }
            "any" -> args.any { evaluate(it, place, zoom) == true }
            "in" -> when (val whole = value(1)) {
                is List<*> -> value(0) in whole
                else -> (whole as String).contains(value(0) as String)
            }
            "coalesce" -> args.firstNotNullOfOrNull { evaluate(it, place, zoom) }
            "downcase" -> (value(0) as String).lowercase()
            "concat" -> args.joinToString("") { evaluate(it, place, zoom).toString() }
            "case" -> args.dropLast(1).chunked(2).firstOrNull { evaluate(it[0], place, zoom) == true }
                .let { evaluate(it?.get(1) ?: args.last(), place) }
            "match" -> args.drop(1).dropLast(1).chunked(2).firstOrNull { (label, _) ->
                val labels = (label as? JsonArray)?.map { it.asString } ?: listOf(label.asString)
                value(0) in labels
            }.let { evaluate(it?.get(1) ?: args.last(), place) }
            else -> error("Unknown expression $operator")
        }
    }

    private companion object {
        const val MAX_ZOOM = 17
    }
}
