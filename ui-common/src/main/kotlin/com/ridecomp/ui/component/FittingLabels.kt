package com.ridecomp.ui.component

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp

/** How much labels shrink so that the widest one fits; never larger than they were. */
internal fun labelScale(widestPx: Int, availablePx: Float): Float =
    if (widestPx <= availablePx) 1f else (availablePx / widestPx).coerceAtLeast(0f)

/**
 * A row of equal tabs whose one-line [labels] all stay readable: on a narrow screen with a large font they shrink
 * together, just enough for the widest one. [labelWidth] gives the room for one label from the width of the row;
 * leave a few dp between neighbours. Labels of different widths can share the row as one joined text. [content] gets
 * the style to draw the labels with.
 */
@Composable
fun FittingLabels(
    labels: List<String>,
    style: TextStyle,
    labelWidth: (Dp) -> Dp,
    modifier: Modifier = Modifier,
    content: @Composable (TextStyle) -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val fitting = remember(labels, style, maxWidth, density, measurer) {
            val widest =
                labels.maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0
            with(density) {
                val scale = labelScale(widest, labelWidth(maxWidth).toPx())
                if (scale < 1f) style.copy(fontSize = (style.fontSize.toPx() * scale).toSp()) else style
            }
        }
        content(fitting)
    }
}
