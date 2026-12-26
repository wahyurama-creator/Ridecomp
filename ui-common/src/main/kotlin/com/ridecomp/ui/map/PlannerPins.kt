package com.ridecomp.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ridecomp.ui.theme.RideCompColors
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection

/** The numbered points of the planner (T31.3), as pictures: always drawn, also on maps without text. */
internal class PlannerPins(private val colors: RideCompColors, private val density: Density) {
    fun addTo(style: Style.Builder): Style.Builder = style
        .withSource(GeoJsonSource(TOUCHED_SOURCE))
        .withSource(GeoJsonSource(SOURCE))
        .withLayer(
            SymbolLayer(LAYER, SOURCE).withProperties(
                PropertyFactory.iconImage(Expression.get(KEY_ICON)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                // The chosen point and the start lie on top.
                PropertyFactory.symbolSortKey(Expression.get(KEY_ORDER)),
            ),
        )
        .withLayer(
            CircleLayer(TOUCHED_SOURCE, TOUCHED_SOURCE).withProperties(
                PropertyFactory.circleColor(colors.accent.toArgb()),
                PropertyFactory.circleRadius(TOUCHED_RADIUS_DP),
                PropertyFactory.circleStrokeColor(colors.textPrimary.toArgb()),
                PropertyFactory.circleStrokeWidth(PIN_EDGE.value),
            ),
        )

    /** The place touched in the climb chart (T31.4). */
    fun showTouched(style: Style, at: MapPoint?) {
        style.geoJson(TOUCHED_SOURCE)?.setGeoJson(at.toPointCollection())
    }

    fun show(style: Style, drawing: PlannerDrawing, hold: Pair<Int, MapPoint>?) {
        val features = drawing.points.mapIndexed { i, point ->
            val isChosen = i == drawing.selected
            val order = if (isChosen) drawing.points.size + 1 else drawing.points.size - i
            feature(style, if (i == hold?.first) hold.second else point, "${i + 1}", isFirst = i == 0, isChosen, order)
        }
        val candidate = drawing.candidate
            ?.let { feature(style, it, PLUS, isFirst = true, isChosen = true, drawing.points.size + 1) }
        style.geoJson(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(features + listOfNotNull(candidate)))
    }

    @Suppress("LongParameterList") // One point and how it looks.
    private fun feature(
        style: Style,
        at: MapPoint,
        text: String,
        isFirst: Boolean,
        isChosen: Boolean,
        order: Int,
    ): Feature {
        val icon = "pin_${text}_${isFirst}_$isChosen"
        if (style.getImage(icon) == null) style.addImage(icon, picture(text, isFirst, isChosen))
        return Feature.fromGeometry(at.toPoint()).apply {
            addStringProperty(KEY_ICON, icon)
            addNumberProperty(KEY_ORDER, order)
        }
    }

    private fun picture(text: String, isFirst: Boolean, isChosen: Boolean): Bitmap = with(density) {
        val radius = PIN_RADIUS.toPx()
        val edge = PIN_EDGE.toPx()
        val ring = RING_RADIUS.toPx()
        val middle = (if (isChosen) ring else radius) + edge
        ImageBitmap((middle * 2).toInt(), (middle * 2).toInt()).asAndroidBitmap().also { bitmap ->
            val canvas = Canvas(bitmap)
            fun circle(size: Float, color: Color) = canvas.drawCircle(
                middle,
                middle,
                size,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color.toArgb()
                },
            )
            if (isChosen) {
                circle(ring + edge / 2, colors.textPrimary)
                circle(ring - edge / 2, colors.bg.copy(alpha = RING_ALPHA))
            }
            circle(radius + edge / 2, colors.bg)
            circle(radius - edge / 2, if (isFirst) colors.accent else colors.textPrimary)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = (if (isFirst) colors.onAccent else colors.bg).toArgb()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                textSize = (if (text.length > 2) SMALL_TEXT else TEXT).toPx()
            }
            canvas.drawText(text, middle, middle - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    private companion object {
        const val SOURCE = "planner_points"
        const val LAYER = "planner_points"
        const val TOUCHED_SOURCE = "planner_touched"
        const val TOUCHED_RADIUS_DP = 9f
        const val KEY_ICON = "icon"
        const val KEY_ORDER = "order"
        const val PLUS = "+"
        const val RING_ALPHA = 0.6f
        val PIN_RADIUS = 14.dp
        val PIN_EDGE = 3.dp
        val RING_RADIUS = 25.dp
        val TEXT = 15.dp
        val SMALL_TEXT = 12.dp
    }
}
