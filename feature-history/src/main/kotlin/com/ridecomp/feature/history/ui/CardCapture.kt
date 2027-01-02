package com.ridecomp.feature.history.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.core.util.runCatchingCancellable

/**
 * Draws [content] once at the real pixel size of [format] into a graphics layer that is never shown, then hands the
 * bitmap over for PNG encoding off the main thread (same pattern as the ride share card). The [density] is fixed, so
 * every phone and font size makes the same picture.
 */
@Composable
internal fun CardCapture(
    format: ShareFormat,
    density: Float,
    onCaptured: (ImageBitmap) -> Unit,
    onFailed: () -> Unit,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
        val (width, height) = with(LocalDensity.current) { format.widthPx.toDp() to format.heightPx.toDp() }
        Box(modifier = Modifier.size(0.dp).clipToBounds()) {
            Box(
                modifier = Modifier
                    .requiredSize(width, height)
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() } },
            ) { content() }
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        // A capture this large can run out of memory on a low-end phone (BAT/MEM budget); shown, never a crash.
        runCatchingCancellable { layer.toImageBitmap() }.fold(onCaptured) { onFailed() }
    }
}
