package com.ridecomp.feature.ride.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.GhostCandidate
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.model.GhostChoice
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.RidePickItem
import com.ridecomp.ui.component.RidePickSheet
import com.ridecomp.ui.component.RidePickTexts
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.rideDate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Race an earlier ride on [route] (T29.1b, mockup 9.1). Nothing without a ride to race (D-225, mockup 9.10). */
@Composable
fun GhostPicker(
    choice: GhostChoice,
    route: Route,
    formatter: UnitFormatter,
    onToggle: (Boolean) -> Unit,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chosen = choice.chosen ?: return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        SectionHeader(stringResource(R.string.pre_ride_ghost), horizontalPadding = RideCompDimens.none)
        ListCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_ghost),
                    contentDescription = null,
                    tint = RideCompTheme.colors.track,
                    modifier = Modifier.padding(start = RideCompDimens.spacingM).size(RideCompDimens.iconSize),
                )
                SwitchRow(
                    label = stringResource(R.string.pre_ride_ghost_race),
                    description = stringResource(
                        if (choice.isFastest) R.string.pre_ride_ghost_fastest else R.string.pre_ride_ghost_picked,
                    ),
                    isChecked = choice.isOn,
                    onCheckedChange = onToggle,
                    modifier = Modifier.weight(1f),
                )
            }
            if (choice.isOn) {
                HorizontalDivider(color = RideCompTheme.colors.divider)
                ChosenGhost(chosen, route, formatter, onChange = onChange.takeIf { choice.hasOthers })
            }
        }
    }
}

private val GhostChoice.hasOthers: Boolean get() = candidates.size > 1

@Composable
private fun ChosenGhost(ghost: GhostCandidate, route: Route, formatter: UnitFormatter, onChange: (() -> Unit)?) {
    Row(
        modifier = Modifier.padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rideDate(ghost.activity.startedAtMs),
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.textPrimary,
            )
            Text(
                text = "${formatter.duration(ghost.routeMovingMs)} · ${ghost.speedText(route, formatter)}",
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
        if (onChange != null) LinkText(stringResource(R.string.pre_ride_ghost_change), onClick = onChange)
    }
}

/** "Pilih ghost" (mockup 9.2). */
@Composable
fun GhostSheet(
    choice: GhostChoice,
    route: Route,
    formatter: UnitFormatter,
    onSelect: (activityId: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    RidePickSheet(
        rides = choice.candidates.mapIndexed { index, ghost ->
            RidePickItem(
                id = ghost.activity.id,
                startedAtMs = ghost.activity.startedAtMs,
                time = formatter.duration(ghost.routeMovingMs),
                speed = ghost.speedText(route, formatter),
                heartRateBpm = ghost.activity.totals.avgHeartRateBpm,
                isFastest = index == 0,
            )
        }.toImmutableList(),
        selectedId = choice.chosen?.activity?.id,
        texts = RidePickTexts(
            title = stringResource(R.string.pre_ride_ghost_pick),
            text = pluralStringResource(
                R.plurals.pre_ride_ghost_pick_text,
                choice.candidates.size,
                choice.candidates.size,
                route.name,
            ),
            confirm = stringResource(R.string.pre_ride_ghost_use),
        ),
        onSelect = onSelect,
        onDismiss = onDismiss,
    )
}

private fun GhostCandidate.speedText(route: Route, formatter: UnitFormatter): String =
    "${formatter.speed(speedMps(route.distanceM))} ${formatter.speedUnit}"

private fun previewCandidate(id: Long, movingMs: Long, heartRateBpm: Int?) = GhostCandidate(
    Activity(
        id = id,
        uuid = id.toString(),
        name = "",
        status = ActivityStatus.FINISHED,
        startedAtMs = 1_797_037_200_000 - id * Units.MS_PER_SECOND * Units.SECONDS_PER_HOUR,
        endedAtMs = null,
        totals = RideTotals(avgHeartRateBpm = heartRateBpm),
        lastCheckpointAtMs = 0,
    ),
    movingMs,
)

private val previewRoute = Route(1, "Loop Pagi", null, distanceM = 42_600.0, ascentM = 0.0, createdAtMs = 0)
private val previewCandidates = persistentListOf(
    previewCandidate(1, 5_560_000, heartRateBpm = 151),
    previewCandidate(2, 5_698_000, heartRateBpm = null),
)

@ThemePreviews
@Composable
private fun GhostPickerPreview() {
    val choice = GhostChoice(previewCandidates, previewCandidates.first())
    val formatter = UnitFormatter(UnitSystem.METRIC)
    RideCompPreview { GhostPicker(choice, previewRoute, formatter, onToggle = {}, onChange = {}) }
}
