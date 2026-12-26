package com.ridecomp.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.ridecomp.ui.theme.MapColors
import com.ridecomp.ui.theme.RideCompColors

/**
 * MapLibre style in RideComp's dark map colors for either the online OpenFreeMap tiles (OpenMapTiles
 * schema: water, landcover, park, building, transportation; D-90) or offline PMTiles regions (Protomaps
 * schema: earth, water, landuse, roads, buildings; D-64). Names and places come from [MapLabelStyle] (T27.7).
 * Route, ridden track and position come from GeoJSON sources updated at runtime ([MapSourceIds]).
 */
internal object OfflineMapStyle {
    const val PMTILES_SCHEME = "pmtiles://file://"
    private const val SOURCE_PREFIX = "region_"
    private const val ONLINE_SOURCE = "online"
    private const val BUILDINGS_MIN_ZOOM = 14
    private const val ONLINE_BUILDINGS_MIN_ZOOM = 13
    private const val KIND = "kind"
    private const val CLASS = "class"
    private val ONLINE_MINOR_ROADS = listOf("minor", "service", "track", "path", "busway")
    private val ONLINE_MAJOR_ROADS = listOf("motorway", "trunk", "primary", "secondary", "tertiary")
    private val ONLINE_GREEN = listOf("wood", "grass", "forest", "farmland", "wetland")
    private val MINOR_ROADS = listOf("minor_road", "path", "other")
    private val MAJOR_ROADS = listOf("highway", "major_road")
    private val GREEN_LANDUSE =
        listOf("park", "wood", "forest", "nature_reserve", "grass", "garden", "golf_course", "cemetery")

    private val ONLINE_LABELS = LabelSchema(
        areaLayer = "place",
        areaKey = CLASS,
        roadLayer = "transportation_name",
        roadKey = CLASS,
        majorRoads = ONLINE_MAJOR_ROADS,
        minorRoads = ONLINE_MINOR_ROADS,
        placeLayer = "poi",
        placeKey = "subclass",
        worshipKey = CLASS,
        religionKey = "subclass",
    )
    private val REGION_LABELS = LabelSchema(
        areaLayer = "places",
        areaKey = "kind_detail",
        roadLayer = "roads",
        roadKey = KIND,
        majorRoads = MAJOR_ROADS,
        minorRoads = MINOR_ROADS,
        placeLayer = "pois",
        placeKey = KIND,
        worshipKey = KIND,
        religionKey = "kind_detail",
    )

    /**
     * Online tiles when [isOnline]; offline, the online tiles from the cache when [isCached] (T11.11) under one
     * vector source per imported region file (absolute paths in internal storage). With none of them only the
     * ride layers on the background. No text while [labels] is null.
     */
    fun json(
        isOnline: Boolean,
        isCached: Boolean,
        regionPaths: List<String>,
        colors: RideCompColors,
        isDetail: Boolean = false,
        labels: MapLabelSources? = null,
    ): String {
        val map = colors.map
        val regions = if (isOnline) emptyList() else regionPaths
        val usesOnlineTiles = isOnline || isCached
        val sources = buildList {
            if (usesOnlineTiles) {
                add(
                    "\"$ONLINE_SOURCE\":{\"type\":\"vector\",\"url\":${quote(MapConfig.ONLINE_TILES_URL)}}",
                )
            }
            regions.forEachIndexed { index, path ->
                add("\"$SOURCE_PREFIX$index\":{\"type\":\"vector\",\"url\":${quote(PMTILES_SCHEME + path)}}")
            }
            if (labels != null) addAll(MapLabelStyle.sources(labels))
            addAll(geoJsonSources(isDetail))
        }
        // Online tiles draw water on land; offline regions draw land (earth) on water.
        // Without any map the screen must not look like sea.
        val background = if (usesOnlineTiles || regions.isEmpty()) map.land else map.water
        val layers = buildList {
            add("{\"id\":\"background\",\"type\":\"background\",\"paint\":{\"background-color\":${hex(background)}}}")
            if (usesOnlineTiles) addAll(onlineLayers(colors))
            regions.indices.forEach { index -> addAll(regionLayers("$SOURCE_PREFIX$index", colors)) }
            if (isDetail) addAll(extrusionLayers(usesOnlineTiles, regions.indices.toList(), colors))
            val named = labelledMaps(usesOnlineTiles, regions.size)
            if (labels != null) addAll(MapLabelStyle.underRoute(labels, named, map))
            addAll(lines(colors, isDetail))
            if (labels != null) addAll(MapLabelStyle.aboveRoute(labels, named, map))
            addAll(points(colors, isDetail))
        }
        val glyphs = if (labels != null) ",\"glyphs\":\"${MapLabelStyle.GLYPHS_URL}\"" else ""
        return "{\"version\":8$glyphs,\"sources\":{${sources.joinToString(",")}}," +
            "\"layers\":[${layers.joinToString(",")}]}"
    }

    private fun lines(colors: RideCompColors, isDetail: Boolean): List<String> =
        rideLines(colors) + if (isDetail) detailLines(colors) else emptyList()

    private fun points(colors: RideCompColors, isDetail: Boolean): List<String> =
        ridePoints(colors) + if (isDetail) endpoints(colors) else emptyList()

    private fun labelledMaps(usesOnlineTiles: Boolean, regionCount: Int): List<LabelledMap> = buildList {
        if (usesOnlineTiles) add(LabelledMap(ONLINE_SOURCE, ONLINE_LABELS))
        repeat(regionCount) { add(LabelledMap("$SOURCE_PREFIX$it", REGION_LABELS)) }
    }

    private fun regionLayers(source: String, colors: RideCompColors): List<String> {
        val map = colors.map
        return listOf(
            fill("${source}_earth", source, "earth", map.land),
            fill("${source}_park", source, "landuse", map.park, inFilter(KIND, GREEN_LANDUSE)),
            fill("${source}_water", source, "water", map.water),
            buildings(source, "buildings", BUILDINGS_MIN_ZOOM, map),
        ) + roadLayers(source, "roads", inFilter(KIND, MINOR_ROADS), inFilter(KIND, MAJOR_ROADS), map)
    }

    /** OpenFreeMap layers (OpenMapTiles schema, maxzoom 14, overzoomed above). */
    private fun onlineLayers(colors: RideCompColors): List<String> {
        val map = colors.map
        val source = ONLINE_SOURCE
        return listOf(
            fill("${source}_green", source, "landcover", map.park, inFilter(CLASS, ONLINE_GREEN)),
            fill("${source}_park", source, "park", map.park),
            fill("${source}_water", source, "water", map.water),
            buildings(source, "building", ONLINE_BUILDINGS_MIN_ZOOM, map),
        ) + roadLayers(
            source,
            "transportation",
            inFilter(CLASS, ONLINE_MINOR_ROADS),
            inFilter(CLASS, ONLINE_MAJOR_ROADS),
            map,
        )
    }

    /** Roads widen with the zoom; all edges lie under all roads, so crossings stay open (T27.6, D-259). */
    private fun roadLayers(source: String, layer: String, minor: String, major: String, map: MapColors): List<String> {
        fun road(name: String, color: Color, width: String, filter: String) =
            line("${source}_$name", source, layer, color, width, filter)
        return listOfNotNull(
            map.roadMinorEdge?.let { road("minor_edge", it, byZoom(MINOR_ROAD_WIDTHS, ROAD_EDGE), minor) },
            map.roadMajorEdge?.let { road("major_edge", it, byZoom(MAJOR_ROAD_WIDTHS, ROAD_EDGE), major) },
            road("minor", map.roadMinor, byZoom(MINOR_ROAD_WIDTHS), minor),
            road("major", map.roadMajor, byZoom(MAJOR_ROAD_WIDTHS), major),
        )
    }

    private fun byZoom(widths: Map<Int, Float>, extra: Float = 0f): String =
        widths.entries.joinToString(",", "[\"interpolate\",[\"exponential\",$ROAD_GROWTH],[\"zoom\"],", "]") {
            "${it.key},${it.value + extra}"
        }

    private fun geoJsonSources(isDetail: Boolean): List<String> {
        val ids = if (isDetail) MapSourceIds.ALL + MapSourceIds.DETAIL else MapSourceIds.ALL
        return ids.map { id ->
            // line-gradient (the speed line) needs the line's progress, which MapLibre only computes on request.
            val metrics = if (id == MapSourceIds.ROUTE_SPEED) ",\"lineMetrics\":true" else ""
            val tiles = if (id == MapSourceIds.HEAT) {
                ""
            } else {
                ",\"maxzoom\":$RIDE_TILES_MAX_ZOOM,\"tolerance\":$RIDE_TOLERANCE"
            }
            "\"$id\":{\"type\":\"geojson\"$metrics$tiles,\"data\":{\"type\":\"FeatureCollection\",\"features\":[]}}"
        }
    }

    /**
     * 3D buildings of the detail page (Fase 19, D-177), hidden until the page tilts: the same tiles as the flat
     * ones (OpenMapTiles `building` with render_height; Protomaps `buildings` with height), no extra source.
     */
    private fun extrusionLayers(
        usesOnlineTiles: Boolean,
        regionIndexes: List<Int>,
        colors: RideCompColors,
    ): List<String> = buildList {
        if (usesOnlineTiles) {
            add(
                extrusion(
                    "${ONLINE_SOURCE}_buildings_3d",
                    ONLINE_SOURCE,
                    "building",
                    "render_height",
                    extrusionColor(colors),
                ),
            )
        }
        regionIndexes.forEach { i ->
            val source = "$SOURCE_PREFIX$i"
            add(extrusion("${source}_buildings_3d", source, "buildings", "height", extrusionColor(colors)))
        }
    }

    /** Roofs a step lighter than the flat buildings (flat color, no shading cost): readable on both themes. */
    private fun extrusionColor(colors: RideCompColors): Color =
        lerp(colors.map.building, colors.textPrimary, EXTRUSION_LIGHTEN)

    private fun extrusion(id: String, source: String, layer: String, heightKey: String, color: Color) =
        "{\"id\":\"$id\",\"type\":\"fill-extrusion\",\"source\":\"$source\",\"source-layer\":\"$layer\"," +
            "\"minzoom\":$ONLINE_BUILDINGS_MIN_ZOOM,\"layout\":{\"visibility\":\"none\"}," +
            "\"paint\":{\"fill-extrusion-color\":${hex(color)}," +
            "\"fill-extrusion-height\":[\"coalesce\",[\"get\",\"$heightKey\"],$DEFAULT_BUILDING_HEIGHT_M]," +
            "\"fill-extrusion-base\":[\"coalesce\",[\"get\",\"render_min_height\"],0]," +
            "\"fill-extrusion-opacity\":$EXTRUSION_OPACITY}}"

    /** All rides, the speed line and its placeholder gradient (replaced at runtime). */
    private fun detailLines(colors: RideCompColors): List<String> = listOf(
        // Half transparent: where rides overlap the color adds up, so the roads ridden most stand out.
        "{\"id\":\"heat\",\"type\":\"line\",\"source\":\"${MapSourceIds.HEAT}\"," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\"}," +
            "\"paint\":{\"line-color\":${hex(colors.accent)},\"line-width\":$HEAT_WIDTH," +
            "\"line-opacity\":$HEAT_OPACITY}}",
        // The speed colors include the yellow of light-theme roads: a dark edge there.
        routeEdge(MapSourceIds.ROUTE_SPEED, if (colors.isDark) colors.bg else colors.textPrimary),
        "{\"id\":\"${MapLayerIds.ROUTE_SPEED}\",\"type\":\"line\",\"source\":\"${MapSourceIds.ROUTE_SPEED}\"," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\",\"visibility\":\"none\"}," +
            "\"paint\":{\"line-width\":$ROUTE_WIDTH," +
            "\"line-gradient\":[\"interpolate\",[\"linear\"],[\"line-progress\"]," +
            "0,${hex(colors.accent)},1,${hex(colors.accent)}]}}",
    )

    /** The start and finish markers. */
    private fun endpoints(colors: RideCompColors): List<String> = listOf(
        "{\"id\":\"endpoint_halo\",\"type\":\"circle\",\"source\":\"${MapSourceIds.ENDPOINTS}\"," +
            "\"paint\":{\"circle-radius\":$ENDPOINT_HALO_RADIUS,\"circle-color\":${hex(colors.textPrimary)}}}",
        "{\"id\":\"endpoint\",\"type\":\"circle\",\"source\":\"${MapSourceIds.ENDPOINTS}\"," +
            "\"paint\":{\"circle-radius\":$ENDPOINT_RADIUS,\"circle-color\":[\"match\",[\"get\",\"kind\"]," +
            "\"${MapSourceIds.KIND_START}\",${hex(colors.ok)},${hex(colors.danger)}]}}",
    )

    private fun rideLines(colors: RideCompColors): List<String> = listOf(
        routeEdge(MapSourceIds.ROUTE, colors.bg),
        routeEdge(MapSourceIds.RIDDEN, colors.bg),
        "{\"id\":\"route\",\"type\":\"line\",\"source\":\"${MapSourceIds.ROUTE}\"," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\"}," +
            "\"paint\":{\"line-color\":${hex(colors.accent)},\"line-width\":$ROUTE_WIDTH}}",
        "{\"id\":\"route_gaps\",\"type\":\"line\",\"source\":\"${MapSourceIds.ROUTE_GAPS}\"," +
            "\"paint\":{\"line-color\":${hex(colors.accent)},\"line-width\":$ROUTE_WIDTH," +
            "\"line-dasharray\":[$GAP_DASH,$GAP_SPACE]}}",
        "{\"id\":\"ridden\",\"type\":\"line\",\"source\":\"${MapSourceIds.RIDDEN}\"," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\"}," +
            "\"paint\":{\"line-color\":${hex(colors.track)},\"line-width\":$ROUTE_WIDTH}}",
        routeEdge(MapSourceIds.WAY_BACK, colors.bg),
        "{\"id\":\"way_back\",\"type\":\"line\",\"source\":\"${MapSourceIds.WAY_BACK}\"," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\"}," +
            "\"paint\":{\"line-color\":${hex(colors.textPrimary)},\"line-width\":$WAY_BACK_WIDTH," +
            "\"line-dasharray\":[$WAY_BACK_DASH,$WAY_BACK_SPACE]}}",
    )

    private fun ridePoints(colors: RideCompColors): List<String> = listOf(
        // Only the end: a circle layer would draw every corner of the line too.
        "{\"id\":\"way_back_end\",\"type\":\"circle\",\"source\":\"${MapSourceIds.WAY_BACK}\"," +
            "\"filter\":[\"==\",[\"geometry-type\"],\"Point\"]," +
            "\"paint\":{\"circle-radius\":$POSITION_RADIUS,\"circle-color\":${hex(colors.accent)}," +
            "\"circle-stroke-width\":$POSITION_STROKE,\"circle-stroke-color\":${hex(colors.textPrimary)}}}",
        "{\"id\":\"marker\",\"type\":\"circle\",\"source\":\"${MapSourceIds.MARKER}\"," +
            "\"paint\":{\"circle-radius\":$POSITION_RADIUS,\"circle-color\":${hex(colors.ok)}," +
            "\"circle-stroke-width\":$POSITION_STROKE,\"circle-stroke-color\":${hex(colors.bg)}}}",
        // Under the rider: at the start both are at the same place.
        "{\"id\":\"ghost\",\"type\":\"circle\",\"source\":\"${MapSourceIds.GHOST}\"," +
            "\"paint\":{\"circle-radius\":$GHOST_RADIUS,\"circle-color\":${hex(colors.track)}," +
            "\"circle-stroke-width\":$GHOST_STROKE,\"circle-stroke-color\":${hex(colors.textPrimary)}}}",
        "{\"id\":\"ghost_icon\",\"type\":\"symbol\",\"source\":\"${MapSourceIds.GHOST}\"," +
            "\"layout\":{\"icon-image\":\"${MapImageIds.GHOST}\",\"icon-size\":$GHOST_ICON_SCALE," +
            "\"icon-allow-overlap\":true}}",
        "{\"id\":\"position\",\"type\":\"circle\",\"source\":\"${MapSourceIds.POSITION}\"," +
            "\"paint\":{\"circle-radius\":$POSITION_RADIUS,\"circle-color\":${hex(colors.textPrimary)}," +
            "\"circle-stroke-width\":$POSITION_STROKE,\"circle-stroke-color\":${hex(colors.bg)}}}",
    )

    private fun routeEdge(source: String, color: Color) =
        "{\"id\":\"${source}_edge\",\"type\":\"line\",\"source\":\"$source\"," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\"}," +
            "\"paint\":{\"line-color\":${hex(color)},\"line-width\":$ROUTE_EDGE_WIDTH}}"

    /** Without `fill-antialias`: a second draw call per tile that only smooths the edge, in the same color. */
    private fun fill(id: String, source: String, layer: String, color: Color, filter: String? = null) =
        "{\"id\":\"$id\",\"type\":\"fill\",\"source\":\"$source\",\"source-layer\":\"$layer\"" +
            (filter?.let { ",\"filter\":$it" } ?: "") +
            ",\"paint\":{\"fill-color\":${hex(color)},\"fill-antialias\":false}}"

    private fun buildings(source: String, layer: String, minZoom: Int, map: MapColors) =
        "{\"id\":\"$source${MapLayerIds.BUILDINGS_FLAT_SUFFIX}\",\"type\":\"fill\",\"source\":\"$source\"," +
            "\"source-layer\":\"$layer\",\"minzoom\":$minZoom,\"paint\":{\"fill-color\":${hex(map.building)}," +
            "\"fill-outline-color\":${hex(map.buildingEdge)}}}"

    private fun line(id: String, source: String, layer: String, color: Color, width: String, filter: String) =
        "{\"id\":\"$id\",\"type\":\"line\",\"source\":\"$source\",\"source-layer\":\"$layer\",\"filter\":$filter," +
            "\"layout\":{\"line-cap\":\"round\",\"line-join\":\"round\"}," +
            "\"paint\":{\"line-color\":${hex(color)},\"line-width\":$width}}"

    fun inFilter(attribute: String, values: List<String>): String =
        "[\"in\",[\"get\",\"$attribute\"],[\"literal\",[${values.joinToString(",") { quote(it) }}]]]"

    /** `#RRGGBB` of an opaque token. */
    fun hex(color: Color): String = quote("#%06X".format(color.toArgb() and RGB_MASK))

    /** JSON string literal; region paths come from our own storage but are escaped anyway. */
    fun quote(text: String): String = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private const val RGB_MASK = 0xFFFFFF

    /**
     * Each tile of a line is a few draw calls per frame, and at the ride zoom one of these covers the screen instead
     * of four. The many points of [MapSourceIds.HEAT] stay in smaller tiles.
     */
    private const val RIDE_TILES_MAX_ZOOM = 13

    /**
     * MapLibre leaves out points that are closer than this to the line, in 1/512 of a tile of [RIDE_TILES_MAX_ZOOM]:
     * 0.24 m here. With rounding a line is at most about 0.5 m off, less than one dp at the closest zoom. The default
     * of 0.375 cuts corners by 3.6 m.
     */
    private const val RIDE_TOLERANCE = 0.025
    private const val ROUTE_WIDTH = 6f
    private const val HEAT_WIDTH = 5f
    private const val HEAT_OPACITY = 0.6f

    /** Dash and space of a line without GPS, in line widths. */
    private const val GAP_DASH = 1f
    private const val GAP_SPACE = 1.5f

    /** Road widths by zoom; the map follows the rider at 15.5. */
    private val MINOR_ROAD_WIDTHS = mapOf(10 to 0.5f, 13 to 1f, 16 to 5f, 18 to 12f)
    private val MAJOR_ROAD_WIDTHS = mapOf(10 to 1.5f, 13 to 2.5f, 16 to 9f, 18 to 20f)
    private const val ROAD_GROWTH = 1.6f
    private const val ROAD_EDGE = 1.5f

    /** Edge around the route and the ridden track: they cross light and dark roads. */
    private const val ROUTE_EDGE_WIDTH = 9f
    private const val WAY_BACK_WIDTH = 5f

    /** In line widths; round ends make dots of the short dashes. */
    private const val WAY_BACK_DASH = 0.4f
    private const val WAY_BACK_SPACE = 2f
    private const val POSITION_RADIUS = 8f
    private const val POSITION_STROKE = 3f
    private const val GHOST_RADIUS = 13f
    private const val GHOST_STROKE = 2f
    private const val GHOST_ICON_SCALE = 0.75f
    private const val ENDPOINT_HALO_RADIUS = 12f
    private const val ENDPOINT_RADIUS = 8f
    private const val DEFAULT_BUILDING_HEIGHT_M = 8
    private const val EXTRUSION_OPACITY = 0.9f
    private const val EXTRUSION_LIGHTEN = 0.12f
}

/** GeoJSON sources the map composable updates while riding. */
internal object MapSourceIds {
    const val ROUTE = "route"

    /** Straight lines across stretches without GPS, dashed (D-149). */
    const val ROUTE_GAPS = "route_gaps"
    const val RIDDEN = "ridden"
    const val POSITION = "position"

    /** A place to go back to, e.g. the ride start (T7.2). */
    const val MARKER = "marker"

    /** The ride being raced (T29.1b). */
    const val GHOST = "ghost"

    /** Over roads back to the route (T27.0). */
    const val WAY_BACK = "way_back"
    val ALL = listOf(ROUTE, ROUTE_GAPS, RIDDEN, WAY_BACK, POSITION, MARKER, GHOST)

    /** Detail page only (Fase 19): the route colored by speed (needs lineMetrics) and its start/finish points. */
    const val ROUTE_SPEED = "route_speed"
    const val ENDPOINTS = "endpoints"
    const val KIND_START = "start"
    const val KIND_FINISH = "finish"

    /** All rides at once (T27.1). */
    const val HEAT = "heat"
    val DETAIL = listOf(ROUTE_SPEED, ENDPOINTS, HEAT)
}

/** The online map (D-90). */
object MapConfig {
    /** OpenFreeMap TileJSON (OpenMapTiles schema, no key; the dated tile path comes from it). */
    const val ONLINE_TILES_URL = "https://tiles.openfreemap.org/planet"
}

/** Images added to the style at runtime. */
internal object MapImageIds {
    const val GHOST = "ghost_icon"
}

/** Style layer ids the detail page switches at runtime (Fase 19). */
internal object MapLayerIds {
    const val ROUTE = "route"
    const val ROUTE_SPEED = "route_speed"
    const val BUILDINGS_FLAT_SUFFIX = "_buildings"
    const val BUILDINGS_3D_SUFFIX = "_buildings_3d"
}
