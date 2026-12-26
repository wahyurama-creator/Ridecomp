package com.ridecomp.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ridecomp.ui.R
import com.ridecomp.ui.component.MapAttribution

/** Names the sources of what a live map draws. */
@Composable
internal fun MapCredits(
    source: MapSource,
    hasRegions: Boolean,
    labels: MapLabelSources?,
    modifier: Modifier = Modifier,
) {
    MapAttribution(creditsOf(source, hasRegions, labels).map { stringResource(it) }.joinToString(), modifier)
}

/**
 * Credits of what is drawn (T11.14): online/cached OpenFreeMap tiles, offline Protomaps regions, or both; Overture
 * when the style opens a place file (T27.7). String resources, in the order they are shown.
 */
internal fun creditsOf(source: MapSource, hasRegions: Boolean, labels: MapLabelSources?): List<Int> = listOfNotNull(
    when {
        source.isOnline -> R.string.map_attribution_online
        source.isCached && hasRegions -> R.string.map_attribution_both
        source.isCached -> R.string.map_attribution_online
        else -> R.string.map_attribution
    },
    R.string.map_attribution_places.takeIf { labels != null && MapLabelStyle.placeFiles(labels).isNotEmpty() },
)
