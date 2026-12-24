package com.ridecomp.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.sin
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Units and spoken summary of a [RideChart]: units are shown once, at the axes. */
@Immutable
data class RideChartLabels(
    /** Unit of the vertical axis, printed above it ("m", "bpm"). */
    val yUnit: String,
    /** Unit of the distance axis ("km", "mi"), printed after each distance label. */
    val xUnit: String,
    /** Spoken summary for accessibility ("Heart rate, average 141 bpm, max 171 bpm"). */
    val description: String,
)

/** A coloured strip behind the line of a [RideChart]: values from [from] up to the next band's, e.g. a zone. */
@Immutable
data class ChartBand(val from: Double, val label: String, val color: Color)

/**
 * A value over the ride's distance (T11.1, T27.5): a line around its data with **round axis numbers** (1-2-5
 * steps, [ChartScale]), light grid lines, the units at the axes, and touch or slide to read a value. [isFilled]
 * draws it as a hill (elevation); with [bands] the axis shows their bounds, up to [top] (heart-rate zones). Gaps
 * (null) are drawn as breaks, never as zero.
 *
 * Canvas only, no chart library; callers pass reduced data (≤ 300 points, `LoadRideChartUseCase`). Colours
 * come from the theme tokens, so the same chart works in the dark and the light theme.
 */
@Composable
@Suppress("LongParameterList") // Data, labels, two formatters and the optional layers of one chart.
fun RideChart(
    values: ImmutableList<ChartValue>,
    labels: RideChartLabels,
    formatX: (Double) -> String,
    formatY: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = RideCompTheme.colors.accent,
    isFilled: Boolean = false,
    bands: ImmutableList<ChartBand> = persistentListOf(),
    top: Double? = null,
) {
    val colors = RideCompTheme.colors
    val locale: Locale = LocalConfiguration.current.locales[0]
    val labelStyle = RideCompTheme.typography.navLabel.copy(color = colors.textSecondary)
    val measurer = rememberTextMeasurer()
    val chart = remember(values, bands, top, locale) { values.layoutOf(bands, top, locale) }
    var inspected by remember(values) { mutableStateOf<ChartValue?>(null) }
    val bubble = remember(inspected, bands, labelStyle) {
        inspected?.let { point ->
            measurer.measure("${formatX(point.x)} · ${point.y?.let(formatY) ?: NO_VALUE}", labelStyle)
        }
    }

    if (chart == null) return
    val gapPx = with(LocalDensity.current) { RideCompDimens.chartLabelGap.toPx() }
    val yLayouts = remember(chart, labelStyle) { chart.yTicks.map { measurer.measure(it.second, labelStyle) } }
    val unitLayout = remember(labels.yUnit, labelStyle) { measurer.measure(labels.yUnit, labelStyle) }
    val xLayouts = remember(chart, labels.xUnit, labelStyle) {
        chart.xTicks.indices.map { measurer.measure(chart.xLabel(it, labels.xUnit), labelStyle) }
    }
    val bandLayouts = remember(bands, labelStyle) { bands.map { measurer.measure(it.label, labelStyle) } }
    val leftPx = maxOf(yLayouts.maxOfOrNull { it.size.width } ?: 0, unitLayout.size.width) + gapPx
    val rightPx = bandLayouts.maxOfOrNull { it.size.width + gapPx } ?: 0f
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(RideCompDimens.chartHeightLarge)
            .semantics { contentDescription = labels.description }
            .chartTouch { x, width ->
                val fraction = ((x - leftPx) / (width - leftPx - rightPx)).toDouble().coerceIn(0.0, 1.0)
                inspected = values.nearest(chart, fraction)
            },
    ) {
        val textHeight = unitLayout.size.height.toFloat()
        val plot = Plot(
            left = leftPx,
            top = textHeight + gapPx,
            right = size.width - rightPx,
            bottom = size.height - textHeight - gapPx,
        )
        drawText(unitLayout)
        // Clearer than a divider, which almost disappears on the dark theme.
        val gridColor = colors.textTertiary.copy(alpha = GRID_ALPHA)
        drawBands(plot, chart, bands, bandLayouts, colors.textPrimary)
        drawGrid(plot, chart, yLayouts, gridColor)
        drawXLabels(plot, chart, xLayouts, gapPx, gridColor)
        drawValues(values, plot, chart, color, isFilled)
        inspected?.let { drawMarker(it, plot, chart, color, colors.textPrimary) }
        bubble?.let {
            drawBubble(it, plot.x(inspected?.x ?: 0.0, chart.minX, chart.width), colors.textPrimary, colors.bg)
        }
    }
}

/** Everything a chart needs to draw, computed once per data change (not per frame). */
@Immutable
private class ChartLayout(
    val minX: Double,
    val width: Double,
    val range: ClosedFloatingPointRange<Double>,
    /** Lines across the plot with their numbers. */
    val yTicks: List<Pair<Double, String>>,
    val xTicks: List<Double>,
    /** Tick numbers of the distance axis, without the unit. */
    private val xNumbers: List<String>,
) {
    fun xLabel(index: Int, unit: String): String = "${xNumbers[index]} $unit"
}

private fun List<ChartValue>.layoutOf(bands: List<ChartBand>, top: Double?, locale: Locale): ChartLayout? {
    val data = yRange()
    val minX = firstOrNull()?.x ?: 0.0
    val width = (lastOrNull()?.x ?: 0.0) - minX
    if (data == null || size < 2 || width <= 0) return null
    val axis = ChartScale.yAxis(data.start, data.endInclusive, ChartYScale.DATA_RANGE)
    val range = if (bands.size < 2) axis.min..axis.max else bandRange(data, bands, top)
    val bounds = bands.map { it.from } + listOfNotNull(top)
    val yTicks = if (bands.size < 2) axis.ticks else bounds.filter { it > range.start && it <= range.endInclusive }
    val xTicks = ChartScale.xTicks(minX, minX + width)
    val xDecimals = ChartScale.decimalsFor(if (xTicks.size >= 2) xTicks[1] - xTicks[0] else width)
    return ChartLayout(
        minX = minX,
        width = width,
        range = range,
        yTicks = yTicks.map { it to format(it, if (bands.size < 2) axis.decimals else 0, locale) },
        xTicks = xTicks,
        xNumbers = xTicks.map { format(it, xDecimals, locale) },
    )
}

/** All bands in view: the lowest one as high as the next, unless the data goes further down. */
private fun bandRange(
    data: ClosedFloatingPointRange<Double>,
    bands: List<ChartBand>,
    top: Double?,
): ClosedFloatingPointRange<Double> {
    val second = bands[1].from
    val third = bands.getOrNull(2)?.from ?: data.endInclusive
    return minOf(data.start, second - (third - second))..maxOf(data.endInclusive, top ?: bands.last().from)
}

private fun List<ChartValue>.yRange(): ClosedFloatingPointRange<Double>? {
    val ys = mapNotNull { it.y }.filter { it.isFinite() }
    return if (ys.isEmpty()) null else ys.min()..ys.max()
}

/** The drawing area inside the axis labels. */
private data class Plot(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun x(value: Double, minX: Double, rangeX: Double): Float = left + ((value - minX) / rangeX * width).toFloat()

    fun y(value: Double, range: ClosedFloatingPointRange<Double>): Float {
        val span = (range.endInclusive - range.start).takeIf { it > 0 } ?: 1.0
        return bottom - ((value - range.start) / span * height).toFloat()
    }
}

/** Horizontal grid lines at the round ticks, their numbers on the left. */
private fun DrawScope.drawGrid(plot: Plot, chart: ChartLayout, labels: List<TextLayoutResult>, lineColor: Color) {
    chart.yTicks.forEachIndexed { index, (tick, _) ->
        val y = plot.y(tick, chart.range)
        drawLine(lineColor, Offset(plot.left, y), Offset(plot.right, y), strokeWidth = RideCompDimens.borderThin.toPx())
        val label = labels[index]
        drawText(label, topLeft = Offset(0f, y - label.size.height / 2f))
    }
}

/** The bands across the plot, their names on the right. */
private fun DrawScope.drawBands(
    plot: Plot,
    chart: ChartLayout,
    bands: List<ChartBand>,
    labels: List<TextLayoutResult>,
    textColor: Color,
) {
    bands.forEachIndexed { index, band ->
        val low = plot.y(band.from.coerceIn(chart.range), chart.range)
        val high = plot.y(
            (bands.getOrNull(index + 1)?.from ?: chart.range.endInclusive).coerceIn(chart.range),
            chart.range,
        )
        drawRect(
            band.color.copy(alpha = BAND_ALPHA),
            Offset(plot.left, high),
            Size(plot.width, low - high),
        )
        val label = labels[index]
        drawText(label, textColor, Offset(size.width - label.size.width, (low + high - label.size.height) / 2))
    }
}

/** Round distance labels ("2 km · 4 km …") with a thin vertical grid line at each. */
private fun DrawScope.drawXLabels(
    plot: Plot,
    chart: ChartLayout,
    labels: List<TextLayoutResult>,
    gap: Float,
    lineColor: Color,
) {
    // Narrow charts name every second (third...) line; the last label, moved inside, may still not fit.
    val (first, second) = chart.xTicks.firstOrNull() to chart.xTicks.getOrNull(1)
    val share = if (first == null || second == null) 1.0 else (second - first) / chart.width
    val widest = labels.maxOfOrNull { it.size.width } ?: 0
    val every = ceil((widest + gap) / (share * plot.width)).toInt().coerceAtLeast(1)
    var free = plot.left
    chart.xTicks.forEachIndexed { index, tick ->
        val center = plot.x(tick, chart.minX, chart.width)
        if (center > plot.right + 1f) return@forEachIndexed
        drawLine(
            lineColor,
            Offset(center, plot.top),
            Offset(center, plot.bottom),
            strokeWidth = RideCompDimens.borderThin.toPx(),
        )
        val label = labels[index]
        // Keep the last label inside the chart.
        val left = (center - label.size.width / 2f).coerceIn(plot.left, plot.right - label.size.width)
        if ((index + 1) % every != 0 || left < free) return@forEachIndexed
        drawText(label, topLeft = Offset(left, plot.bottom + gap))
        free = left + label.size.width + gap
    }
}

/** The line for each run of values (gaps break it), over a filled area when [isFilled]. */
private fun DrawScope.drawValues(
    values: List<ChartValue>,
    plot: Plot,
    chart: ChartLayout,
    color: Color,
    isFilled: Boolean,
) {
    val outline = Path()
    val area = Path()
    var runStartX: Float? = null
    var lastX = 0f
    fun closeRun() {
        runStartX?.let { startX ->
            area.lineTo(lastX, plot.bottom)
            area.lineTo(startX, plot.bottom)
            area.close()
        }
        runStartX = null
    }
    values.forEach { point ->
        val y = point.y?.takeIf { it.isFinite() }
        if (y == null) {
            closeRun()
        } else {
            val x = plot.x(point.x, chart.minX, chart.width)
            val py = plot.y(y, chart.range)
            if (runStartX == null) {
                outline.moveTo(x, py)
                area.moveTo(x, py)
                runStartX = x
            } else {
                outline.lineTo(x, py)
                area.lineTo(x, py)
            }
            lastX = x
        }
    }
    closeRun()
    if (isFilled) drawPath(area, color = color.copy(alpha = FILL_ALPHA))
    drawPath(outline, color = color, style = Stroke(width = RideCompDimens.chartStroke.toPx()))
}

private fun DrawScope.drawMarker(point: ChartValue, plot: Plot, chart: ChartLayout, color: Color, lineColor: Color) {
    val x = plot.x(point.x, chart.minX, chart.width)
    drawLine(lineColor, Offset(x, plot.top), Offset(x, plot.bottom), strokeWidth = RideCompDimens.borderThin.toPx())
    point.y?.let { y ->
        drawCircle(color, RideCompDimens.markerDotRadius.toPx(), Offset(x, plot.y(y, chart.range)))
    }
}

/** The point closest to [fraction] of the x range (values are sorted by x). */
private fun List<ChartValue>.nearest(chart: ChartLayout, fraction: Double): ChartValue? {
    if (isEmpty()) return null
    val target = chart.minX + chart.width * fraction
    val index = binarySearch { it.x.compareTo(target) }.let { if (it >= 0) it else (-it - 1).coerceAtMost(lastIndex) }
    val before = (index - 1).coerceAtLeast(0)
    return if (target - this[before].x < this[index].x - target) this[before] else this[index]
}

private fun format(value: Double, decimals: Int, locale: Locale): String =
    String.format(locale, "%.${decimals}f", value)

internal const val GRID_ALPHA = 0.25f
private const val FILL_ALPHA = 0.28f
private const val BAND_ALPHA = 0.2f
private const val NO_VALUE = "--"

@ThemePreviews
@Composable
private fun RideChartPreview() {
    val zones = RideCompTheme.colors.zones
    RideCompPreview {
        RideChart(
            values = (0..120).map { ChartValue(it * 0.09, 140.0 + 25 * sin(it * 0.12)) }.toImmutableList(),
            labels = RideChartLabels(yUnit = "bpm", xUnit = "km", description = "Heart rate"),
            formatX = { String.format(Locale.ROOT, "%.1f km", it) },
            formatY = { String.format(Locale.ROOT, "%.0f bpm", it) },
            color = RideCompTheme.colors.textPrimary,
            bands = listOf(0.0, 111.0, 130.0, 148.0, 167.0)
                .mapIndexed { index, from -> ChartBand(from, "Z${index + 1}", zones[index]) }
                .toImmutableList(),
            top = 185.0,
        )
    }
}
