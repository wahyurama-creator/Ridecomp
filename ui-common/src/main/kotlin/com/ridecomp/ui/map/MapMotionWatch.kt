package com.ridecomp.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Hears how one open map moves (T27.7). Main thread only; [onFrame] comes with every picture, so it must be cheap. */
interface MapMotionListener {
    fun onMoveStarted()

    fun onFrame(atNanos: Long)

    fun onMoveEnded()

    /** The map left the screen or changes its names; nothing follows. */
    fun onHidden()
}

/** Whoever wants to know how smoothly maps move; provided by the app. */
interface MapMotionWatch {
    /** How long a map loads after it opens or changes its names; [onShown] comes after it. */
    val settleMs: Long

    /** A map with the names of [level] is on screen and has settled. */
    fun onShown(level: MapLabelLevel): MapMotionListener
}

/** Null: nobody listens, and maps are not measured. */
val LocalMapMotionWatch = staticCompositionLocalOf<MapMotionWatch?> { null }

/** Tells [LocalMapMotionWatch] about this map, only while it is on screen with its [style] and names loaded. */
@Composable
internal fun WatchMapMotion(mapView: MapView, map: MapLibreMap?, style: Style?, level: MapLabelLevel?) {
    val watch = LocalMapMotionWatch.current ?: return
    val names = level ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(mapView, map, style, names, watch, lifecycle) {
        if (map == null || style == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            watch.follow(MapViewMotion(mapView, map), names)
        }
    }
}

/** Where the listeners of one map go; a seam, so their release can be tested without a map. */
internal interface MapMotionSource {
    fun add(listener: MapLibreMap.OnCameraMoveStartedListener)

    fun add(listener: MapLibreMap.OnCameraIdleListener)

    fun add(listener: MapView.OnDidFinishRenderingFrameListener)

    fun remove(listener: MapLibreMap.OnCameraMoveStartedListener)

    fun remove(listener: MapLibreMap.OnCameraIdleListener)

    fun remove(listener: MapView.OnDidFinishRenderingFrameListener)
}

/** MapLibre keeps the listeners in plain lists, so removing is also safe after the MapView was destroyed. */
private class MapViewMotion(private val view: MapView, private val map: MapLibreMap) : MapMotionSource {
    override fun add(listener: MapLibreMap.OnCameraMoveStartedListener) = map.addOnCameraMoveStartedListener(listener)

    override fun add(listener: MapLibreMap.OnCameraIdleListener) = map.addOnCameraIdleListener(listener)

    override fun add(listener: MapView.OnDidFinishRenderingFrameListener) =
        view.addOnDidFinishRenderingFrameListener(listener)

    override fun remove(listener: MapLibreMap.OnCameraMoveStartedListener) =
        map.removeOnCameraMoveStartedListener(listener)

    override fun remove(listener: MapLibreMap.OnCameraIdleListener) = map.removeOnCameraIdleListener(listener)

    override fun remove(listener: MapView.OnDidFinishRenderingFrameListener) =
        view.removeOnDidFinishRenderingFrameListener(listener)
}

/**
 * Follows [source] once it has settled, until cancelled. MapLibre reports every finished picture to the main thread
 * anyway; listening adds only the call. Its fps listener would post an extra task for each picture.
 */
internal suspend fun MapMotionWatch.follow(source: MapMotionSource, level: MapLabelLevel): Nothing {
    delay(settleMs)
    val listener = onShown(level)
    val started = MapLibreMap.OnCameraMoveStartedListener { listener.onMoveStarted() }
    val idle = MapLibreMap.OnCameraIdleListener { listener.onMoveEnded() }
    val frame = MapView.OnDidFinishRenderingFrameListener { _, _, _ -> listener.onFrame(System.nanoTime()) }
    source.add(started)
    source.add(idle)
    source.add(frame)
    try {
        awaitCancellation()
    } finally {
        source.remove(frame)
        source.remove(idle)
        source.remove(started)
        listener.onMoveEnded()
        listener.onHidden()
    }
}
