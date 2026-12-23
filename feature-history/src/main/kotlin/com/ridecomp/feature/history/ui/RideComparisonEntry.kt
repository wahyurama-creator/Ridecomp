package com.ridecomp.feature.history.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.usecase.ComparableRides
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RidePickItem
import com.ridecomp.ui.component.RidePickSheet
import com.ridecomp.ui.component.RidePickTexts
import kotlinx.collections.immutable.toImmutableList

/**
 * The way into the comparison from the ride detail (T29.2, mockup 9.6): picks the other ride first. [onOpen] gets
 * null when this is the only ride on the route, which the next screen explains (mockup 9.8).
 */
@Composable
internal fun RideComparisonEntry(rides: ComparableRides, format: UnitFormatter, onOpen: (otherId: Long?) -> Unit) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val count = rides.others.size
    ListCard {
        ListCardRow(
            title = stringResource(R.string.compare_title),
            subtitle = if (count == 0) {
                stringResource(R.string.compare_entry_none, rides.route.name)
            } else {
                pluralStringResource(R.plurals.compare_entry_text, count, count, rides.route.name)
            },
            onClick = { if (count == 0) onOpen(null) else isPicking = true },
            hasDivider = false,
        )
    }
    if (isPicking) {
        RidePickSheet(
            rides = rides.others.map { ride ->
                RidePickItem(
                    id = ride.activity.id,
                    startedAtMs = ride.activity.startedAtMs,
                    time = format.duration(ride.routeMovingMs),
                    speed = "${format.speed(ride.speedMps(rides.route.distanceM))} ${format.speedUnit}",
                    heartRateBpm = ride.activity.totals.avgHeartRateBpm,
                    isFastest = ride.activity.id == rides.fastestId,
                )
            }.toImmutableList(),
            selectedId = rides.others.firstOrNull()?.activity?.id,
            texts = RidePickTexts(
                title = stringResource(R.string.compare_pick),
                text = stringResource(R.string.compare_pick_text, rides.route.name),
                confirm = stringResource(R.string.compare_confirm),
            ),
            onSelect = {
                isPicking = false
                onOpen(it)
            },
            onDismiss = { isPicking = false },
        )
    }
}
