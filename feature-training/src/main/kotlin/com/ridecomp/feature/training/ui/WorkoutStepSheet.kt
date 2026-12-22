package com.ridecomp.feature.training.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ZoneTargets
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.model.DraftError
import com.ridecomp.feature.training.model.StepDraft
import com.ridecomp.feature.training.model.TargetType
import com.ridecomp.feature.training.model.distanceWithUnit
import com.ridecomp.feature.training.model.numberInput
import com.ridecomp.feature.training.model.titleRes
import com.ridecomp.feature.training.viewmodel.StepEditing
import com.ridecomp.feature.training.viewmodel.StepSheetUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutEditorUiEvent
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceChips
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.component.WarningCard
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.toImmutableList

/** One step: its kind, when it ends and what to aim for (mockup 8.3). Buttons stay visible while scrolling. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StepSheet(
    editing: StepEditing,
    zoneTargets: ZoneTargets,
    unitSystem: UnitSystem,
    onEvent: (WorkoutEditorUiEvent) -> Unit,
) {
    val draft = editing.draft
    val formatter = remember(unitSystem) { UnitFormatter(unitSystem) }
    val onChange: (StepDraft) -> Unit = { onEvent(StepSheetUiEvent.DraftChanged(it)) }
    RideCompBottomSheet(
        onDismissRequest = { onEvent(StepSheetUiEvent.Dismiss) },
        title = stringResource(R.string.workout_step_title, stringResource(draft.kind.titleRes())),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // The page's background keeps unselected chips and fields visible, as they are `surface` themselves.
        containerColor = RideCompTheme.colors.bg,
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            ChoiceChips(
                label = stringResource(R.string.workout_step_kind),
                choices = StepKind.entries.map { Choice(it, stringResource(it.titleRes())) }.toImmutableList(),
                selected = draft.kind,
                onSelect = { onChange(draft.copy(kind = it)) },
                horizontalPadding = RideCompDimens.none,
                columns = CHOICE_COLUMNS,
            )
            EndFields(draft, formatter, onChange)
            TargetFields(draft, zoneTargets, formatter, onChange)
            BlockAction(editing, onEvent)
        }
        PinnedErrors(draft.errors.map { it.message(draft.targetType, formatter) })
        SheetButtons(isNew = editing.ref == null, onEvent)
    }
}

@Composable
private fun SheetButtons(isNew: Boolean, onEvent: (WorkoutEditorUiEvent) -> Unit) {
    Row(
        modifier = Modifier.padding(vertical = RideCompDimens.spacingSm),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        if (!isNew) {
            BigButton(
                text = stringResource(R.string.workout_step_delete),
                onClick = { onEvent(StepSheetUiEvent.DeleteStep) },
                style = BigButtonStyle.DANGER_OUTLINE,
                size = BigButtonSize.TERTIARY,
                modifier = Modifier.weight(1f),
            )
        }
        BigButton(
            text = stringResource(R.string.workout_step_save),
            onClick = { onEvent(StepSheetUiEvent.SaveStep) },
            size = BigButtonSize.TERTIARY,
            modifier = Modifier.weight(SAVE_WEIGHT),
        )
    }
}

@Composable
private fun EndFields(draft: StepDraft, formatter: UnitFormatter, onChange: (StepDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        ChoiceChips(
            label = stringResource(R.string.workout_step_end),
            choices = listOf(
                Choice(false, stringResource(R.string.workout_end_time)),
                Choice(true, stringResource(R.string.workout_end_distance)),
            ).toImmutableList(),
            selected = draft.isDistance,
            onSelect = { onChange(draft.copy(isDistance = it)) },
            horizontalPadding = RideCompDimens.none,
            columns = CHOICE_COLUMNS,
        )
        if (draft.isDistance) {
            DigitsField(
                label = stringResource(R.string.workout_end_distance),
                value = draft.distance,
                suffix = formatter.distanceUnit,
                isDecimal = true,
                onChange = { onChange(draft.copy(distance = it)) },
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
                DigitsField(
                    label = stringResource(R.string.workout_minutes),
                    value = draft.minutes,
                    onChange = { onChange(draft.copy(minutes = it)) },
                    modifier = Modifier.weight(1f),
                )
                DigitsField(
                    label = stringResource(R.string.workout_seconds),
                    value = draft.seconds,
                    onChange = { onChange(draft.copy(seconds = it)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TargetFields(
    draft: StepDraft,
    zoneTargets: ZoneTargets,
    formatter: UnitFormatter,
    onChange: (StepDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        ChoiceChips(
            label = stringResource(R.string.workout_step_target),
            choices = TargetType.entries.map { Choice(it, stringResource(it.titleRes())) }.toImmutableList(),
            selected = draft.targetType,
            // The numbers of another unit mean nothing here.
            onSelect = {
                if (it != draft.targetType) onChange(draft.copy(targetType = it, targetMin = "", targetMax = ""))
            },
            horizontalPadding = RideCompDimens.none,
            columns = TARGET_COLUMNS,
        )
        if (draft.targetType != TargetType.NONE) {
            RangeFields(draft, formatter, onChange)
            ZoneChips(draft, zoneTargets, onChange)
        }
        if (draft.targetType == TargetType.POWER) {
            WarningCard(
                title = stringResource(R.string.workout_power_title),
                message = stringResource(R.string.workout_power_message),
            )
        }
    }
}

@Composable
private fun RangeFields(draft: StepDraft, formatter: UnitFormatter, onChange: (StepDraft) -> Unit) {
    val unit = draft.targetType.unit(formatter)
    val isDecimal = draft.targetType == TargetType.SPEED
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        DigitsField(
            label = stringResource(R.string.workout_target_min),
            value = draft.targetMin,
            suffix = unit,
            isDecimal = isDecimal,
            onChange = { onChange(draft.copy(targetMin = it)) },
            modifier = Modifier.weight(1f),
        )
        DigitsField(
            label = stringResource(R.string.workout_target_max),
            value = draft.targetMax,
            suffix = unit,
            isDecimal = isDecimal,
            onChange = { onChange(draft.copy(targetMax = it)) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TargetType.unit(formatter: UnitFormatter): String? = when (this) {
    TargetType.NONE -> null
    TargetType.HEART_RATE -> stringResource(R.string.workout_unit_bpm)
    TargetType.POWER -> stringResource(R.string.workout_unit_watt)
    TargetType.SPEED -> formatter.speedUnit
    TargetType.CADENCE -> stringResource(R.string.workout_unit_rpm)
}

/** Fills the range from a zone; without HR max or FTP it says what is missing instead. */
@Composable
private fun ZoneChips(draft: StepDraft, zoneTargets: ZoneTargets, onChange: (StepDraft) -> Unit) {
    val targets = when (draft.targetType) {
        TargetType.HEART_RATE -> zoneTargets.heartRate
        TargetType.POWER -> zoneTargets.power
        TargetType.NONE, TargetType.SPEED, TargetType.CADENCE -> null
    }
    if (targets == null) {
        val hint = when (draft.targetType) {
            TargetType.HEART_RATE -> R.string.workout_zones_need_hr_max
            TargetType.POWER -> R.string.workout_zones_need_ftp
            TargetType.NONE, TargetType.SPEED, TargetType.CADENCE -> return
        }
        Text(
            text = stringResource(hint),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
        )
        return
    }
    ChoiceChips(
        label = stringResource(R.string.workout_zone),
        choices = targets.map { (zone, _) -> Choice<Int?>(zone, stringResource(R.string.workout_zone_chip, zone)) }
            .toImmutableList(),
        selected = targets.firstOrNull { (_, target) -> StepDraft().withRange(target).range == draft.range }?.zone,
        onSelect = { zone -> targets.firstOrNull { it.zone == zone }?.let { onChange(draft.withRange(it.target)) } },
        horizontalPadding = RideCompDimens.none,
        columns = ZONE_COLUMNS,
    )
}

/** Into the neighbouring repeat block, or out of it: dragging only works within one list (2A). */
@Composable
private fun BlockAction(editing: StepEditing, onEvent: (WorkoutEditorUiEvent) -> Unit) {
    val isInBlock = editing.ref?.step != null
    if (!isInBlock && !editing.canJoinBlock) return
    BigButton(
        text = stringResource(if (isInBlock) R.string.workout_leave_block else R.string.workout_join_block),
        onClick = { onEvent(if (isInBlock) StepSheetUiEvent.LeaveBlock else StepSheetUiEvent.JoinBlock) },
        style = BigButtonStyle.TEXT,
        size = BigButtonSize.TERTIARY,
    )
}

@Composable
private fun DigitsField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    isDecimal: Boolean = false,
) {
    RideCompTextField(
        label = label,
        value = value,
        onValueChange = { text ->
            onChange(numberInput(text, isDecimal))
        },
        suffix = suffix,
        keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number,
        modifier = modifier,
    )
}

/** Kept next to the save button, outside the scrolling part, so it is always clear why saving did nothing. */
@Composable
internal fun PinnedErrors(messages: List<String>, modifier: Modifier = Modifier) {
    if (messages.isEmpty()) return
    Text(
        text = messages.joinToString("\n"),
        style = RideCompTheme.typography.caption,
        color = RideCompTheme.colors.danger,
        modifier = modifier
            .padding(vertical = RideCompDimens.spacingS)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun DraftError.message(targetType: TargetType, formatter: UnitFormatter): String = when (this) {
    DraftError.END -> stringResource(
        R.string.workout_error_end,
        formatter.duration(WorkoutConfig.MAX_STEP_DURATION_S * Units.MS_PER_SECOND),
        formatter.distanceWithUnit(WorkoutConfig.MAX_STEP_DISTANCE_M),
    )
    DraftError.TARGET -> {
        val limit = when (targetType) {
            TargetType.HEART_RATE -> WorkoutConfig.MAX_HEART_RATE_BPM.toString()
            TargetType.POWER -> WorkoutConfig.MAX_POWER_W.toString()
            TargetType.CADENCE -> WorkoutConfig.MAX_CADENCE_RPM.toString()
            TargetType.SPEED -> formatter.speed(WorkoutConfig.MAX_SPEED_MPS)
            TargetType.NONE -> ""
        }
        stringResource(R.string.workout_error_target, limit, targetType.unit(formatter).orEmpty())
    }
}

private const val SAVE_WEIGHT = 2f
private const val CHOICE_COLUMNS = 2
private const val ZONE_COLUMNS = 5
private const val TARGET_COLUMNS = 3
