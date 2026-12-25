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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A column of a [ColumnChart]: [valueLabel] above it, [label] below, [detail] when it is touched. */
@Immutable
data class ChartColumn(
    val value: Double,
    val valueLabel: String,
    val label: String,
    val detail: String,
    val color: Color,
)

/**
 * A few wide columns, each with its value on top: time in zones or ranges (T27.5). [hasHighlight] dims all but the
 * tallest. Values that do not fit side by side (hours, large text) are left out except the tallest one's; a
 * touch shows any of them.
 */
@Composable
fun ColumnChart(
    columns: ImmutableList<ChartColumn>,
    description: String,
    modifier: Modifier = Modifier,
    hasHighlight: Boolean = false,
) {
    val colors = RideCompTheme.colors
    val style = RideCompTheme.typography.navLabel
    val measurer = rememberTextMeasurer()
    val tallest = remember(columns) { columns.indices.maxByOrNull { columns[it].value } ?: 0 }
    val values = remember(columns, style) { columns.map { measurer.measure(it.valueLabel, style) } }
    val labels = remember(columns, style) { columns.map { measurer.measure(it.label, style) } }
    var touched by remember(columns) { mutableStateOf<Int?>(null) }
    val bubble = remember(touched, columns, style) { touched?.let { measurer.measure(columns[it].detail, style) } }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(RideCompDimens.chartHeightLarge)
            .semantics { contentDescription = description }
            .chartTouch { x, width -> touched = (x / width * columns.size).toInt().coerceIn(columns.indices) },
    ) {
        val gap = RideCompDimens.chartLabelGap.toPx()
        val slot = size.width / columns.size
        val top = values.maxOf { it.size.height } + gap
        val bottom = size.height - labels.maxOf { it.size.height } - gap
        val largest = columns[tallest].value.takeIf { it > 0 } ?: 1.0
        val isRoomy = values.all { it.size.width + gap <= slot }
        drawLine(
            colors.textTertiary.copy(alpha = GRID_ALPHA),
            Offset(0f, bottom),
            Offset(size.width, bottom),
            RideCompDimens.borderThin.toPx(),
        )
        columns.forEachIndexed { index, column ->
            val center = (index + HALF) * slot
            val y = bottom - (column.value / largest * (bottom - top)).toFloat()
            val isBright = if (touched != null) index == touched else !hasHighlight || index == tallest
            drawBar(center, slot, y, bottom, column.color.dimmedUnless(isBright))
            if (isRoomy || index == tallest) {
                val color = if (isBright) colors.textPrimary else colors.textSecondary
                drawText(
                    values[index],
                    color,
                    inside(center, values[index].size.width, y - gap / 2, values[index].size.height),
                )
            }
            drawText(
                labels[index],
                colors.textSecondary,
                inside(center, labels[index].size.width, size.height, labels[index].size.height),
            )
        }
        bubble?.let { drawBubble(it, ((touched ?: 0) + HALF) * slot, colors.textPrimary, colors.bg) }
    }
}

/** Texts and numbers of a [SplitChart]. */
@Immutable
data class SplitChartLabels(val yUnit: String, val xUnit: String, val description: String)

/**
 * One bar per [step] kilometers or miles over a round axis (T27.5), the [highlighted] one bright, with the
 * ride's [average] as a dashed line. A null value is a stretch without movement: no bar.
 */
@Composable
@Suppress("LongParameterList") // Data, step, labels, one formatter and the two marks of one chart.
fun SplitChart(
    values: ImmutableList<Double?>,
    step: Double,
    labels: SplitChartLabels,
    /** The bubble of a touched bar. */
    detail: (index: Int) -> String,
    modifier: Modifier = Modifier,
    color: Color = RideCompTheme.colors.accent,
    highlighted: Int? = null,
    average: Double? = null,
) {
    val colors = RideCompTheme.colors
    val style = RideCompTheme.typography.navLabel
    val locale: Locale = LocalConfiguration.current.locales[0]
    val measurer = rememberTextMeasurer()
    val axis = remember(values, average) {
        ChartScale.yAxis(0.0, maxOf(values.maxOf { it ?: 0.0 }, average ?: 0.0), ChartYScale.FROM_ZERO)
    }
    val ticks = remember(axis, style, locale) {
        axis.ticks.map { it to measurer.measure(formatTick(it, axis.decimals, locale), style) }
    }
    val yUnit = remember(labels, style) { measurer.measure(labels.yUnit, style) }
    val xUnit = remember(labels, style) { measurer.measure(labels.xUnit, style) }
    // Bars whose end falls on a round distance carry its number.
    val xLabels = remember(values, step, style, locale) {
        val every = ChartScale.niceStep(values.size * step, ChartScale.X_TICKS)
        ChartScale.xTicks(0.0, values.size * step).map { end ->
            (end / step - HALF).toFloat() to
                measurer.measure(formatTick(end, ChartScale.decimalsFor(every), locale), style)
        }
    }
    var touched by remember(values) { mutableStateOf<Int?>(null) }
    val bubble = remember(touched, values, style) { touched?.let { measurer.measure(detail(it), style) } }
    val gapPx = with(LocalDensity.current) { RideCompDimens.chartLabelGap.toPx() }
    val left = maxOf(ticks.maxOf { it.second.size.width }, yUnit.size.width) + gapPx
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(RideCompDimens.chartHeightLarge)
            .semantics { contentDescription = labels.description }
            .chartTouch { x, width ->
                touched = ((x - left) / (width - left) * values.size).toInt().coerceIn(values.indices)
            },
    ) {
        val top = yUnit.size.height + gapPx
        val bottom = size.height - xUnit.size.height - gapPx
        val slot = (size.width - left) / values.size
        val line = RideCompDimens.borderThin.toPx()
        fun y(value: Double) = bottom - (value / axis.max * (bottom - top)).toFloat()
        drawText(yUnit, colors.textSecondary)
        ticks.forEach { (value, text) ->
            drawLine(
                colors.textTertiary.copy(alpha = GRID_ALPHA),
                Offset(left, y(value)),
                Offset(size.width, y(value)),
                line,
            )
            drawText(text, colors.textSecondary, Offset(0f, y(value) - text.size.height / 2f))
        }
        val bright = touched ?: highlighted
        values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            drawBar(left + (index + HALF) * slot, slot, y(value), bottom, color.dimmedUnless(index == bright))
        }
        val unitLeft = size.width - xUnit.size.width
        drawText(xUnit, colors.textSecondary, Offset(unitLeft, size.height - xUnit.size.height))
        xLabels.forEach { (index, text) ->
            val x = left + (index + HALF) * slot - text.size.width / 2f
            if (x + text.size.width + gapPx <= unitLeft) {
                drawText(text, colors.textSecondary, Offset(x, size.height - text.size.height))
            }
        }
        average?.let {
            val dash = PathEffect.dashPathEffect(floatArrayOf(gapPx, gapPx))
            drawLine(colors.textPrimary, Offset(left, y(it)), Offset(size.width, y(it)), line, pathEffect = dash)
        }
        bubble?.let { drawBubble(it, left + ((touched ?: 0) + HALF) * slot, colors.textPrimary, colors.bg) }
    }
}

private fun Color.dimmedUnless(isBright: Boolean): Color = if (isBright) this else copy(alpha = DIMMED_ALPHA)

/** A bar with a rounded top, a little narrower than its [slot]. */
private fun DrawScope.drawBar(center: Float, slot: Float, top: Float, bottom: Float, color: Color) {
    val half = slot * BAR_SHARE / 2
    val height = maxOf(bottom - top, RideCompDimens.borderThin.toPx())
    val corner = CornerRadius(minOf(RideCompDimens.chartBarRadius.toPx(), half, height))
    val bar = Rect(center - half, bottom - height, center + half, bottom)
    drawPath(Path().apply { addRoundRect(RoundRect(bar, topLeft = corner, topRight = corner)) }, color)
}

/** Top left of a text centered on [center] with its bottom at [bottom], kept inside the chart. */
private fun DrawScope.inside(center: Float, width: Int, bottom: Float, height: Int): Offset =
    Offset((center - width / 2f).coerceIn(0f, (size.width - width).coerceAtLeast(0f)), bottom - height)

private fun formatTick(value: Double, decimals: Int, locale: Locale): String =
    String.format(locale, "%.${decimals}f", value)

private const val DIMMED_ALPHA = 0.5f

/** From the edge of a bar's slot to its middle. */
private const val HALF = 0.5f
private const val BAR_SHARE = 0.84f

@ThemePreviews
@Composable
private fun SplitChartPreview() {
    RideCompPreview {
        SplitChart(
            values = listOf(17.2, 18.1, 21.5, null, 15.2, 22.8, 17.1, 34.7, 28.0).toImmutableList(),
            step = 1.0,
            labels = SplitChartLabels("km/h", "km", "Speed"),
            detail = { "km $it" },
            highlighted = 7,
            average = 20.3,
        )
    }
}

@ThemePreviews
@Composable
private fun ColumnChartPreview() {
    val color = RideCompTheme.colors.ok
    RideCompPreview {
        ColumnChart(
            columns = persistentListOf(
                ChartColumn(260.0, "4:20", "50", "50–59 rpm · 4:20", color),
                ChartColumn(1_340.0, "22:20", "80", "80–89 rpm · 22:20", color),
                ChartColumn(120.0, "2:00", "100+", "100+ rpm · 2:00", color),
            ),
            description = "Cadence",
            hasHighlight = true,
        )
    }
}
