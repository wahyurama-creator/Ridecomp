package com.ridecomp.feature.training.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.usecase.BuiltInWorkouts
import com.ridecomp.core.usecase.StepRef
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.model.color
import com.ridecomp.feature.training.model.messageRes
import com.ridecomp.feature.training.model.summary
import com.ridecomp.feature.training.model.titleRes
import com.ridecomp.feature.training.viewmodel.WorkoutDialog
import com.ridecomp.feature.training.viewmodel.WorkoutEditorArgs
import com.ridecomp.feature.training.viewmodel.WorkoutEditorEffect
import com.ridecomp.feature.training.viewmodel.WorkoutEditorUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutEditorUiState
import com.ridecomp.feature.training.viewmodel.WorkoutEditorViewModel
import com.ridecomp.feature.training.viewmodel.WorkoutListUiEvent
import com.ridecomp.feature.training.viewmodel.ZoneReference
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.component.ReorderLabels
import com.ridecomp.ui.component.ReorderScroll
import com.ridecomp.ui.component.ReorderSpec
import com.ridecomp.ui.component.ReorderableColumn
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.TopBarBack
import com.ridecomp.ui.component.TopBarIcon
import com.ridecomp.ui.component.rememberReorderScroll
import com.ridecomp.ui.component.reorderScroll
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.dashedBorder
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun WorkoutEditorRoute(
    workoutId: Long?,
    template: BuiltInWorkout?,
    onClose: () -> Unit,
    onRide: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val args = WorkoutEditorArgs(workoutId, template, template?.let { stringResource(it.titleRes()) }.orEmpty())
    val viewModel: WorkoutEditorViewModel = koinViewModel { parametersOf(args) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            WorkoutEditorEffect.Close -> onClose()
            is WorkoutEditorEffect.Ride -> onRide(effect.workoutId)
        }
    }
    BackHandler { viewModel.onEvent(WorkoutEditorUiEvent.Back) }
    WorkoutEditorScreen(state, viewModel::onEvent, modifier)
}

/** Name, totals, steps and repeat blocks in order; tap a step to edit it, hold and drag to move (mockup 8.2). */
@Composable
fun WorkoutEditorScreen(
    state: WorkoutEditorUiState,
    onEvent: (WorkoutEditorUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(modifier = modifier) {
        EditorTopBar(state, onEvent)
        PinnedErrors(
            messages = state.issues.map { stringResource(it.messageRes()) },
            modifier = Modifier.padding(horizontal = RideCompDimens.screenPaddingHorizontal),
        )
        if (!state.isLoaded) return@ScreenScaffold
        Column(modifier = Modifier.weight(1f).imePadding()) {
            EditorContent(state, onEvent, Modifier.weight(1f))
            if (state.items.isNotEmpty()) RideButton(isEnabled = !state.isBusy, onEvent)
        }
    }
    state.editing?.let { StepSheet(it, state.zoneTargets, state.unitSystem, onEvent) }
    state.dialog?.let { EditorDialog(it, onEvent) }
}

/** Always in reach below the steps; it leads to the pre-ride check, like every ride. */
@Composable
private fun RideButton(isEnabled: Boolean, onEvent: (WorkoutEditorUiEvent) -> Unit) {
    BigButton(
        text = stringResource(R.string.workout_ride),
        onClick = { onEvent(WorkoutEditorUiEvent.Ride) },
        isEnabled = isEnabled,
        size = BigButtonSize.TERTIARY,
        modifier = Modifier.padding(
            horizontal = RideCompDimens.screenPaddingHorizontal,
            vertical = RideCompDimens.spacingSm,
        ),
    )
}

@Composable
private fun EditorContent(
    state: WorkoutEditorUiState,
    onEvent: (WorkoutEditorUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    val scroll = rememberReorderScroll()
    Column(
        modifier = modifier
            .reorderScroll(scroll)
            .padding(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                bottom = RideCompDimens.screenPaddingBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        RideCompTextField(
            label = stringResource(R.string.workout_name),
            value = state.name,
            onValueChange = { onEvent(WorkoutEditorUiEvent.NameChanged(it)) },
        )
        Text(
            text = stringResource(R.string.workout_total, state.totals.summary(formatter)),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
        )
        EditorItems(state, formatter, scroll, onEvent)
        AddButtons(onEvent)
        Text(
            text = stringResource(R.string.workout_editor_hint),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.isSaved) {
            BigButton(
                text = stringResource(R.string.workout_delete),
                onClick = { onEvent(WorkoutEditorUiEvent.AskDelete) },
                style = BigButtonStyle.TEXT_DANGER,
                size = BigButtonSize.TERTIARY,
            )
        }
    }
}

@Composable
private fun AddButtons(onEvent: (WorkoutEditorUiEvent) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        BigButton(
            text = stringResource(R.string.workout_add_step),
            onClick = { onEvent(WorkoutEditorUiEvent.AddStep) },
            style = BigButtonStyle.OUTLINE,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
        BigButton(
            text = stringResource(R.string.workout_add_block),
            onClick = { onEvent(WorkoutListUiEvent.AddBlock) },
            style = BigButtonStyle.OUTLINE,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EditorTopBar(state: WorkoutEditorUiState, onEvent: (WorkoutEditorUiEvent) -> Unit) {
    Row(
        modifier = Modifier.padding(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            top = RideCompDimens.screenPaddingTop,
            bottom = RideCompDimens.blockGap,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        TopBarBack(
            title = stringResource(if (state.isSaved) R.string.workout_edit_title else R.string.workout_new_title),
            onBack = { onEvent(WorkoutEditorUiEvent.Back) },
            backLabel = stringResource(R.string.workout_close),
            icon = TopBarIcon.CLOSE,
            modifier = Modifier.weight(1f),
        )
        BigButton(
            text = stringResource(R.string.workout_save),
            onClick = { onEvent(WorkoutEditorUiEvent.Save) },
            isEnabled = state.isLoaded && !state.isBusy,
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.widthIn(max = RideCompDimens.actionButtonMinWidth),
        )
    }
}

@Composable
private fun EditorItems(
    state: WorkoutEditorUiState,
    formatter: UnitFormatter,
    scroll: ReorderScroll,
    onEvent: (WorkoutEditorUiEvent) -> Unit,
) {
    val look = remember(state.zones, formatter, scroll) { StepLook(state.zones, formatter, scroll) }
    ReorderableColumn(
        items = state.items,
        onMove = { from, to -> onEvent(WorkoutListUiEvent.MoveItem(from, to)) },
        spec = ReorderSpec(RideCompDimens.spacingSm, moveLabels(), scroll),
    ) { index, item, dragModifier ->
        when (item) {
            is WorkoutItem.Single -> StepRow(
                step = item.step,
                look = look,
                dragModifier = dragModifier,
                onClick = { onEvent(WorkoutEditorUiEvent.EditStep(StepRef(index))) },
            )
            is WorkoutItem.Repeat ->
                RepeatBlock(index, item, look, onEvent, dragModifier = dragModifier)
        }
    }
}

/** What the rows share: the rider's zones and units, and the area a drag scrolls. */
@Immutable
private data class StepLook(val zones: ZoneReference, val formatter: UnitFormatter, val scroll: ReorderScroll)

/** The header drags the whole block; the steps inside only move within it (2A). */
@Composable
private fun RepeatBlock(
    itemIndex: Int,
    block: WorkoutItem.Repeat,
    look: StepLook,
    onEvent: (WorkoutEditorUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
) {
    val colors = RideCompTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg)
            .dashedBorder(colors.indicatorInactive, RideCompDimens.cornerRadiusCard)
            .padding(RideCompDimens.cardGap),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        RepeatHeader(
            count = block.count,
            onChange = { onEvent(WorkoutListUiEvent.ChangeRepeat(itemIndex, it)) },
            modifier = dragModifier,
        )
        ReorderableColumn(
            items = remember(block.steps) { block.steps.toImmutableList() },
            onMove = { from, to -> onEvent(WorkoutListUiEvent.MoveStepInBlock(itemIndex, from, to)) },
            spec = ReorderSpec(RideCompDimens.spacingS, moveLabels(), look.scroll),
        ) { stepIndex, step, stepDragModifier ->
            StepRow(
                step = step,
                look = look,
                dragModifier = stepDragModifier,
                onClick = { onEvent(WorkoutEditorUiEvent.EditStep(StepRef(itemIndex, stepIndex))) },
            )
        }
    }
}

@Composable
private fun RepeatHeader(count: Int, onChange: (delta: Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        // Merged, so TalkBack can focus the header and offer its move actions.
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        Text(
            text = stringResource(R.string.workout_repeat).uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = RideCompTheme.colors.accent,
            modifier = Modifier.weight(1f),
        )
        IconSquareButton(
            iconRes = UiR.drawable.ic_minus,
            contentDescription = stringResource(R.string.workout_repeat_less),
            onClick = { onChange(-1) },
        )
        Text(
            text = stringResource(R.string.workout_repeat_count, count),
            style = RideCompTheme.typography.cardTitle,
            color = RideCompTheme.colors.textPrimary,
        )
        IconSquareButton(
            iconRes = UiR.drawable.ic_plus,
            contentDescription = stringResource(R.string.workout_repeat_more),
            onClick = { onChange(1) },
        )
        DragHandle()
    }
}

@Composable
private fun moveLabels() =
    ReorderLabels(up = stringResource(R.string.workout_move_up), down = stringResource(R.string.workout_move_down))

@Composable
private fun StepRow(
    step: WorkoutStep,
    look: StepLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
) {
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
            .background(colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .then(dragModifier)
            .padding(horizontal = RideCompDimens.cardPaddingVertical, vertical = RideCompDimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Box(
            modifier = Modifier
                .size(width = RideCompDimens.workoutStepBarWidth, height = RideCompDimens.workoutStepBarHeight)
                .clip(RoundedCornerShape(RideCompDimens.workoutStepBarWidth))
                .background(step.color(colors, look.zones)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(step.kind.titleRes()),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            Text(
                text = step.summary(look.formatter),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
        DragHandle()
    }
}

/** Decorative: the row's text and TalkBack move actions carry the meaning. */
@Composable
private fun DragHandle() {
    Icon(
        painter = painterResource(UiR.drawable.ic_drag_handle),
        contentDescription = null,
        tint = RideCompTheme.colors.textSecondary,
        modifier = Modifier.size(RideCompDimens.iconSize),
    )
}

@Composable
private fun EditorDialog(dialog: WorkoutDialog, onEvent: (WorkoutEditorUiEvent) -> Unit) {
    val isDelete = dialog == WorkoutDialog.DELETE
    ConfirmDialog(
        title = stringResource(if (isDelete) R.string.workout_delete_title else R.string.workout_discard_title),
        message = stringResource(if (isDelete) R.string.workout_delete_message else R.string.workout_discard_message),
        confirmLabel = stringResource(if (isDelete) R.string.workout_delete else R.string.workout_discard),
        dismissLabel = stringResource(R.string.workout_keep),
        onConfirm = { onEvent(WorkoutEditorUiEvent.ConfirmDialog) },
        onDismiss = { onEvent(WorkoutEditorUiEvent.DismissDialog) },
    )
}

@ThemePreviews
@Composable
private fun WorkoutEditorPreview() {
    val zones = ZoneReference(hrMaxBpm = 190, ftpW = 250)
    val workout = BuiltInWorkouts.workout(BuiltInWorkout.SWEET_SPOT_3X10, zones.hrMaxBpm, zones.ftpW)
    RideCompPreview {
        WorkoutEditorScreen(
            state = WorkoutEditorUiState(
                id = 1,
                name = "Tempo Minggu pagi",
                items = workout.items.toImmutableList(),
                totals = SummarizeWorkoutUseCase()(workout).totals,
                zones = zones,
                isLoaded = true,
            ),
            onEvent = {},
        )
    }
}

/** A new workout after a failed save: no steps, both messages pinned under the top bar. */
@ThemePreviews
@Composable
private fun WorkoutEditorErrorPreview() {
    RideCompPreview {
        WorkoutEditorScreen(
            state = WorkoutEditorUiState(
                issues = setOf(WorkoutIssue.BLANK_NAME, WorkoutIssue.EMPTY),
                isLoaded = true,
            ),
            onEvent = {},
        )
    }
}
