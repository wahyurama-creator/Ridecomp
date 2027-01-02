package com.ridecomp.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ridecomp.ui.R
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** A position on the map (kept free of :core types, ARCH-02). */
@Immutable
data class MapPoint(val latDeg: Double, val lonDeg: Double)

/** Zooms of the offline map (T3.5). */
object OfflineMapZoom {
    /** Street level while following the rider. */
    const val FOLLOW = 15.5

    const val MIN = 5.0
    const val MAX = 17.0
}

/**
 * Vector map (T3.3–T3.5, D-90; 13-UI-SCREENS #7, #12): OpenFreeMap tiles over the internet when
 * [isOnline], else the tiles cached by earlier online maps when [isCached] (T11.11) and PMTiles regions from
 * internal storage; route in accent, ridden part in track blue, position dot, north-up (no rotation).
 * MapLibre may use the network only while [isOnline]. The MapView
 * follows the screen lifecycle and is destroyed with the composable (09 §1).
 */
@Composable
fun RouteMap(
    isOnline: Boolean,
    regionPaths: ImmutableList<String>,
    route: ImmutableList<MapPoint>,
    description: String,
    modifier: Modifier = Modifier,
    ridden: ImmutableList<MapPoint> = persistentListOf(),
    position: MapPoint? = null,
    isFollowing: Boolean = false,
    onUserMoved: () -> Unit = {},
    /** A green dot, e.g. the start to ride back to (T7.2). */
    marker: MapPoint? = null,
    /** The ride being raced: a blue ghost (T29.1b). */
    ghost: MapPoint? = null,
    /** Over roads back to [route], dashed, with a dot where it ends (T27.0). */
    wayBack: ImmutableList<MapPoint> = persistentListOf(),
    isCached: Boolean = false,
    /** Lines of [route] drawn without GPS (index i = point i to i + 1), dashed (D-149). */
    gaps: ImmutableList<Int> = persistentListOf(),
    /**
     * Drags on the map pan the map and are not taken by a parent pager or list (the ride screen's pages).
     */
    isDragExclusive: Boolean = false,
    /**
     * Off where the map only shows the route and a button opens it full screen. A map that is given the touch uses
     * up every small move, and the page under it never starts to scroll (T31.7).
     */
    isTouchable: Boolean = true,
) {
    // MapLibre is prepared off the main thread first (T11.2a); meanwhile an empty box of the same size.
    // The whole map then replaces the box in one composition: a MapView added later into an existing box
    // never started rendering on a cold start (RMX3830).
    val context = LocalContext.current
    val cacheLimitBytes = LocalMapCacheLimitBytes.current
    val ready = rememberPreparedMap()
    // MapLibre is ready once the options are: the tile cache limit from Settings (T11.11).
    LaunchedEffect(ready != null, cacheLimitBytes) {
        if (ready != null && cacheLimitBytes != null) MapTileCache.applyLimit(context, cacheLimitBytes)
    }
    if (ready == null) {
        Box(modifier = modifier.semantics { contentDescription = description })
        return
    }
    PreparedRouteMap(
        prepared = ready,
        isOnline = isOnline,
        isCached = isCached,
        regionPaths = regionPaths,
        route = route,
        description = description,
        modifier = modifier,
        ridden = ridden,
        position = position,
        isFollowing = isFollowing,
        onUserMoved = onUserMoved,
        marker = marker,
        ghost = ghost,
        wayBack = wayBack,
        gaps = gaps,
        isDragExclusive = isDragExclusive,
        isTouchable = isTouchable,
    )
}

@Composable
@Suppress("LongParameterList") // The inputs of RouteMap plus the prepared options.
private fun PreparedRouteMap(
    prepared: PreparedMap,
    isOnline: Boolean,
    isCached: Boolean,
    regionPaths: ImmutableList<String>,
    route: ImmutableList<MapPoint>,
    description: String,
    modifier: Modifier = Modifier,
    ridden: ImmutableList<MapPoint> = persistentListOf(),
    position: MapPoint? = null,
    isFollowing: Boolean = false,
    onUserMoved: () -> Unit = {},
    /** A green dot, e.g. the start to ride back to (T7.2). */
    marker: MapPoint? = null,
    /** The ride being raced: a blue ghost (T29.1b). */
    ghost: MapPoint? = null,
    /** Over roads back to [route], dashed, with a dot where it ends (T27.0). */
    wayBack: ImmutableList<MapPoint> = persistentListOf(),
    gaps: ImmutableList<Int> = persistentListOf(),
    isDragExclusive: Boolean = false,
    isTouchable: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val colors = RideCompTheme.colors
    val density = LocalDensity.current
    val io = LocalMapIoContext.current
    val labels = prepared.labels
    val styleJson = remember(isOnline, isCached, regionPaths, colors, labels) {
        OfflineMapStyle.json(isOnline, isCached, regionPaths, colors, labels = labels)
    }
    val currentOnUserMoved by rememberUpdatedState(onUserMoved)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val lastFit = remember { LastFit() }
    val mapView = remember {
        object : MapView(context, prepared.options) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean =
                isTouchable && super.dispatchTouchEvent(event)
        }.apply {
            onCreate(null)
            if (isDragExclusive) keepDragsFromParent()
        }
    }
    DisposableEffect(lifecycle, mapView) {
        val observer = mapView.lifecycleObserver()
        lifecycle.addObserver(observer)
        mapView.getMapAsync { loaded ->
            loaded.configureForRide { currentOnUserMoved() }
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
        // Offline: cached tiles and regions are local, so no tile or telemetry request leaves the phone.
        MapLibre.setConnected(isOnline)
        style = null
        val builder = mapStyle(styleJson, labels, colors.map, density, io)
        ghostIcon(context, colors.bg)?.let { builder.withImage(MapImageIds.GHOST, it) }
        loaded.setStyle(builder) { style = it }
    }
    WatchMapMotion(mapView, map, style, labels?.level)
    LaunchedEffect(style, route, gaps) {
        val ready = style ?: return@LaunchedEffect
        val parts = route.splitAtGaps(gaps)
        ready.geoJson(MapSourceIds.ROUTE)?.setGeoJson(parts.withFix.toLines())
        ready.geoJson(MapSourceIds.ROUTE_GAPS)?.setGeoJson(parts.guessed.toLines())
        // Bounds need the view's size: in a lazy list the style can load before the first layout (T11.2).
        val isNew = lastFit.isNew(route to gaps)
        // Without a position there is nothing to follow yet: the route, not the empty start of the map (T10.25).
        if (isNew && (!isFollowing || position == null)) {
            map?.let { loaded -> mapView.afterLayout { loaded.fitTo(route) } }
        }
    }
    LaunchedEffect(style, ridden) { style?.geoJson(MapSourceIds.RIDDEN)?.setGeoJson(ridden.toLine()) }
    LaunchedEffect(style, marker) { style?.geoJson(MapSourceIds.MARKER)?.setGeoJson(marker.toPointCollection()) }
    LaunchedEffect(style, ghost) { style?.geoJson(MapSourceIds.GHOST)?.setGeoJson(ghost.toPointCollection()) }
    LaunchedEffect(style, wayBack) { style?.geoJson(MapSourceIds.WAY_BACK)?.setGeoJson(wayBack.toWayBack()) }
    LaunchedEffect(style, position, isFollowing) {
        val ready = style ?: return@LaunchedEffect
        ready.geoJson(MapSourceIds.POSITION)?.setGeoJson(position.toPointCollection())
        if (isFollowing && position != null) {
            // Jump, not animate: the camera moves once a second while riding (02-DESIGN §6).
            map?.moveCamera(CameraUpdateFactory.newLatLngZoom(position.toLatLng(), OfflineMapZoom.FOLLOW))
        }
    }
    Box(modifier = modifier.semantics { contentDescription = description }) {
        AndroidView(factory = { mapView }, modifier = Modifier.matchParentSize())
        MapCredits(
            MapSource(isOnline, isCached),
            hasRegions = regionPaths.isNotEmpty(),
            labels,
            Modifier.align(Alignment.BottomStart),
        )
    }
}

private fun ghostIcon(context: Context, color: Color): Drawable? =
    context.getDrawable(R.drawable.ic_ghost)?.mutate()?.apply { setTint(color.toArgb()) }

/** Forwards the screen lifecycle to the MapView (09 §1). */
internal fun MapView.lifecycleObserver() = LifecycleEventObserver { _, event ->
    when (event) {
        Lifecycle.Event.ON_START -> onStart()
        Lifecycle.Event.ON_RESUME -> onResume()
        Lifecycle.Event.ON_PAUSE -> onPause()
        Lifecycle.Event.ON_STOP -> onStop()
        else -> Unit
    }
}

/** Brings the MapView down from [state] and destroys it (leaving the composition). */
internal fun MapView.release(state: Lifecycle.State) {
    if (state.isAtLeast(Lifecycle.State.RESUMED)) onPause()
    if (state.isAtLeast(Lifecycle.State.STARTED)) onStop()
    onDestroy()
}

/**
 * From the first touch the parent may not take the gesture over: in a pager, Compose honours this and the
 * drag pans the map instead of turning the page. The map still handles the touch itself.
 */
@SuppressLint("ClickableViewAccessibility") // Not a click: only claims the drag; the map's own handling runs.
private fun View.keepDragsFromParent() {
    setOnTouchListener { view, event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN) view.parent?.requestDisallowInterceptTouchEvent(true)
        false
    }
}

/** North-up, no tilt, our own attribution; a user pan reports [onUserMoved] (stops following). */
private fun MapLibreMap.configureForRide(onUserMoved: () -> Unit) {
    uiSettings.apply {
        isRotateGesturesEnabled = false
        isTiltGesturesEnabled = false
        isCompassEnabled = false
        isLogoEnabled = false
        isAttributionEnabled = false
    }
    setMinZoomPreference(OfflineMapZoom.MIN)
    setMaxZoomPreference(OfflineMapZoom.MAX)
    addOnCameraMoveStartedListener { reason ->
        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) onUserMoved()
    }
}

internal fun Style.geoJson(id: String): GeoJsonSource? = getSource(id) as? GeoJsonSource

internal fun MapPoint.toPoint(): Point = Point.fromLngLat(lonDeg, latDeg)

internal fun MapPoint.toLatLng(): LatLng = LatLng(latDeg, lonDeg)

internal fun MapPoint?.toPointCollection(): FeatureCollection =
    this?.let { FeatureCollection.fromFeature(Feature.fromGeometry(it.toPoint())) }
        ?: FeatureCollection.fromFeatures(emptyList())

private fun List<MapPoint>.toLine(): FeatureCollection = if (size < 2) {
    FeatureCollection.fromFeatures(emptyList())
} else {
    FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(map { it.toPoint() })))
}

/** The line and the point where it ends. */
private fun List<MapPoint>.toWayBack(): FeatureCollection = FeatureCollection.fromFeatures(
    toLine().features().orEmpty() + lastOrNull().toPointCollection().features().orEmpty(),
)

internal fun List<List<MapPoint>>.toLines(): FeatureCollection = FeatureCollection.fromFeatures(
    filter { it.size >= 2 }.map { part -> Feature.fromGeometry(LineString.fromLngLats(part.map { it.toPoint() })) },
)

/** Runs [action] now when the view has a size, else once after its first layout. */
internal fun View.afterLayout(action: () -> Unit) {
    if (width > 0 && height > 0) {
        action()
        return
    }
    addOnLayoutChangeListener(
        object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                view: View,
                left: Int,
                top: Int,
                right: Int,
                bottom: Int,
                oldLeft: Int,
                oldTop: Int,
                oldRight: Int,
                oldBottom: Int,
            ) {
                view.removeOnLayoutChangeListener(this)
                action()
            }
        },
    )
}

private fun MapLibreMap.fitTo(route: List<MapPoint>) {
    val shown = if (route.size < 2) INDONESIA_CORNERS else route
    val bounds = LatLngBounds.Builder().includes(shown.map { it.toLatLng() }).build()
    moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, ROUTE_PADDING_PX))
}

private const val ROUTE_PADDING_PX = 48
