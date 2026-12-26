package com.ridecomp.ui.map

import androidx.compose.ui.graphics.Color
import com.ridecomp.ui.map.OfflineMapStyle.hex
import com.ridecomp.ui.map.OfflineMapStyle.inFilter
import com.ridecomp.ui.map.OfflineMapStyle.quote
import com.ridecomp.ui.theme.MapColors

/**
 * The text and icon layers of [OfflineMapStyle] (T27.7). MapLibre places the upper layers first, so where names
 * collide the area wins, then the large road, the important place, the small road and the other places (D-272).
 * Only the layers the level shows are made.
 *
 * Every layer costs draw calls in each frame, for each tile on the screen (see EVALUATION.md of T27.7). So a place is
 * one text with its icon inside, a place file is one or two layers, and nothing uses `symbol-sort-key`, which splits
 * a layer into one draw call per value.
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
    private const val NAME = "[\"get\",\"name\"]"
    private const val HAS_NAME = "[\"has\",\"name\"]"
    private const val RANK = "[\"get\",\"rank\"]"

    /**
     * The only layer of a place file. Each of its tiles has the most important place first, and that one wins where
     * names of the same tile collide. Between two tiles the order is up to MapLibre.
     */
    private const val FILE_LAYER = "places"

    /**
     * Most important first. [lastRank] is the last `rank` of the tier in a place file (scripts/places/places.py).
     * Workshops are a tier of their own because the maps' tiles do not have them first.
     */
    private enum class Tier(val id: String, val minZoom: Int, val lastRank: Int) {
        WORKSHOP("workshop", minZoom = 14, lastRank = 1),
        IMPORTANT("important", minZoom = 14, lastRank = 3),
        COMMON("common", minZoom = 15, lastRank = 4),
        OTHER("other", minZoom = 16, lastRank = 5),
    }

    /** The files with places, unless the level shows none. */
    fun sources(labels: MapLabelSources): List<String> = placeFiles(labels).mapIndexed { index, file ->
        "\"$PLACES_PREFIX$index\":{\"type\":\"vector\",\"url\":${quote(OfflineMapStyle.PMTILES_SCHEME + file.path)}}"
    }

    /** Places and small roads. [maps] are the sources of the map itself, with the names they hold. */
    fun underRoute(labels: MapLabelSources, maps: List<LabelledMap>, colors: MapColors): List<String> = buildList {
        if (labels.level == MapLabelLevel.OFF) return@buildList
        val files = labels.places
        val lessImportant = lessImportantTiers(labels.level)
        val roadZoom = if (labels.level == MapLabelLevel.LIGHT) LIGHT_MINOR_ROADS_MIN_ZOOM else ROAD_NAMES_MIN_ZOOM

        lessImportant.reversed().forEach { tier -> maps.forEach { add(mapPlaces(it, tier, files, colors)) } }
        if (lessImportant.isNotEmpty()) {
            files.indices.forEach { add(otherFilePlaces("$PLACES_PREFIX$it", lessImportant, colors)) }
        }
        maps.forEach { add(roadNames(it, "minor", it.schema.minorRoads, roadZoom, colors)) }
        listOf(Tier.IMPORTANT, Tier.WORKSHOP).forEach { tier ->
            maps.forEach { add(mapPlaces(it, tier, files, colors)) }
        }
        files.indices.forEach { add(importantFilePlaces("$PLACES_PREFIX$it", colors)) }
    }

    /** Large roads and areas, so the name of the road being ridden can be read. */
    fun aboveRoute(labels: MapLabelSources, maps: List<LabelledMap>, colors: MapColors): List<String> = buildList {
        if (labels.level != MapLabelLevel.OFF) {
            maps.forEach { add(roadNames(it, "major", it.schema.majorRoads, ROAD_NAMES_MIN_ZOOM, colors)) }
        }
        AREAS.forEach { area -> maps.forEach { add(areaNames(it, area, colors)) } }
    }

    /** The kinds of places with a layer at [level]. */
    fun kinds(level: MapLabelLevel): List<PlaceKind> {
        if (level == MapLabelLevel.OFF) return emptyList()
        val tiers = listOf(Tier.WORKSHOP, Tier.IMPORTANT) + lessImportantTiers(level)
        // As in [mapPlaces]: worship is told by its class, and the last tier takes what no group holds.
        val ungrouped = mapOf(Tier.IMPORTANT to PlaceKind.WORSHIP, Tier.OTHER to PlaceKind.OTHER)
        return (
            GROUPS.filter {
                it.tier in tiers
            }.map { it.kind } + tiers.mapNotNull(ungrouped::get)
            ).distinct().sorted()
    }

    /** The files the level opens. */
    fun placeFiles(labels: MapLabelSources): List<PlaceSource> =
        if (labels.level == MapLabelLevel.OFF) emptyList() else labels.places

    private fun lessImportantTiers(level: MapLabelLevel): List<Tier> = when (level) {
        MapLabelLevel.OFF, MapLabelLevel.LIGHT -> emptyList()
        MapLabelLevel.MEDIUM -> listOf(Tier.COMMON)
        MapLabelLevel.FULL -> listOf(Tier.COMMON, Tier.OTHER)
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

    private fun roadNames(
        map: LabelledMap,
        name: String,
        roads: List<String>,
        minZoom: Int,
        colors: MapColors,
    ): String = symbol(
        id = "${map.source}_road_names_$name",
        source = map.source,
        sourceLayer = map.schema.roadLayer,
        minZoom = minZoom,
        filter = inFilter(map.schema.roadKey, roads),
        layout = "\"symbol-placement\":\"line\"," + text(FONT, TEXT_SIZE),
        paint = textPaint(colors.label, colors.labelHalo, HALO),
    )

    private fun importantFilePlaces(source: String, colors: MapColors): String =
        filePlaces(source, Tier.IMPORTANT, "[\"<=\",$RANK,${Tier.IMPORTANT.lastRank}]", colors)

    /** All [tiers] in one layer; its filter adds the less important ones as the map zooms in. */
    private fun otherFilePlaces(source: String, tiers: List<Tier>, colors: MapColors): String {
        val first = tiers.first()
        val next = tiers.drop(1).joinToString("") { ",${it.minZoom},${it.lastRank}" }
        val shownRank = if (next.isEmpty()) "${first.lastRank}" else "[\"step\",[\"zoom\"],${first.lastRank}$next]"
        val isLessImportant = "[\">\",$RANK,${Tier.IMPORTANT.lastRank}]"
        val filter = "[\"all\",$isLessImportant,[\"<=\",$RANK,$shownRank]]"
        return filePlaces(source, Tier.OTHER, filter, colors, first.minZoom)
    }

    private fun filePlaces(
        source: String,
        tier: Tier,
        filter: String,
        colors: MapColors,
        minZoom: Int = tier.minZoom,
    ): String = places(
        id = "${source}_${tier.id}",
        source = source,
        sourceLayer = FILE_LAYER,
        minZoom = minZoom,
        filter = filter,
        kind = "[\"get\",\"kind\"]",
        colors = colors,
    )

    /** Places the map tiles bring along, except inside the boxes of [files], which hold the same ones and more. */
    private fun mapPlaces(map: LabelledMap, tier: Tier, files: List<PlaceSource>, colors: MapColors): String {
        val schema = map.schema
        val isWorship = "[\"==\",[\"get\",\"${schema.worshipKey}\"],\"$WORSHIP\"]"
        fun oneOf(groups: List<PlaceGroup>) = inFilter(schema.placeKey, groups.flatMap { it.values })
        val isInTier = when (tier) {
            Tier.IMPORTANT -> "[\"any\",$isWorship,${oneOf(GROUPS.filter { it.tier == tier })}]"
            Tier.WORKSHOP, Tier.COMMON -> oneOf(GROUPS.filter { it.tier == tier })
            Tier.OTHER -> "[\"!\",[\"any\",$isWorship,${oneOf(GROUPS)},${inFilter(schema.placeKey, NOT_PLACES)}]]"
        }
        val filters = listOfNotNull(HAS_NAME, isInTier, outside(files))
        return places(
            id = "${map.source}_$PLACES_PREFIX${tier.id}",
            source = map.source,
            sourceLayer = schema.placeLayer,
            minZoom = tier.minZoom,
            filter = "[\"all\",${filters.joinToString(",")}]",
            kind = "[\"case\",$isWorship,${worshipKind(schema)},${kindOf(schema)}]",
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

    private fun kindOf(schema: LabelSchema): String {
        val cases = GROUPS.joinToString(",") { group ->
            "[${group.values.joinToString(",") { quote(it) }}],${quote(group.kind.icon)}"
        }
        return "[\"match\",[\"get\",\"${schema.placeKey}\"],$cases,\"other\"]"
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

    /** The icon is the first line of the text, its middle on the place. */
    @Suppress("LongParameterList") // One layer in either schema.
    private fun places(
        id: String,
        source: String,
        sourceLayer: String,
        minZoom: Int,
        filter: String,
        kind: String,
        colors: MapColors,
    ): String = symbol(
        id = id,
        source = source,
        sourceLayer = sourceLayer,
        minZoom = minZoom,
        filter = filter,
        layout = text(
            FONT,
            TEXT_SIZE,
            field = "[\"format\",[\"image\",[\"concat\",\"${MapLabelIcons.ID_PREFIX}\",$kind]],{},\"\\n\",{},$NAME,{}]",
        ) + ",\"text-anchor\":\"top\",\"text-offset\":[0,$ICON_MIDDLE_EM]," +
            "\"text-max-width\":$MAX_WIDTH_EM,\"text-padding\":$PLACE_PADDING",
        paint = textPaint(colors.label, colors.labelHalo, HALO),
    )

    private fun text(font: String, size: Int, field: String = NAME) =
        "\"text-field\":$field,\"text-font\":[\"$font\"],\"text-size\":$size"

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

    /** OpenStreetMap values shown as one kind of place. */
    private class PlaceGroup(val kind: PlaceKind, val tier: Tier, val values: List<String>)

    private const val WORSHIP = "place_of_worship"

    /** Parts of names, for the spellings places.py knows ("musol" also finds Musolla). */
    private val MUSLIM_NAMES = listOf("masjid", "majid", "mesjid", "musol", "mushol", "mushal", "langgar", "surau")
    private val CHRISTIAN_NAMES = listOf("gereja", "church", "kapel", "katedral")

    /** The same kinds and tiers as in the place files (scripts/places/places.py). */
    private val GROUPS = listOf(
        PlaceGroup(PlaceKind.BIKE, Tier.WORKSHOP, listOf("bicycle", "bicycle_repair_station")),
        PlaceGroup(PlaceKind.REPAIR, Tier.WORKSHOP, listOf("motorcycle_repair", "tyres", "compressed_air")),
        PlaceGroup(PlaceKind.SHOP, Tier.IMPORTANT, listOf("convenience", "supermarket")),
        PlaceGroup(PlaceKind.FUEL, Tier.IMPORTANT, listOf("fuel")),
        PlaceGroup(PlaceKind.HEALTH, Tier.IMPORTANT, listOf("hospital", "clinic")),
        PlaceGroup(PlaceKind.CAR_REPAIR, Tier.IMPORTANT, listOf("car_repair")),
        PlaceGroup(
            PlaceKind.FOOD,
            Tier.COMMON,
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
        PlaceGroup(PlaceKind.SCHOOL, Tier.COMMON, listOf("school", "kindergarten", "college", "university")),
        PlaceGroup(
            PlaceKind.LODGING,
            Tier.COMMON,
            listOf("hotel", "guest_house", "hostel", "motel", "apartment", "chalet", "camp_site"),
        ),
        PlaceGroup(PlaceKind.MONEY, Tier.COMMON, listOf("bank", "atm")),
        PlaceGroup(PlaceKind.HEALTH, Tier.COMMON, listOf("pharmacy")),
        PlaceGroup(PlaceKind.SHOP, Tier.COMMON, listOf("marketplace")),
        PlaceGroup(PlaceKind.PARK, Tier.COMMON, listOf("park", "garden", "nature_reserve", "national_park")),
        PlaceGroup(PlaceKind.PUBLIC, Tier.COMMON, listOf("police", "bus_station", "station", "halt")),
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
    private const val LIGHT_MINOR_ROADS_MIN_ZOOM = 16
    private const val TEXT_SIZE = 11
    private const val MAX_WIDTH_EM = 8
    private const val HALO = 1.6f
    private const val AREA_HALO = 2f
    private const val AREA_PADDING = 6
    private const val PLACE_PADDING = 4

    /** Moves the text up by half an icon, so the middle of the icon is on the place. */
    private const val ICON_MIDDLE_EM = -MapLabelIcons.SIZE_DP / 2f / TEXT_SIZE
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
