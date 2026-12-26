package com.ridecomp.feature.settings.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.IntSize
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.map.LocalMapIoContext
import com.ridecomp.ui.theme.RideCompMotion
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Part of the example maps, in pixels of the files (`raw/map_preview_*`), which all have the same size. */
internal enum class MapPreviewPart(val left: Int, val top: Int, val width: Int, val height: Int) {
    WHOLE(left = 0, top = 0, width = 1080, height = 894),

    /** Where the levels differ most, clear of the frame of the small pictures. */
    DETAIL(left = 0, top = 285, width = 600, height = 609),
}

/** Told when an example map cannot be read; the app logs it. Does nothing in previews. */
val LocalMapPreviewError = staticCompositionLocalOf<(Throwable) -> Unit> { {} }

/** The same spot of the app's map at each level, recorded from the app itself (T27.7). */
@RawRes
internal fun MapDetail.previewRes(isDark: Boolean): Int = when (this) {
    MapDetail.OFF -> if (isDark) R.raw.map_preview_off_dark else R.raw.map_preview_off_light
    MapDetail.LIGHT -> if (isDark) R.raw.map_preview_light_dark else R.raw.map_preview_light_light
    MapDetail.MEDIUM -> if (isDark) R.raw.map_preview_medium_dark else R.raw.map_preview_medium_light
    MapDetail.FULL -> if (isDark) R.raw.map_preview_full_dark else R.raw.map_preview_full_light
}

/**
 * An example map as wide as [modifier] allows. A new [imageRes] fades in over the old one; a change during the fade
 * drops the older picture, so there are never more than two in memory and none after leaving the page.
 */
@Composable
internal fun MapPreviewImage(@RawRes imageRes: Int, part: MapPreviewPart, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val io = LocalMapIoContext.current
    val onError = LocalMapPreviewError.current
    val decoding = remember { Mutex() }
    var widthPx by remember { mutableIntStateOf(0) }
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    var current by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(imageRes, widthPx) {
        if (widthPx == 0) return@LaunchedEffect
        old = null
        fade.snapTo(1f)
        // Decoding cannot be interrupted: a quick next tap waits for it instead of adding a third picture.
        val next = decoding.withLock {
            withContext(io) { previewOrNull(onError) { resources.decodePreview(imageRes, part, widthPx) } }
        }
        if (current != null) {
            fade.snapTo(0f)
            old = current
        }
        current = next
        fade.animateTo(1f, RideCompMotion.fade())
        old = null
    }
    Canvas(modifier.aspectRatio(part.width.toFloat() / part.height).onSizeChanged { widthPx = it.width }) {
        old?.let { drawWhole(it, alpha = 1f) }
        current?.let { drawWhole(it, alpha = fade.value) }
    }
}

/** The picture is optional: without it the page still works. */
internal inline fun <T : Any> previewOrNull(onError: (Throwable) -> Unit, decode: () -> T): T? =
    runCatchingCancellable(decode).onFailure(onError).getOrNull()

private fun DrawScope.drawWhole(image: ImageBitmap, alpha: Float) = drawImage(
    image,
    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
    alpha = alpha,
    filterQuality = FilterQuality.Medium,
)

/** Only [part], and less than twice as wide as [widthPx]. */
private fun Resources.decodePreview(@RawRes id: Int, part: MapPreviewPart, widthPx: Int): ImageBitmap {
    val options = BitmapFactory.Options().apply {
        inSampleSize = (part.width / widthPx).coerceAtLeast(1).takeHighestOneBit()
    }
    val area = with(part) { Rect(left, top, left + width, top + height) }
    return openRawResource(id).use { stream ->
        @Suppress("DEPRECATION") // The replacement needs Android 12.
        val decoder = checkNotNull(BitmapRegionDecoder.newInstance(stream, false)) { "Not a picture" }
        decoder.decodeRegion(area, options).asImageBitmap().also { decoder.recycle() }
    }
}
