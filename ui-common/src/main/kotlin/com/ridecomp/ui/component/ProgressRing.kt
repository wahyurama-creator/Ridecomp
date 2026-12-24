package com.ridecomp.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** A ring filled clockwise from the top; [content] in the middle says the same in words (T16.12). */
@Composable
fun ProgressRing(progress: Float, color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val track = RideCompTheme.colors.divider
    Box(modifier = modifier.size(RideCompDimens.progressRingSize), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(RideCompDimens.progressRingStroke / 2)) {
            val stroke = Stroke(RideCompDimens.progressRingStroke.toPx(), cap = StrokeCap.Round)
            drawCircle(track, style = stroke)
            if (progress > 0f) {
                val sweep = FULL_CIRCLE_DEG * progress.coerceAtMost(1f)
                drawArc(color, startAngle = TOP_DEG, sweepAngle = sweep, useCenter = false, style = stroke)
            }
        }
        content()
    }
}

private const val FULL_CIRCLE_DEG = 360f
private const val TOP_DEG = -90f

@ThemePreviews
@Composable
private fun ProgressRingPreview() {
    RideCompPreview { ProgressRing(0.6f, RideCompTheme.colors.ok) { Text("60%") } }
}
