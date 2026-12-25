package com.ridecomp.feature.history.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.ridecomp.core.engine.ghost.DeltaPoint
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/**
 * Time difference along the route against a dashed line of no difference (mockup 9.7). Above the line this ride was
 * ahead; the words at the edge say so, not only the shape. [labels] stand below: start, middle and end of the route.
 */
@Composable
internal fun DeltaChart(
    points: List<DeltaPoint>,
    color: Color,
    texts: DeltaChartTexts,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = RideCompTheme.colors
    val style = RideCompTheme.typography.navLabel.copy(color = colors.textSecondary)
    val range = remember(points) {
        minOf(points.minOf { it.deltaMs }, 0L)..maxOf(points.maxOf { it.deltaMs }, 0L)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.chartLabelGap),
    ) {
        if (range.first < 0) EdgeText(texts.faster, style)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(RideCompDimens.deltaChartHeight)
                .semantics { contentDescription = texts.description },
        ) {
            inset(RideCompDimens.deltaDotRadius.toPx()) { drawDelta(points, range, color, colors.disabled) }
        }
        if (range.last > 0) EdgeText(texts.slower, style)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(text = it, style = style) }
        }
    }
}

/** [description] is read aloud instead of the drawing. */
internal class DeltaChartTexts(val faster: String, val slower: String, val description: String)

@Composable
private fun EdgeText(text: String, style: TextStyle) = Text(text = text, style = style)

private fun DrawScope.drawDelta(points: List<DeltaPoint>, range: LongRange, color: Color, zeroColor: Color) {
    val place = ChartPlace(points.first().alongM, points.last().alongM, range, size)
    val dash = RideCompDimens.chartLabelGap.toPx()
    drawLine(
        color = zeroColor,
        start = Offset(0f, place.y(0)),
        end = Offset(size.width, place.y(0)),
        strokeWidth = RideCompDimens.dividerThickness.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
    )
    val path = Path()
    points.forEachIndexed { index, point ->
        val at = place.of(point)
        if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    drawPath(path, color, style = Stroke(RideCompDimens.chartStroke.toPx()))
    drawCircle(color, RideCompDimens.deltaDotRadius.toPx(), place.of(points.last()))
}

/** Places points in the drawing: ahead (negative) at the top. */
private class ChartPlace(
    private val fromM: Double,
    private val toM: Double,
    private val range: LongRange,
    private val size: Size,
) {
    private val spanMs = (range.last - range.first).coerceAtLeast(1)

    fun y(deltaMs: Long): Float = (deltaMs - range.first).toFloat() / spanMs * size.height

    fun of(point: DeltaPoint) =
        Offset(((point.alongM - fromM) / (toM - fromM) * size.width).toFloat(), y(point.deltaMs))
}

@ThemePreviews
@Composable
private fun DeltaChartPreview() {
    RideCompPreview {
        DeltaChart(
            points = listOf(0L, -4_000L, -9_000L, 3_000L, 21_000L).mapIndexed { i, ms -> DeltaPoint(i * 1_000.0, ms) },
            color = RideCompTheme.colors.accent,
            texts = DeltaChartTexts("faster", "slower", ""),
            labels = listOf("0", "2", "4 km"),
        )
    }
}
