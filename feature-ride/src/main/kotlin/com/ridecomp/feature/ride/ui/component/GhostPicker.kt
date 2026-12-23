package com.ridecomp.feature.ride.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.ridecomp.feature.ride.model.ghostDate
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.Badge
import com.ridecomp.ui.component.BadgeTone
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.persistentListOf

/** Race an earlier ride on [route] (T29.1b, mockup 9.1). Nothing without a ride to race (D-225, mockup 9.10). */
@Composable
fun GhostPicker(
    choice: GhostChoice,
    route: Route,
    formatter: UnitFormatter,
    onToggle: (Boolean) -> Unit,
    onSelect: (activityId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chosen = choice.chosen ?: return
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }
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
                ChosenGhost(chosen, route, formatter, onChange = { isSheetOpen = true }.takeIf { choice.hasOthers })
            }
        }
    }
    if (isSheetOpen) {
        GhostSheet(
            choice = choice,
            route = route,
            formatter = formatter,
            onSelect = {
                isSheetOpen = false
                onSelect(it)
            },
            onDismiss = { isSheetOpen = false },
        )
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
                text = ghostDate(ghost.activity.startedAtMs),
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

/** "Pilih ghost" (mockup 9.2): the choice counts once it is confirmed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GhostSheet(
    choice: GhostChoice,
    route: Route,
    formatter: UnitFormatter,
    onSelect: (activityId: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    RideCompBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        title = stringResource(R.string.pre_ride_ghost_pick),
    ) {
        GhostList(choice, route, formatter, onSelect)
    }
}

@Composable
private fun GhostList(
    choice: GhostChoice,
    route: Route,
    formatter: UnitFormatter,
    onSelect: (activityId: Long) -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf(choice.chosen?.activity?.id) }
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        Text(
            text = pluralStringResource(
                R.plurals.pre_ride_ghost_pick_text,
                choice.candidates.size,
                choice.candidates.size,
                route.name,
            ),
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textSecondary,
        )
        // The button stays on screen; only a long list scrolls.
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            itemsIndexed(choice.candidates, key = { _, ghost -> ghost.activity.id }) { index, ghost ->
                GhostRow(
                    ghost = ghost,
                    route = route,
                    formatter = formatter,
                    isFastest = index == 0,
                    isSelected = ghost.activity.id == selectedId,
                    onClick = { selectedId = ghost.activity.id },
                )
            }
        }
        BigButton(
            text = stringResource(R.string.pre_ride_ghost_use),
            onClick = { selectedId?.let(onSelect) },
        )
    }
}

@Composable
private fun GhostRow(
    ghost: GhostCandidate,
    route: Route,
    formatter: UnitFormatter,
    isFastest: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    val heartRateText = ghost.activity.totals.avgHeartRateBpm?.let { stringResource(R.string.pre_ride_ghost_hr, it) }
        ?: stringResource(R.string.pre_ride_ghost_no_hr)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(shape)
            .background(colors.surfaceRaised)
            .border(RideCompDimens.borderSelected, if (isSelected) colors.accent else colors.surfaceRaised, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ghostDate(ghost.activity.startedAtMs),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            Text(
                text = "${ghost.speedText(route, formatter)} · $heartRateText",
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
            if (isFastest) Badge(stringResource(R.string.pre_ride_ghost_badge), tone = BadgeTone.OK)
        }
        Text(
            text = formatter.duration(ghost.routeMovingMs),
            style = RideCompTheme.typography.statValue,
            color = colors.textPrimary,
        )
    }
}

/** Average over the route, like the time next to it. */
private fun GhostCandidate.speedText(route: Route, formatter: UnitFormatter): String {
    val speedMps = routeMovingMs.takeIf { it > 0 }?.let { route.distanceM * Units.MS_PER_SECOND / it }
    return "${formatter.speed(speedMps)} ${formatter.speedUnit}"
}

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
    RideCompPreview {
        Column {
            GhostPicker(choice, previewRoute, formatter, onToggle = {}, onSelect = {})
            GhostList(choice, previewRoute, formatter, onSelect = {})
        }
    }
}
