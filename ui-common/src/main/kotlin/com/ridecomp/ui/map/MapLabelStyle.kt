package com.ridecomp.ui.map

import androidx.compose.ui.graphics.Color
import com.ridecomp.ui.map.OfflineMapStyle.hex
import com.ridecomp.ui.map.OfflineMapStyle.inFilter
import com.ridecomp.ui.map.OfflineMapStyle.quote
import com.ridecomp.ui.theme.MapColors

/**
 * The text and icon layers of [OfflineMapStyle] (T27.7): roads, then places, then areas on top. MapLibre places the
 * upper layers first, so where names collide the area wins, then the more important place. Only the layers the level
 * shows are made: the rest is never laid out.
 */
internal object MapLabelStyle {
    /**
     * In the app, so names need no internet. Every range must have a file, also an empty one for letters the app
     * brings no font for: MapLibre holds back all names of a tile while one of its ranges fails to load.
     */
    const val GLYPHS_URL = "asset://fonts/{fontstack}/{range}.pbf"

    private const val PLACES_PREFIX = "places_"
    private const val FONT = "Noto Sans Regular"
    private const val FONT_BOLD = "Noto Sans Bold"
    private const val HAS_NAME = "[\"has\",\"name\"]"

    /** The layers `places_1`..`places_3` of a place file, most important first. */
    private const val TIER_IMPORTANT = 1
    private const val TIER_COMMON = 2
    private const val TIER_OTHER = 3

    /** The files with places, unless the level shows none. */
    fun sources(labels: MapLabelSources): List<String> = placeFiles(labels).mapIndexed { index, file ->
        "\"$PLACES_PREFIX$index\":{\"type\":\"vector\",\"url\":${quote(OfflineMapStyle.PMTILES_SCHEME + file.path)}}"
    }

    /** [maps] are the sources of the map itself, with the names they hold. */
    fun layers(labels: MapLabelSources, maps: List<LabelledMap>, colors: MapColors): List<String> = buildList {
        val files = placeFiles(labels)
        if (labels.level != MapLabelLevel.OFF) {
            maps.forEach { add(roadNames(it, isAllRoads = labels.level != MapLabelLevel.LIGHT, colors)) }
        }
        for (tier in lastTier(labels.level) downTo TIER_IMPORTANT) {
            maps.forEach { add(mapPlaces(it, tier, files, colors)) }
            files.indices.forEach { add(filePlaces("$PLACES_PREFIX$it", tier, colors)) }
        }
        AREAS.forEach { area -> maps.forEach { add(areaNames(it, area, colors)) } }
    }

    private fun placeFiles(labels: MapLabelSources): List<PlaceSource> =
        if (labels.level == MapLabelLevel.OFF) emptyList() else labels.places

    private fun lastTier(level: MapLabelLevel): Int = when (level) {
        MapLabelLevel.OFF -> 0
        MapLabelLevel.LIGHT -> TIER_IMPORTANT
        MapLabelLevel.MEDIUM -> TIER_COMMON
        MapLabelLevel.FULL -> TIER_OTHER
    }

    private fun areaNames(map: LabelledMap, area: Area, colors: MapColors): String = symbol(
        id = "${map.source}_${area.id}",
        source = map.source,
        sourceLayer = map.schema.areaLayer,
        minZoom = area.minZoom,
        maxZoom = area.maxZoom,
        filter = inFilter(map.schema.areaKey, area.values),
        layout = text(FONT_BOLD, area.textSize) + ",\"text-max-width\":$MAX_WIDTH_EM,\"text-padding\":$AREA_PADDING",
        paint = textPaint(colors.labelArea, colors.labelHalo, AREA_HALO),
    )

    private fun roadNames(map: LabelledMap, isAllRoads: Boolean, colors: MapColors): String {
        val schema = map.schema
        return symbol(
            id = "${map.source}_road_names",
            source = map.source,
            sourceLayer = schema.roadLayer,
            minZoom = ROAD_NAMES_MIN_ZOOM,
            filter = inFilter(schema.roadKey, schema.majorRoads + if (isAllRoads) schema.minorRoads else emptyList()),
            layout = "\"symbol-placement\":\"line\"," + text(FONT, TEXT_SIZE),
            paint = textPaint(colors.label, colors.labelHalo, HALO),
        )
    }

    private fun filePlaces(source: String, tier: Int, colors: MapColors): String = places(
        id = "${source}_$tier",
        source = source,
        sourceLayer = "$PLACES_PREFIX$tier",
        filter = HAS_NAME,
        kind = "[\"get\",\"kind\"]",
        rank = "[\"get\",\"rank\"]",
        colors = colors,
    )

    /** Places the map tiles bring along, except inside the boxes of [files], which hold the same ones and more. */
    private fun mapPlaces(map: LabelledMap, tier: Int, files: List<PlaceSource>, colors: MapColors): String {
        val schema = map.schema
        val isWorship = "[\"==\",[\"get\",\"${schema.worshipKey}\"],\"$WORSHIP\"]"
        fun oneOf(groups: List<PlaceGroup>) = inFilter(schema.placeKey, groups.flatMap { it.values })
        val isInTier = when (tier) {
            TIER_IMPORTANT -> "[\"any\",$isWorship,${oneOf(GROUPS.filter { it.tier == tier })}]"
            TIER_COMMON -> oneOf(GROUPS.filter { it.tier == tier })
            else -> "[\"!\",[\"any\",$isWorship,${oneOf(GROUPS)},${inFilter(schema.placeKey, NOT_PLACES)}]]"
        }
        val filters = listOfNotNull(HAS_NAME, isInTier, outside(files))
        return places(
            id = "${map.source}_$PLACES_PREFIX$tier",
            source = map.source,
            sourceLayer = schema.placeLayer,
            filter = "[\"all\",${filters.joinToString(",")}]",
            kind = "[\"case\",$isWorship,${worshipKind(schema)}," +
                "${matchGroup(schema, "\"other\"") { quote(it.kind) }}]",
            rank = "[\"case\",$isWorship,$RANK_IMPORTANT,${matchGroup(schema, "$RANK_OTHER") { "${it.rank}" }}]",
            colors = colors,
        )
    }

    /** By religion; tiles leave that out where it is unknown, then by name. */
    private fun worshipKind(schema: LabelSchema): String {
        fun isNamed(words: List<String>) =
            words.joinToString(",", "[\"any\",", "]") { "[\"in\",\"$it\",[\"downcase\",[\"get\",\"name\"]]]" }
        val byName = "[\"case\",${isNamed(MUSLIM_NAMES)},\"worship_muslim\"," +
            "${isNamed(CHRISTIAN_NAMES)},\"worship_christian\",\"worship_other\"]"
        return "[\"match\",[\"coalesce\",[\"get\",\"${schema.religionKey}\"],\"$WORSHIP\"]," +
            "\"muslim\",\"worship_muslim\",\"christian\",\"worship_christian\",\"$WORSHIP\",$byName,\"worship_other\"]"
    }

    private fun matchGroup(schema: LabelSchema, otherwise: String, result: (PlaceGroup) -> String): String {
        val cases = GROUPS.joinToString(",") { group ->
            "[${group.values.joinToString(",") { quote(it) }}],${result(group)}"
        }
        return "[\"match\",[\"get\",\"${schema.placeKey}\"],$cases,$otherwise]"
    }

    private fun outside(files: List<PlaceSource>): String? {
        if (files.isEmpty()) return null
        val boxes = files.joinToString(",") { box ->
            val corners = listOf(
                box.minLon to box.minLat,
                box.maxLon to box.minLat,
                box.maxLon to box.maxLat,
                box.minLon to box.maxLat,
                box.minLon to box.minLat,
            )
            "[[${corners.joinToString(",") { (lon, lat) -> "[$lon,$lat]" }}]]"
        }
        return "[\"!\",[\"within\",{\"type\":\"MultiPolygon\",\"coordinates\":[$boxes]}]]"
    }

    @Suppress("LongParameterList") // One layer in either schema.
    private fun places(
        id: String,
        source: String,
        sourceLayer: String,
        filter: String,
        kind: String,
        rank: String,
        colors: MapColors,
    ): String = symbol(
        id = id,
        source = source,
        sourceLayer = sourceLayer,
        minZoom = PLACES_MIN_ZOOM,
        filter = filter,
        layout = "\"symbol-sort-key\":$rank," +
            "\"icon-image\":[\"concat\",\"${MapLabelIcons.ID_PREFIX}\",$kind],\"icon-padding\":$ICON_PADDING," +
            text(FONT, TEXT_SIZE) + ",\"text-anchor\":\"top\",\"text-offset\":[0,$TEXT_BELOW_ICON_EM]," +
            "\"text-max-width\":$MAX_WIDTH_EM,\"text-padding\":$PLACE_PADDING",
        paint = textPaint(colors.label, colors.labelHalo, HALO),
    )

    private fun text(font: String, size: Int) =
        "\"text-field\":[\"get\",\"name\"],\"text-font\":[\"$font\"],\"text-size\":$size"

    private fun textPaint(color: Color, halo: Color, haloWidth: Float) =
        "\"text-color\":${hex(color)},\"text-halo-color\":${hex(halo)},\"text-halo-width\":$haloWidth"

    @Suppress("LongParameterList") // The parts of a style layer.
    private fun symbol(
        id: String,
        source: String,
        sourceLayer: String,
        minZoom: Int,
        filter: String,
        layout: String,
        paint: String,
        maxZoom: Int? = null,
    ) = "{\"id\":\"$id\",\"type\":\"symbol\",\"source\":\"$source\",\"source-layer\":\"$sourceLayer\"," +
        "\"minzoom\":$minZoom," + (maxZoom?.let { "\"maxzoom\":$it," } ?: "") +
        "\"filter\":$filter,\"layout\":{$layout},\"paint\":{$paint}}"

    private class Area(
        val id: String,
        val values: List<String>,
        val minZoom: Int,
        val textSize: Int,
        val maxZoom: Int? = null,
    )

    /** Bottom to top. In Indonesia a town is a kecamatan, a village a desa and a suburb a kelurahan. */
    private val AREAS = listOf(
        Area("villages", listOf("village", "suburb"), minZoom = 12, textSize = 13),
        Area("towns", listOf("town"), minZoom = 8, textSize = 14, maxZoom = 15),
        Area("cities", listOf("city"), minZoom = 3, textSize = 19, maxZoom = 14),
    )

    /** OpenStreetMap values shown as one kind of place; a lower [rank] wins when names collide. */
    private class PlaceGroup(val kind: String, val tier: Int, val rank: Int, val values: List<String>)

    private const val WORSHIP = "place_of_worship"

    /** Parts of names, for the spellings places.py knows ("musol" also finds Musolla). */
    private val MUSLIM_NAMES = listOf("masjid", "majid", "mesjid", "musol", "mushol", "mushal", "langgar", "surau")
    private val CHRISTIAN_NAMES = listOf("gereja", "church", "kapel", "katedral")
    private const val RANK_IMPORTANT = 2
    private const val RANK_COMMON = 4
    private const val RANK_OTHER = 5

    /** The same kinds, tiers and ranks as in the place files (scripts/places/places.py). */
    private val GROUPS = listOf(
        PlaceGroup("bike", TIER_IMPORTANT, rank = 0, listOf("bicycle", "bicycle_repair_station")),
        PlaceGroup("repair", TIER_IMPORTANT, rank = 1, listOf("motorcycle_repair", "tyres", "compressed_air")),
        PlaceGroup("shop", TIER_IMPORTANT, RANK_IMPORTANT, listOf("convenience", "supermarket")),
        PlaceGroup("fuel", TIER_IMPORTANT, RANK_IMPORTANT, listOf("fuel")),
        PlaceGroup("health", TIER_IMPORTANT, RANK_IMPORTANT, listOf("hospital", "clinic")),
        PlaceGroup("car_repair", TIER_IMPORTANT, rank = 3, listOf("car_repair")),
        PlaceGroup(
            "food",
            TIER_COMMON,
            RANK_COMMON,
            listOf(
                "restaurant",
                "cafe",
                "fast_food",
                "food_court",
                "ice_cream",
                "bar",
                "pub",
                "bakery",
                "coffee",
            ),
        ),
        PlaceGroup("school", TIER_COMMON, RANK_COMMON, listOf("school", "kindergarten", "college", "university")),
        PlaceGroup(
            "lodging",
            TIER_COMMON,
            RANK_COMMON,
            listOf("hotel", "guest_house", "hostel", "motel", "apartment", "chalet", "camp_site"),
        ),
        PlaceGroup("money", TIER_COMMON, RANK_COMMON, listOf("bank", "atm")),
        PlaceGroup("health", TIER_COMMON, RANK_COMMON, listOf("pharmacy")),
        PlaceGroup("shop", TIER_COMMON, RANK_COMMON, listOf("marketplace")),
        PlaceGroup("park", TIER_COMMON, RANK_COMMON, listOf("park", "garden", "nature_reserve", "national_park")),
        PlaceGroup("other", TIER_COMMON, RANK_COMMON, listOf("police", "bus_station", "station", "halt")),
    )

    /** Named in the tiles but nothing to ride to; the place files leave them out too. */
    private val NOT_PLACES = listOf(
        "gate",
        "lift_gate",
        "swing_gate",
        "sliding_gate",
        "entrance",
        "bollard",
        "toll_booth",
        "bus_stop",
        "tram_stop",
        "subway_entrance",
        "train_station_entrance",
        "administrative",
    )

    private const val ROAD_NAMES_MIN_ZOOM = 13
    private const val PLACES_MIN_ZOOM = 14
    private const val TEXT_SIZE = 11
    private const val MAX_WIDTH_EM = 8
    private const val HALO = 1.6f
    private const val AREA_HALO = 2f
    private const val AREA_PADDING = 6
    private const val PLACE_PADDING = 4
    private const val ICON_PADDING = 5
    private const val TEXT_BELOW_ICON_EM = 0.9f
}

/** A source of the map style and the schema its names follow. */
internal class LabelledMap(val source: String, val schema: LabelSchema)

/** Where a tile schema keeps its names; both use OpenStreetMap's values. */
@Suppress("LongParameterList") // One name per layer and attribute.
internal class LabelSchema(
    val areaLayer: String,
    val areaKey: String,
    val roadLayer: String,
    val roadKey: String,
    val majorRoads: List<String>,
    val minorRoads: List<String>,
    val placeLayer: String,
    val placeKey: String,
    val worshipKey: String,
    val religionKey: String,
)
