package com.ridecomp.ui.component

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.ridecomp.ui.util.thenIf
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.withContext

enum class EventPictureKind { BADGE, BANNER }

/**
 * The pictures of the seasonal events (T39.6a), which come from the project's site. [read] gives the file, null when
 * it is not there; the last few stay decoded, so that a share card has its medal from the start.
 */
class EventPictures(
    private val io: CoroutineContext,
    private val read: suspend (eventId: String, kind: EventPictureKind) -> ByteArray?,
) {
    private val decoded = LruCache<Pair<String, EventPictureKind>, ImageBitmap>(MAX_DECODED)

    internal fun decoded(eventId: String, kind: EventPictureKind): ImageBitmap? = decoded[eventId to kind]

    internal suspend fun load(eventId: String, kind: EventPictureKind): ImageBitmap? = decoded(eventId, kind)
        ?: withContext(io) { read(eventId, kind)?.let(::decode) }?.also { decoded.put(eventId to kind, it) }

    /** Null for what is no picture or a far too big one: that of a badge may come from a restored file. */
    private fun decode(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val isRight = bounds.outWidth in 1..MAX_SIDE_PX && bounds.outHeight in 1..MAX_SIDE_PX
        return if (isRight) BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() else null
    }

    private companion object {
        const val MAX_DECODED = 4

        /** The width of a banner. */
        const val MAX_SIDE_PX = 1_080
    }
}

/** Null in previews. */
val LocalEventPictures = staticCompositionLocalOf<EventPictures?> { null }

/** Fills [modifier], and stays empty until the picture is read. Without a [description] it is decoration. */
@Composable
fun EventPicture(
    eventId: String,
    kind: EventPictureKind,
    modifier: Modifier = Modifier,
    description: String? = null,
    /** For a badge still to get. */
    isGrey: Boolean = false,
) {
    val pictures = LocalEventPictures.current
    val picture by produceState(pictures?.decoded(eventId, kind), eventId, kind, pictures) {
        value = pictures?.load(eventId, kind)
    }
    Box(
        modifier = modifier.thenIf(description != null) {
            semantics {
                contentDescription = description.orEmpty()
                role = Role.Image
            }
        },
        propagateMinConstraints = true,
    ) {
        picture?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.thenIf(isGrey) { alpha(GREY_ALPHA) },
                contentScale = ContentScale.Crop,
                colorFilter = if (isGrey) Grey else null,
            )
        }
    }
}

private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private const val GREY_ALPHA = 0.3f
