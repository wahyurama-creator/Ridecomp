package com.ridecomp.feature.history.viewmodel

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** PNG of a captured card, made on [dispatcher]; the software copy is released right after (MEM-06). */
internal suspend fun ImageBitmap.toPng(dispatcher: CoroutineDispatcher): ByteArray = withContext(dispatcher) {
    val software = requireNotNull(asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)) { "Card bitmap copy failed" }
    try {
        ByteArrayOutputStream().use { out ->
            software.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
            out.toByteArray()
        }
    } finally {
        software.recycle()
    }
}

private const val PNG_QUALITY = 100
