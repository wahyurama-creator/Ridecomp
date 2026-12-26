package com.ridecomp.ui.map

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import com.ridecomp.ui.theme.MapColors
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withContext
import org.maplibre.android.LibraryLoader
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.Style

/**
 * Where maps are prepared off the main thread (CO-03): the app provides its IO dispatcher. The default runs
 * in place, for previews and tests only.
 */
val LocalMapIoContext = staticCompositionLocalOf<CoroutineContext> { EmptyCoroutineContext }

/**
 * Prepares MapLibre before a map is created (T11.2a). The first map of the process loads the native library
 * (±300 ms of disk reads on the RMX3830, StrictMode); MapLibre remembers it is loaded, so later calls return
 * at once. Done only when a map is about to show, so screens without a map never load it (pemilik).
 */
internal object MapEngine {
    suspend fun loadLibrary(io: CoroutineContext) {
        withContext(io) { LibraryLoader.load() }
    }

    /**
     * The library, MapLibre itself (main thread only, cheap once the library is loaded), then the MapView
     * options, which read the theme's resources from disk (±8 ms each map). Call from the main thread.
     */
    suspend fun prepareView(context: Context, io: CoroutineContext): MapLibreMapOptions {
        loadLibrary(io)
        MapLibre.getInstance(context.applicationContext)
        MapHttp.install()
        return withContext(io) { MapLibreMapOptions.createFromAttributes(context) }
    }
}

/** What a map needs before it is created: the MapView options and what to name on it (null: no text). */
internal class PreparedMap(val options: MapLibreMapOptions, val labels: MapLabelSources?)

/** The names of a map once they are read; [sources] is null for a map without text. */
private class ReadLabels(val sources: MapLabelSources?)

/**
 * Null until MapLibre and the names are ready. The names are read once per opened map (T27.7), before its first
 * style: no map without names flashes up. They are read again only when the app provides another reader; the MapView
 * stays, and so does the old style until the new names are there.
 */
@Composable
internal fun rememberPreparedMap(): PreparedMap? {
    val context = LocalContext.current
    val io = LocalMapIoContext.current
    val readLabels = LocalMapLabels.current
    val options by produceState<MapLibreMapOptions?>(null, context, io) {
        value = MapEngine.prepareView(context, io)
    }
    val labels by produceState<ReadLabels?>(null, readLabels) { value = ReadLabels(readLabelsOrNull(readLabels)) }
    return remember(options, labels) {
        options?.let { view -> labels?.let { PreparedMap(view, it.sources) } }
    }
}

/**
 * The names from [read], or null when it fails: a map without names is better than no map. Not logged here, because
 * this module has no logger; the reader logs its own errors (see [LocalMapLabels]).
 */
@Suppress("TooGenericExceptionCaught") // RULE-EXCEPTION: isolates the optional names from the map.
internal suspend fun readLabelsOrNull(read: (suspend () -> MapLabelSources)?): MapLabelSources? = try {
    read?.invoke()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (_: Exception) {
    null
}

/** The style from [json] with the place icons it asks for, drawn on [io]. */
internal suspend fun mapStyle(
    json: String,
    labels: MapLabelSources?,
    colors: MapColors,
    density: Density,
    io: CoroutineContext,
): Style.Builder {
    val builder = Style.Builder().fromJson(json)
    if (labels == null || labels.level == MapLabelLevel.OFF) return builder
    val icons = withContext(io) { MapLabelIcons.draw(colors.placeIcons, density) }
    icons.forEach { (id, picture) -> builder.withImage(id, picture) }
    return builder
}
