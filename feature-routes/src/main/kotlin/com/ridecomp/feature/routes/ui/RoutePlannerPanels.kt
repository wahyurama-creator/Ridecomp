package com.ridecomp.feature.routes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.routes.R
import com.ridecomp.feature.routes.viewmodel.PlannerPanel
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiState
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass

/** The lower part of the planner. */
@Composable
internal fun PlannerPanelContent(
    state: RoutePlannerUiState,
    onEvent: (RoutePlannerUiEvent) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        when (val panel = state.panel) {
            PlannerPanel.Summary -> SummaryPanel(state, format, onEvent, onOpenOfflineMaps)
            is PlannerPanel.Point -> PointPanel(panel.index, state, format, onEvent)
            is PlannerPanel.Insert -> InsertPanel(panel.index + 1, onEvent)
            PlannerPanel.Points -> PointsPanel(state, format, onEvent)
        }
    }
}

@Composable
private fun SummaryPanel(
    state: RoutePlannerUiState,
    format: UnitFormatter,
    onEvent: (RoutePlannerUiEvent) -> Unit,
    onOpenOfflineMaps: () -> Unit,
) {
    val distanceM = state.distanceM
    Column {
        Text(
            text = if (distanceM == null) {
                stringResource(R.string.planner_searching)
            } else {
                "${format.distance(distanceM)} ${format.distanceUnit}"
            },
            style = RideCompTheme.typography.statValue,
            color = RideCompTheme.colors.textPrimary,
        )
        PanelText(stringResource(R.string.planner_distance))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        UndoButton(state.canUndo, onEvent)
        BigButton(
            text = stringResource(if (state.isLoop) R.string.planner_open_loop else R.string.planner_close_loop),
            onClick = { onEvent(RoutePlannerUiEvent.ToggleLoop) },
            isEnabled = state.points.size > 1,
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
    }
    if (state.straight?.kind == LegKind.NO_MAP) {
        BigButton(
            text = stringResource(R.string.planner_download),
            onClick = onOpenOfflineMaps,
            style = BigButtonStyle.TEXT,
        )
    }
}

@Composable
private fun PointPanel(
    index: Int,
    state: RoutePlannerUiState,
    format: UnitFormatter,
    onEvent: (RoutePlannerUiEvent) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconSquareButton(
            iconRes = com.ridecomp.ui.R.drawable.ic_chevron_left,
            contentDescription = stringResource(R.string.planner_previous),
            onClick = { onEvent(RoutePlannerUiEvent.Select(index - 1)) },
            isEnabled = index > 0,
        )
        PanelTitle(
            text = stringResource(R.string.planner_point_of, index + 1, state.points.size),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        IconSquareButton(
            iconRes = com.ridecomp.ui.R.drawable.ic_chevron_right,
            contentDescription = stringResource(R.string.planner_next),
            onClick = { onEvent(RoutePlannerUiEvent.Select(index + 1)) },
            isEnabled = index < state.points.lastIndex,
        )
    }
    PanelText(state.pointText(index, format))
    if (index == 0 && state.points.size > 1) {
        BigButton(
            text = stringResource(R.string.planner_reverse),
            onClick = { onEvent(RoutePlannerUiEvent.Reverse) },
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
            iconRes = com.ridecomp.ui.R.drawable.ic_swap,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        // Three do not fit at 320 dp; undo is one tap further, after "done".
        if (RideCompTheme.widthClass != WindowWidthClass.COMPACT) UndoButton(state.canUndo, onEvent)
        BigButton(
            text = stringResource(R.string.planner_done),
            onClick = { onEvent(RoutePlannerUiEvent.ClosePanel) },
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
        BigButton(
            text = stringResource(R.string.planner_remove),
            onClick = { onEvent(RoutePlannerUiEvent.Remove(index)) },
            style = BigButtonStyle.DANGER,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Where the point is, and what deleting it does. */
@Composable
private fun RoutePlannerUiState.pointText(index: Int, format: UnitFormatter): String {
    val number = index + 1
    val fromStart = distancesM.getOrNull(index)
        ?.let { stringResource(R.string.planner_from_start, format.distance(it), format.distanceUnit) + ". " }.orEmpty()
    return when {
        points.size == 1 -> stringResource(R.string.planner_only)
        index == 0 && isLoop -> stringResource(R.string.planner_first_loop)
        index == 0 -> stringResource(R.string.planner_first)
        index < points.lastIndex -> fromStart + stringResource(R.string.planner_middle, number - 1, number + 1)
        isLoop && points.size > 2 -> fromStart + stringResource(R.string.planner_middle, number - 1, 1)
        else -> fromStart + stringResource(R.string.planner_last, number - 1)
    }
}

@Composable
private fun InsertPanel(number: Int, onEvent: (RoutePlannerUiEvent) -> Unit) {
    PanelTitle(stringResource(R.string.planner_insert_title))
    PanelText(stringResource(R.string.planner_insert_text, number))
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        BigButton(
            text = stringResource(R.string.planner_cancel),
            onClick = { onEvent(RoutePlannerUiEvent.ClosePanel) },
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
        BigButton(
            text = stringResource(R.string.planner_insert),
            onClick = { onEvent(RoutePlannerUiEvent.Insert) },
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PointsPanel(state: RoutePlannerUiState, format: UnitFormatter, onEvent: (RoutePlannerUiEvent) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PanelTitle(
            text = pluralStringResource(R.plurals.planner_points, state.points.size, state.points.size),
            modifier = Modifier.weight(1f),
        )
        BigButton(
            text = stringResource(R.string.planner_clear),
            onClick = { onEvent(RoutePlannerUiEvent.Clear) },
            style = BigButtonStyle.TEXT_DANGER,
            modifier = Modifier.weight(1f),
        )
    }
    LazyColumn(modifier = Modifier.heightIn(max = LIST_MAX_HEIGHT)) {
        itemsIndexed(state.points) { index, _ -> PointRow(index, state, format, onEvent) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        UndoButton(state.canUndo, onEvent)
        BigButton(
            text = stringResource(R.string.planner_done),
            onClick = { onEvent(RoutePlannerUiEvent.ClosePanel) },
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PointRow(
    index: Int,
    state: RoutePlannerUiState,
    format: UnitFormatter,
    onEvent: (RoutePlannerUiEvent) -> Unit,
) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onEvent(RoutePlannerUiEvent.Select(index)) }
            .padding(vertical = RideCompDimens.spacingXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Box(
            modifier = Modifier
                .size(RideCompDimens.avatarSize)
                .clip(CircleShape)
                .background(if (index == 0) colors.accent else colors.textPrimary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${index + 1}",
                style = RideCompTheme.typography.cardTitle,
                color = if (index == 0) colors.onAccent else colors.bg,
            )
        }
        val distanceM = state.distancesM.getOrNull(index)
        Text(
            text = when {
                index == 0 -> stringResource(R.string.planner_start_point)
                distanceM == null -> stringResource(R.string.planner_searching)
                else -> stringResource(R.string.planner_from_start, format.distance(distanceM), format.distanceUnit)
            },
            style = RideCompTheme.typography.bodyStrong,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        IconSquareButton(
            iconRes = com.ridecomp.ui.R.drawable.ic_trash,
            contentDescription = stringResource(R.string.planner_remove_number, index + 1),
            onClick = { onEvent(RoutePlannerUiEvent.Remove(index)) },
            tint = colors.danger,
        )
    }
}

/** No map of this area: straight lines are offered only when some map can be seen. */
@Composable
internal fun NoMapPanel(
    canUseStraight: Boolean,
    onDownload: () -> Unit,
    onUseStraight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        if (canUseStraight) PanelText(stringResource(R.string.planner_no_map_straight))
        BigButton(
            text = stringResource(R.string.planner_download),
            onClick = onDownload,
            size = BigButtonSize.TERTIARY,
            iconRes = com.ridecomp.ui.R.drawable.ic_download,
        )
        if (canUseStraight) {
            BigButton(
                text = stringResource(R.string.planner_use_straight),
                onClick = onUseStraight,
                style = BigButtonStyle.SECONDARY,
                size = BigButtonSize.TERTIARY,
            )
        }
    }
}

@Composable
private fun UndoButton(canUndo: Boolean, onEvent: (RoutePlannerUiEvent) -> Unit) {
    IconSquareButton(
        iconRes = com.ridecomp.ui.R.drawable.ic_undo,
        contentDescription = stringResource(R.string.planner_undo),
        onClick = { onEvent(RoutePlannerUiEvent.Undo) },
        tint = RideCompTheme.colors.textPrimary,
        isEnabled = canUndo,
    )
}

@Composable
private fun PanelTitle(text: String, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        style = RideCompTheme.typography.title,
        color = RideCompTheme.colors.textPrimary,
        textAlign = textAlign,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun PanelText(text: String) {
    Text(text = text, style = RideCompTheme.typography.body, color = RideCompTheme.colors.textSecondary)
}

/** Four and a half rows: the cut one shows that there are more. */
private val LIST_MAX_HEIGHT = (RideCompDimens.touchTargetMin + RideCompDimens.spacingS) * 4.5f
