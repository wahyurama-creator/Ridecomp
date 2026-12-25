package com.ridecomp.ui.map

import android.annotation.SuppressLint
import android.graphics.PointF
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ridecomp.ui.R
import com.ridecomp.ui.component.MapAttribution
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Where the planner's map looks. */
@Immutable
sealed interface PlannerCamera {
    /** Higher = asked for later: the map goes there, also when it was there before or the rider moved it. */
    val request: Int

    data class Place(val at: MapPoint, override val request: Int = 0) : PlannerCamera

    data class Area(val southWest: MapPoint, val northEast: MapPoint, override val request: Int = 0) : PlannerCamera

    /** Nothing known about the rider: Indonesia. */
    data object Country : PlannerCamera {
        override val request = 0
    }
}

/** From one point to the next; empty while the way is still searched, then drawn straight. */
@Immutable
data class PlannerLine(val points: ImmutableList<MapPoint>, val isRoad: Boolean)

/** What the planner's map draws. [selected] can be dragged. */
@Immutable
data class PlannerDrawing(
    val points: ImmutableList<MapPoint>,
    /** Line i leads from point i to the next, on a loop the last one back to the first. */
    val lines: ImmutableList<PlannerLine>,
    val selected: Int? = null,
    /** Where a point may be inserted. */
    val candidate: MapPoint? = null,
    val position: MapPoint? = null,
)

/** What the rider does on the planner's map; radii are what a finger covers there, in meters. */
@Immutable
class PlannerMapActions(
    val onTap: (at: MapPoint, radiusM: Double) -> Unit,
    val onMove: (index: Int, to: MapPoint, radiusM: Double) -> Unit,
    val onDragging: (Boolean) -> Unit,
    val onLocate: () -> Unit,
)

/**
 * The map to draw a route on (T31.3): numbered points, roads in accent, straight parts dashed. GPS is not used here.
 * The MapView follows the screen lifecycle and is destroyed with the composable (09 §1).
 */
@Composable
fun RoutePlannerMap(
    drawing: PlannerDrawing,
    camera: PlannerCamera,
    mapSource: MapSource,
    regionPaths: ImmutableList<String>,
    description: String,
    actions: PlannerMapActions,
    modifier: Modifier = Modifier,
    isLocating: Boolean = false,
    /** The place touched in the climb chart. */
    touched: MapPoint? = null,
) {
    val context = LocalContext.current
    val io = LocalMapIoContext.current
    val options by produceState<MapLibreMapOptions?>(null, context, io) {
        value = MapEngine.prepareView(context, io)
    }
    val ready = options
    if (ready == null) {
        // Replaced as a whole: a MapView added to a box that is already there may stay empty (see RouteMap).
        Box(modifier = modifier.semantics { contentDescription = description })
        return
    }
    Box(modifier = modifier.semantics { contentDescription = description }) {
        PreparedPlannerMap(
            ready,
            drawing,
            camera,
            mapSource,
            regionPaths,
            actions,
            touched,
            Modifier.matchParentSize(),
        )
        MapAttribution(
            text = stringResource(attributionRes(mapSource, regionPaths.isNotEmpty())),
            modifier = Modifier.align(Alignment.BottomStart),
        )
        Box(modifier = Modifier.align(Alignment.BottomEnd).padding(RideCompDimens.spacingS)) {
            MapControlButton(stringResource(R.string.planner_map_locate), actions.onLocate) {
                if (isLocating) {
                    CircularProgressIndicator(
                        color = RideCompTheme.colors.accent,
                        modifier = Modifier.padding(PROGRESS_INSET),
                    )
                } else {
                    MapControlIcon(R.drawable.ic_my_location)
                }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList") // The inputs of RoutePlannerMap plus the prepared options.
private fun PreparedPlannerMap(
    options: MapLibreMapOptions,
    drawing: PlannerDrawing,
    camera: PlannerCamera,
    mapSource: MapSource,
    regionPaths: ImmutableList<String>,
    actions: PlannerMapActions,
    touched: MapPoint?,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val colors = RideCompTheme.colors
    val styleJson = remember(mapSource, regionPaths, colors) {
        OfflineMapStyle.json(mapSource.isOnline, mapSource.isCached, regionPaths, colors)
    }
    val pins = remember(colors, density) { PlannerPins(colors, density) }
    val currentActions by rememberUpdatedState(actions)
    val currentDrawing by rememberUpdatedState(drawing)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    // Where the finger holds the chosen point; null when nothing is dragged.
    var dragged by remember { mutableStateOf<MapPoint?>(null) }
    var savedView by rememberSaveable { mutableStateOf<DoubleArray?>(null) }
    var savedRequest by rememberSaveable { mutableIntStateOf(0) }
    // Read before the new MapView reports its own first position. A newer request wins, e.g. a map just downloaded.
    val leftAt = remember { savedView.takeIf { camera.request <= savedRequest } }
    var isRestored by remember { mutableStateOf(leftAt == null) }
    val mapView = remember { MapView(context, options).apply { onCreate(null) } }
    DisposableEffect(lifecycle, mapView) {
        val observer = mapView.lifecycleObserver()
        lifecycle.addObserver(observer)
        mapView.getMapAsync { loaded ->
            loaded.configureForPlanner()
            mapView.listen(
                map = loaded,
                radiusPx = with(density) { FINGER_RADIUS.toPx() },
                drawing = { currentDrawing },
                actions = { currentActions },
                onDrag = { dragged = it },
                onView = { savedView = it },
            )
            map = loaded
        }
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.release(lifecycle.currentState)
            map = null
            style = null
        }
    }
    LaunchedEffect(map, styleJson) {
        val loaded = map ?: return@LaunchedEffect
        MapLibre.setConnected(mapSource.isOnline)
        style = null
        loaded.setStyle(pins.addTo(Style.Builder().fromJson(styleJson))) { style = it }
    }
    LaunchedEffect(map, camera) {
        val loaded = map ?: return@LaunchedEffect
        savedRequest = camera.request
        if (leftAt != null && !isRestored) {
            // Back from another screen, turned, or closed by Android: the map stays where the rider left it.
            isRestored = true
            loaded.moveCamera(CameraUpdateFactory.newLatLngZoom(MapPoint(leftAt[0], leftAt[1]).toLatLng(), leftAt[2]))
        } else {
            mapView.afterLayout { loaded.show(camera) }
        }
    }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(map, drawing.selected, size) {
        val at = drawing.selected?.let(drawing.points::getOrNull)
        if (at != null) {
            // The panel below may have resized the map just now; it follows a moment later.
            delay(RESIZE_MS)
            map?.keepInView(at, size, with(density) { COVERED_TOP.toPx() }, with(density) { FINGER_RADIUS.toPx() })
        }
    }
    val hold = dragged?.let { at -> drawing.selected?.let { it to at } }
    DrawPlan(style, pins, drawing, hold, touched)
    AndroidView(factory = { mapView }, modifier = modifier.onSizeChanged { size = it })
}

/** Keeps the sources of [style] in step with the plan. */
@Composable
private fun DrawPlan(
    style: Style?,
    pins: PlannerPins,
    drawing: PlannerDrawing,
    hold: Pair<Int, MapPoint>?,
    touched: MapPoint?,
) {
    LaunchedEffect(style, drawing.lines, hold?.first) {
        val roads = drawing.lines.filterIndexed { i, line -> line.isRoad && !drawing.touches(i, hold?.first) }
        style?.geoJson(MapSourceIds.ROUTE)?.setGeoJson(roads.map { it.points }.toLines())
    }
    LaunchedEffect(style, drawing, hold) {
        val ready = style ?: return@LaunchedEffect
        ready.geoJson(MapSourceIds.ROUTE_GAPS)?.setGeoJson(drawing.straightLines(hold).toLines())
        pins.show(ready, drawing, hold)
        ready.geoJson(MapSourceIds.MARKER)?.setGeoJson(drawing.position.toPointCollection())
    }
    LaunchedEffect(style, touched) { style?.let { pins.showTouched(it, touched) } }
}

/** Taps, drags of the chosen point, and where the rider leaves the map. */
@SuppressLint("ClickableViewAccessibility") // Drags of the chosen point; every point can also be edited in the list.
@Suppress("LongParameterList") // What the map reads and reports.
private fun MapView.listen(
    map: MapLibreMap,
    radiusPx: Float,
    drawing: () -> PlannerDrawing,
    actions: () -> PlannerMapActions,
    onDrag: (MapPoint?) -> Unit,
    onView: (DoubleArray) -> Unit,
) {
    val drag = PointDrag(
        map = map,
        radiusPx = radiusPx,
        chosen = { drawing().run { selected?.let(points::getOrNull) } },
        onDrag = { at ->
            actions().onDragging(at != null)
            onDrag(at)
        },
        onDrop = { at -> drawing().selected?.let { actions().onMove(it, at, map.meters(at, radiusPx)) } },
        onTap = { at -> actions().onTap(at, map.meters(at, radiusPx)) },
    )
    setOnTouchListener { _, event -> drag.onTouch(event) }
    map.addOnMapClickListener { at ->
        val place = MapPoint(at.latitude, at.longitude)
        actions().onTap(place, map.meters(place, radiusPx))
        true
    }
    map.addOnCameraIdleListener {
        val view = map.cameraPosition
        view.target?.let { onView(doubleArrayOf(it.latitude, it.longitude, view.zoom)) }
    }
}

/** True when line [index] starts or ends at point [point]. */
private fun PlannerDrawing.touches(index: Int, point: Int?): Boolean =
    point != null && (index == point || (index + 1) % points.size == point)

/** Lines that follow no road (yet), and those of the point being dragged ([hold]). */
internal fun PlannerDrawing.straightLines(hold: Pair<Int, MapPoint>?): List<List<MapPoint>> {
    fun place(index: Int) = if (index == hold?.first) hold.second else points[index]
    return lines.indices.filter { !lines[it].isRoad || touches(it, hold?.first) }
        .map { listOf(place(it), place((it + 1) % points.size)) }
}

private fun MapLibreMap.configureForPlanner() {
    uiSettings.apply {
        isRotateGesturesEnabled = false
        isTiltGesturesEnabled = false
        isCompassEnabled = false
        isLogoEnabled = false
        isAttributionEnabled = false
    }
    setMinZoomPreference(OfflineMapZoom.MIN - 1)
    setMaxZoomPreference(OfflineMapZoom.MAX)
}

private fun MapLibreMap.show(camera: PlannerCamera) {
    moveCamera(
        when (camera) {
            is PlannerCamera.Place -> CameraUpdateFactory.newLatLngZoom(camera.at.toLatLng(), START_ZOOM)
            is PlannerCamera.Area -> CameraUpdateFactory.newLatLngBounds(
                LatLngBounds.Builder().include(
                    camera.southWest.toLatLng(),
                ).include(camera.northEast.toLatLng()).build(),
                // Clear of the header above and the button below.
                (width * AREA_SIDE).toInt(),
                (height * AREA_TOP).toInt(),
                (width * AREA_SIDE).toInt(),
                (height * AREA_SIDE).toInt(),
            )
            PlannerCamera.Country -> CameraUpdateFactory.newLatLngZoom(INDONESIA.toLatLng(), COUNTRY_ZOOM)
        },
    )
}

/** Moves the map when [at] lies outside it, or under what covers its top. */
private fun MapLibreMap.keepInView(at: MapPoint, size: IntSize, coveredTopPx: Float, edgePx: Float) {
    val point = projection.toScreenLocation(at.toLatLng())
    val isVisible = point.x in edgePx..size.width - edgePx && point.y in coveredTopPx + edgePx..size.height - edgePx
    if (isVisible) return
    val middle = PointF(point.x, point.y - coveredTopPx / 2)
    animateCamera(CameraUpdateFactory.newLatLng(projection.fromScreenLocation(middle)))
}

/** Length on the ground of [px] on the screen, at [at]. */
private fun MapLibreMap.meters(at: MapPoint, px: Float): Double {
    val screen = projection.toScreenLocation(at.toLatLng())
    val beside = projection.fromScreenLocation(PointF(screen.x + px, screen.y))
    return at.toLatLng().distanceTo(beside)
}

private const val START_ZOOM = 14.0
private const val RESIZE_MS = 150L
private const val AREA_SIDE = 0.12f
private const val AREA_TOP = 0.28f
private const val COUNTRY_ZOOM = 4.0
private val INDONESIA = MapPoint(-2.5, 118.0)

/** The title and one line of text lie over the map. */
private val COVERED_TOP = 116.dp

/** Half a fingertip. */
private val FINGER_RADIUS = 24.dp
private val PROGRESS_INSET = 12.dp
