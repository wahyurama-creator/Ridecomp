package com.ridecomp.ui.component

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.ridecomp.ui.theme.RideCompDimens

/** Tap or slide sideways to read a chart: [onTouch] gets the x position and the chart's width in pixels. */
@Composable
internal fun Modifier.chartTouch(onTouch: (x: Float, width: Int) -> Unit): Modifier {
    val touched by rememberUpdatedState(onTouch)
    return pointerInput(Unit) { detectTapGestures { touched(it.x, size.width) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> touched(change.position.x, size.width) } }
}

/** The value read by touch, in a bubble at the top of the chart above [centerX]. */
internal fun DrawScope.drawBubble(text: TextLayoutResult, centerX: Float, color: Color, textColor: Color) {
    val padX = RideCompDimens.spacingS.toPx()
    val padY = RideCompDimens.spacingXs.toPx()
    val bubble = Size(text.size.width + 2 * padX, text.size.height + 2 * padY)
    val left = (centerX - bubble.width / 2).coerceIn(0f, (size.width - bubble.width).coerceAtLeast(0f))
    drawRoundRect(color, Offset(left, 0f), bubble, CornerRadius(RideCompDimens.cornerRadius.toPx()))
    drawText(text, textColor, Offset(left + padX, padY))
}
