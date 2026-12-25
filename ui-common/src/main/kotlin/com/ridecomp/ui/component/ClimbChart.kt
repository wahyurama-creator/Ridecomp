package com.ridecomp.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompColors
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass
import java.util.Locale
import kotlin.math.sin
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Part of a route in the colour of its grade; the parts are drawn under the line. */
@Immutable
data class ClimbChartSection(val from: Double, val until: Double, val color: Color)

/** A climb, bracketed above the hill; only one [label] is written, that of the biggest climb. */
@Immutable
data class ClimbChartBracket(val from: Double, val until: Double, val label: String? = null)

/** All numbers in the rider's units. */
@Immutable
data class ClimbChartData(
    /** Height by distance; null leaves a gap. */
    val heights: ImmutableList<ChartValue>,
    val sections: ImmutableList<ClimbChartSection>,
    val brackets: ImmutableList<ClimbChartBracket> = persistentListOf(),
    /** Where the numbered points of the route are, from the first. */
    val stops: ImmutableList<Double> = persistentListOf(),
    val xUnit: String,
    /** The axis covers at least this much height, so a flat road does not look like a mountain. */
    val minSpan: Double,
)

/**
 * The hills of a planned route (T31.4): height by distance, coloured by grade, with climbs and numbered points.
 * [onTouch] gets the distance under the finger, null when it is lifted; [touched] is marked.
 */
@Composable
fun ClimbChart(
    data: ClimbChartData,
    description: String,
    touched: Double?,
    onTouch: (Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RideCompTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val measurer = rememberTextMeasurer()
    val labelStyle = RideCompTheme.typography.navLabel.copy(color = colors.textSecondary)
    val (gapPx, stopPx) = with(LocalDensity.current) { RideCompDimens.chartLabelGap.toPx() to STOP_RADIUS.toPx() }
    val texts = remember(data, labelStyle, locale) {
        val axis = data.axis() ?: return@remember null
        val width = data.heights.last().x
        val ticks = ChartScale.xTicks(0.0, width, X_TICKS)
        val decimals = ChartScale.decimalsFor(ticks.firstOrNull() ?: width)
        ClimbChartTexts(
            axis = axis,
            width = width,
            y = axis.ticks.map { it to measurer.measure(format(it, axis.decimals, locale), labelStyle) },
            x = ticks.map { it to measurer.measure("${format(it, decimals, locale)} ${data.xUnit}", labelStyle) },
            climb = data.brackets.firstOrNull { it.label != null }?.let {
                it to measurer.measure(it.label.orEmpty(), labelStyle.copy(color = colors.textPrimary), maxLines = 1)
            },
            stops = data.stops.indices.map {
                measurer.measure("${it + 1}", labelStyle.copy(color = colors.bg))
            },
        )
    } ?: return
    // Room for half a numbered point at both ends.
    val leftPx = texts.y.maxOf { it.second.size.width } + gapPx + stopPx
    val touch by rememberUpdatedState { x: Float?, width: Int ->
        onTouch(x?.let { ((it - leftPx) / (width - stopPx - leftPx)).coerceIn(0f, 1f) * texts.width })
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(climbChartHeight())
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    touch(down.position.x, size.width)
                    try {
                        awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                            ?.let { start ->
                                horizontalDrag(start.id) {
                                    touch(it.position.x, size.width)
                                    it.consume()
                                }
                            }
                    } finally {
                        touch(null, size.width)
                    }
                }
            },
    ) {
        val textHeight = texts.y.first().second.size.height
        val plot = ClimbPlot(
            left = leftPx,
            top = stopPx + if (data.brackets.isEmpty()) 0f else textHeight + BRACKET.toPx() * 2,
            right = size.width - stopPx,
            bottom = size.height - textHeight - gapPx,
            texts = texts,
        )
        drawAxes(plot, texts, gapPx, colors)
        data.sections.forEach { drawPath(plot.area(data.heights.slice(it.from, it.until)), it.color) }
        drawHeights(plot, data.heights, colors.textPrimary)
        data.brackets.forEach { drawBracket(plot, it, colors.textPrimary) }
        if (touched == null) {
            texts.climb?.let { (climb, text) ->
                val middle = plot.x((climb.from + climb.until) / 2) - text.size.width / 2f
                drawText(text, topLeft = Offset(middle.coerceIn(0f, maxOf(0f, size.width - text.size.width)), 0f))
            }
            drawStops(plot, data, texts, colors)
        } else {
            drawTouched(plot, touched, data.heights.heightAt(touched), colors)
        }
    }
}

/** Lower at 320 dp, where the map needs the room. */
@Composable
fun climbChartHeight(): Dp =
    if (RideCompTheme.widthClass == WindowWidthClass.COMPACT) COMPACT_HEIGHT else RideCompDimens.chartHeight

/** Measured once per route, not per frame. */
private class ClimbChartTexts(
    val axis: ChartAxis,
    val width: Double,
    val y: List<Pair<Double, TextLayoutResult>>,
    val x: List<Pair<Double, TextLayoutResult>>,
    val climb: Pair<ClimbChartBracket, TextLayoutResult>?,
    val stops: List<TextLayoutResult>,
)

private class ClimbPlot(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    private val texts: ClimbChartTexts,
) {
    fun x(value: Double): Float = left + (value / texts.width * (right - left)).toFloat()

    fun y(value: Double): Float = bottom - ((value - texts.axis.min) / texts.axis.range * (bottom - top)).toFloat()

    /** From the heights down to the axis. */
    fun area(heights: List<ChartValue>): Path = Path().apply {
        val known = heights.mapNotNull { point -> point.y?.let { x(point.x) to y(it) } }
        if (known.size < 2) return@apply
        moveTo(known.first().first, bottom)
        known.forEach { (x, y) -> lineTo(x, y) }
        // One pixel under the next part, or the seam shows.
        lineTo(known.last().first + 1, known.last().second)
        lineTo(known.last().first + 1, bottom)
        close()
    }
}

/** Round numbers around the heights; null without two known ones. */
internal fun ClimbChartData.axis(): ChartAxis? {
    val known = heights.mapNotNull { it.y }
    if (known.size < 2 || heights.last().x <= 0) return null
    val missing = (minSpan - (known.max() - known.min())).coerceAtLeast(0.0)
    return ChartScale.yAxis(known.min(), known.max() + missing, ChartYScale.DATA_RANGE, Y_TICKS)
}

/** The heights between two distances, both ends worked out, so neighbouring parts meet. */
internal fun List<ChartValue>.slice(from: Double, until: Double): List<ChartValue> =
    listOf(ChartValue(from, heightAt(from))) +
        filter { it.x > from && it.x < until } +
        ChartValue(until, heightAt(until))

/** The height at [x] on the line; null in a gap. */
internal fun List<ChartValue>.heightAt(x: Double): Double? {
    val found = binarySearch { it.x.compareTo(x) }
    if (found >= 0) return this[found].y
    val after = getOrNull(-found - 1)
    val before = getOrNull(-found - 2)
    val low = before?.y
    val high = after?.y
    return if (low == null || high == null) null else low + (high - low) * (x - before.x) / (after.x - before.x)
}

private fun DrawScope.drawAxes(plot: ClimbPlot, texts: ClimbChartTexts, gap: Float, colors: RideCompColors) {
    val line = colors.textTertiary.copy(alpha = GRID_ALPHA)
    texts.y.forEach { (value, text) ->
        val y = plot.y(value)
        drawLine(line, Offset(plot.left, y), Offset(plot.right, y), RideCompDimens.borderThin.toPx())
        drawText(
            text,
            topLeft = Offset(
                plot.left - STOP_RADIUS.toPx() - gap - text.size.width,
                y - text.size.height / 2f,
            ),
        )
    }
    var free = plot.left
    texts.x.forEach { (value, text) ->
        val left = (plot.x(value) - text.size.width / 2f).coerceAtMost(size.width - text.size.width)
        if (left >= free) {
            drawText(text, topLeft = Offset(left, plot.bottom + gap))
            free = left + text.size.width + gap
        }
    }
}

private fun DrawScope.drawHeights(plot: ClimbPlot, heights: List<ChartValue>, color: Color) {
    val path = Path()
    var isDrawing = false
    heights.forEach { point ->
        val height = point.y
        when {
            height == null -> Unit
            isDrawing -> path.lineTo(plot.x(point.x), plot.y(height))
            else -> path.moveTo(plot.x(point.x), plot.y(height))
        }
        isDrawing = height != null
    }
    drawPath(path, color, style = Stroke(RideCompDimens.chartStroke.toPx()))
}

private fun DrawScope.drawBracket(plot: ClimbPlot, bracket: ClimbChartBracket, color: Color) {
    val half = BRACKET.toPx() / 2
    val y = plot.top - STOP_RADIUS.toPx() - half
    val from = plot.x(bracket.from)
    val until = plot.x(bracket.until)
    val stroke = RideCompDimens.borderThin.toPx()
    drawLine(color, Offset(from, y), Offset(until, y), stroke)
    listOf(from, until).forEach { drawLine(color, Offset(it, y - half), Offset(it, y + half), stroke) }
}

/** The numbers of the points; one that would cover the one before it is left out. */
private fun DrawScope.drawStops(
    plot: ClimbPlot,
    data: ClimbChartData,
    texts: ClimbChartTexts,
    colors: RideCompColors,
) {
    val radius = STOP_RADIUS.toPx()
    var free = 0f
    data.stops.forEachIndexed { i, distance ->
        val x = plot.x(distance.coerceIn(0.0, texts.width))
        val height = data.heights.heightAt(distance.coerceIn(0.0, texts.width))
        if (height == null || x < free) return@forEachIndexed
        val center = Offset(x, plot.y(height))
        val text = texts.stops[i]
        drawCircle(colors.bg, radius + RideCompDimens.borderThin.toPx(), center)
        drawCircle(if (i == 0) colors.accent else colors.textPrimary, radius, center)
        drawText(text, topLeft = center - Offset(text.size.width / 2f, text.size.height / 2f))
        free = x + radius * 2
    }
}

private fun DrawScope.drawTouched(plot: ClimbPlot, distance: Double, height: Double?, colors: RideCompColors) {
    val x = plot.x(distance)
    drawLine(colors.textPrimary, Offset(x, plot.top), Offset(x, plot.bottom), RideCompDimens.chartStroke.toPx())
    if (height == null) return
    val radius = RideCompDimens.markerDotRadius.toPx()
    drawCircle(colors.textPrimary, radius + RideCompDimens.chartStroke.toPx(), Offset(x, plot.y(height)))
    drawCircle(colors.accent, radius, Offset(x, plot.y(height)))
}

private fun format(value: Double, decimals: Int, locale: Locale): String =
    String.format(locale, "%.${decimals}f", value)

private const val X_TICKS = 4
private const val Y_TICKS = 3
private val COMPACT_HEIGHT = 108.dp
private val BRACKET = 8.dp
private val STOP_RADIUS = 9.dp

@ThemePreviews
@Composable
private fun ClimbChartPreview() {
    val bands = RideCompTheme.colors.gradeBands
    RideCompPreview {
        ClimbChart(
            data = ClimbChartData(
                heights = (0..60).map { ChartValue(it * 0.05, 230.0 + 20 * sin(it * 0.1)) }.toImmutableList(),
                sections = (0..5).map { ClimbChartSection(it * 0.5, (it + 1) * 0.5, bands[it % bands.size]) }
                    .toImmutableList(),
                brackets = persistentListOf(ClimbChartBracket(0.1, 0.8, "Climb 38 m, average 5%")),
                stops = persistentListOf(0.0, 1.4, 3.0),
                xUnit = "km",
                minSpan = 20.0,
            ),
            description = "Climb chart",
            touched = null,
            onTouch = {},
        )
    }
}
