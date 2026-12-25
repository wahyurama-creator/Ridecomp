package com.ridecomp.ui.map

import android.graphics.PointF
import android.view.MotionEvent
import kotlin.math.hypot
import org.maplibre.android.maps.MapLibreMap

/**
 * Drags the chosen point of the planner (T31.3). Only that point: panning the map must never move a point by accident.
 * A second finger, or the screen going away, cancels it; the map then waits for the next touch.
 */
internal class PointDrag(
    private val map: MapLibreMap,
    private val radiusPx: Float,
    private val chosen: () -> MapPoint?,
    private val onDrag: (MapPoint?) -> Unit,
    private val onDrop: (MapPoint) -> Unit,
    private val onTap: (MapPoint) -> Unit,
) {
    /** From the finger to the point, so it does not jump under the finger. */
    private var offset: PointF? = null
    private var isMine = false
    private var start = PointF()
    private var at: MapPoint? = null

    /** True when the touch is the drag's, not the map's. */
    fun onTouch(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) grab(event)
        offset?.let { held ->
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> drag(event, held)
                MotionEvent.ACTION_UP -> {
                    val dropped = at
                    end()
                    // Without a drag it was a tap, perhaps on another point close by.
                    dropped?.let(onDrop) ?: onTap(place(event.x, event.y))
                }
                MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> end()
            }
        }
        // To the end of the touch: the map must not get half of one.
        return isMine
    }

    private fun drag(event: MotionEvent, held: PointF) {
        val isFar = hypot(event.x - start.x, event.y - start.y) > radiusPx / SLOP_PART
        if (at == null && !isFar) return
        at = place(event.x + held.x, event.y + held.y).also(onDrag)
    }

    private fun place(x: Float, y: Float): MapPoint =
        map.projection.fromScreenLocation(PointF(x, y)).let { MapPoint(it.latitude, it.longitude) }

    private fun grab(event: MotionEvent) {
        val point = chosen()?.let { map.projection.toScreenLocation(it.toLatLng()) }
        val isOnPoint = point != null && hypot(point.x - event.x, point.y - event.y) <= radiusPx * GRAB_FACTOR
        offset = if (point != null && isOnPoint) PointF(point.x - event.x, point.y - event.y) else null
        isMine = isOnPoint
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
