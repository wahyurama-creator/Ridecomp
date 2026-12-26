package com.ridecomp.ui.map

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ridecomp.ui.theme.PlaceIconColors
import kotlin.math.roundToInt

/** The round pictures of places on the map (T27.7): a white line drawing on the color of its kind. */
internal object MapLabelIcons {
    const val ID_PREFIX = "place_"
    const val SIZE_DP = 22

    /** Kind of place to its drawing on a 24 × 24 grid. */
    val SHAPES: Map<String, String> = mapOf(
        "bike" to "M5 12a4 4 0 1 0 .1 0zM19 12a4 4 0 1 0 .1 0zM5 16l4-7h6.5l3.5 7M15.5 9l-1-3.5h3",
        "repair" to "M16 5.1a4 4 0 1 0 2.9 2.9l-2.4 1.2-1.7-1.7zM12 12l-7 7",
        "shop" to "M5 9h14l-1 11H6zM9 9V7a3 3 0 0 1 6 0v2",
        "worship_muslim" to "M5 20v-6a7 7 0 0 1 14 0v6zM12 7V3",
        "worship_christian" to "M12 3v18M7 9h10",
        "worship_other" to "M3 11l9-7 9 7zM6 11v9h12v-9",
        "fuel" to "M6 20V5h8v15zM14 10h3v7a1.5 1.5 0 0 0 3 0V9l-3-3",
        "health" to "M12 5v14M5 12h14",
        "car_repair" to "M4 16v-4l2-5h12l2 5v4zM4 12h16M7 16v2M17 16v2",
        "food" to "M8 4v16M5 4v5a3 3 0 0 0 6 0V4M17 4v16M17 4c-3 2-3 7 0 8",
        "school" to "M3 10l9-5 9 5-9 5zM7 12v5c3 2 7 2 10 0v-5",
        "lodging" to "M4 19V7M4 15h16v4M20 15v-3H9v3",
        "money" to "M4 9l8-5 8 5zM6 10v8M12 10v8M18 10v8M4 20h16",
        "park" to "M12 21v-8M12 3l6 10H6z",
        "other" to "M12 11a1.5 1.5 0 1 0 .1 0z",
    )

    /** Every picture by the name the style asks for. */
    fun draw(colors: PlaceIconColors, density: Density): Map<String, Bitmap> =
        SHAPES.keys.associate { kind -> ID_PREFIX + kind to draw(kind, colors, density) }

    fun draw(kind: String, colors: PlaceIconColors, density: Density): Bitmap =
        picture(SHAPES.getValue(kind), colors.of(kind), colors.line, density)

    private fun picture(shape: String, color: Color, line: Color, density: Density): Bitmap {
        val size = with(density) { SIZE_DP.dp.toPx() }.roundToInt()
        val image = ImageBitmap(size, size)
        val canvas = Canvas(image)
        val middle = size / 2f
        canvas.drawCircle(Offset(middle, middle), middle, Paint().apply { this.color = color })
        val scale = size * SHAPE_SHARE / GRID
        val edge = size * (1 - SHAPE_SHARE) / 2
        canvas.translate(edge, edge)
        canvas.scale(scale, scale)
        canvas.drawPath(
            PathParser().parsePathString(shape).toPath(),
            Paint().apply {
                this.color = line
                style = PaintingStyle.Stroke
                strokeWidth = LINE_WIDTH
                strokeCap = StrokeCap.Round
                strokeJoin = StrokeJoin.Round
            },
        )
        return image.asAndroidBitmap()
    }

    private fun PlaceIconColors.of(kind: String): Color = when (kind) {
        "bike" -> bike
        "repair" -> repair
        "shop" -> shop
        "worship_muslim", "worship_christian", "worship_other" -> worship
        "fuel" -> fuel
        "health" -> health
        "car_repair" -> carRepair
        "food" -> food
        "school" -> school
        "lodging" -> lodging
        "money" -> money
        "park" -> park
        else -> other
    }

    private const val GRID = 24f

    /** How much of the circle the drawing takes, across. */
    private const val SHAPE_SHARE = 0.64f

    /** On the grid. */
    private const val LINE_WIDTH = 2f
}
