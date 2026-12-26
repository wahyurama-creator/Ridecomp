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
            delay(watch.settleMs)
            mapView.report(map, watch.onShown(names))
        }
    }
}

/**
 * Until cancelled. MapLibre reports every finished picture to the main thread anyway; listening adds only the call.
 * Its fps listener would post an extra task for each picture.
 */
private suspend fun MapView.report(map: MapLibreMap, listener: MapMotionListener): Nothing {
    val started = MapLibreMap.OnCameraMoveStartedListener { listener.onMoveStarted() }
    val idle = MapLibreMap.OnCameraIdleListener { listener.onMoveEnded() }
    val frame = MapView.OnDidFinishRenderingFrameListener { _, _, _ -> listener.onFrame(System.nanoTime()) }
    map.addOnCameraMoveStartedListener(started)
    map.addOnCameraIdleListener(idle)
    addOnDidFinishRenderingFrameListener(frame)
    try {
        awaitCancellation()
    } finally {
        // Plain lists, so this is also safe after the MapView was destroyed.
        removeOnDidFinishRenderingFrameListener(frame)
        map.removeOnCameraIdleListener(idle)
        map.removeOnCameraMoveStartedListener(started)
        listener.onMoveEnded()
        listener.onHidden()
    }
}
