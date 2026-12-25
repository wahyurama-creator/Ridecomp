package com.ridecomp.ui.map

import android.graphics.PointF
import android.view.MotionEvent
import kotlin.math.hypot
import org.maplibre.android.maps.MapLibreMap

/**
 * Drags the chosen point of the planner (T31.3). Only that point: panning the map must never move a point by accident.
 * A second finger, or the screen going away, cancels it.
 */
internal class PointDrag(
    private val map: MapLibreMap,
    private val radiusPx: Float,
    private val chosen: () -> MapPoint?,
    private val onDrag: (MapPoint?) -> Unit,
    private val onDrop: (MapPoint) -> Unit,
) {
    /** From the finger to the point, so it does not jump under the finger. */
    private var offset: PointF? = null
    private var start = PointF()
    private var at: MapPoint? = null

    /** True when the touch is the drag's, not the map's. */
    fun onTouch(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) grab(event)
        val held = offset ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> drag(event, held)
            MotionEvent.ACTION_UP -> {
                val dropped = at
                end()
                dropped?.let(onDrop)
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> end()
        }
        return true
    }

    private fun drag(event: MotionEvent, held: PointF) {
        val isFar = hypot(event.x - start.x, event.y - start.y) > radiusPx / SLOP_PART
        if (at == null && !isFar) return
        val place = map.projection.fromScreenLocation(PointF(event.x + held.x, event.y + held.y))
        at = MapPoint(place.latitude, place.longitude).also(onDrag)
    }

    private fun grab(event: MotionEvent) {
        val point = chosen()?.let { map.projection.toScreenLocation(it.toLatLng()) }
        val isOnPoint = point != null && hypot(point.x - event.x, point.y - event.y) <= radiusPx * GRAB_FACTOR
        offset = if (point != null && isOnPoint) PointF(point.x - event.x, point.y - event.y) else null
        start = PointF(event.x, event.y)
        at = null
    }

    private fun end() {
        offset = null
        at = null
        onDrag(null)
    }

    private companion object {
        /** The ring around the chosen point is a little larger than a fingertip. */
        const val GRAB_FACTOR = 1.25f
        const val SLOP_PART = 3
    }
}
