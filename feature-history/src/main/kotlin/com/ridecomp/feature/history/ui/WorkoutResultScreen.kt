package com.ridecomp.feature.history.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.training.ZoneState
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.usecase.TargetSeconds
import com.ridecomp.core.usecase.WorkoutResult
import com.ridecomp.core.usecase.WorkoutStepOutcome
import com.ridecomp.core.usecase.WorkoutStepResult
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.WorkoutResultUiState
import com.ridecomp.feature.history.viewmodel.WorkoutResultViewModel
import com.ridecomp.ui.component.ErrorState
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** The workout of a ride, plan against actual (T23.4, mockup 8.5); opened from the ride detail. */
@Composable
fun WorkoutResultRoute(
    activityId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutResultViewModel = koinViewModel { parametersOf(activityId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WorkoutResultScreen(state, onBack, modifier)
}

@Composable
fun WorkoutResultScreen(state: WorkoutResultUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.workout_result_title),
        onBack = onBack,
        backLabel = stringResource(R.string.detail_back),
    ) {
        val result = state.result
        if (result != null) {
            val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
            // A workout has at most 50 steps (WorkoutConfig.MAX_STEPS): no lazy list needed.
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
                    .padding(bottom = RideCompDimens.screenPaddingBottom),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
            ) {
                ResultSummary(result, state.activity, format)
                SectionHeader(
                    stringResource(R.string.workout_result_per_step),
                    horizontalPadding = RideCompDimens.none,
                )
                StepTable(result, format)
                Legend()
            }
        } else if (state.isLoaded) {
            ErrorState(message = stringResource(R.string.workout_result_missing))
        }
    }
}

/** The way into the result from the ride detail: "Workout result · 82% of the time in the target". */
@Composable
internal fun WorkoutResultCard(result: WorkoutResult, onClick: () -> Unit) {
    ListCard {
        ListCardRow(
            title = stringResource(R.string.workout_result_title),
            subtitle = listOf(
                result.seconds.percent?.let { stringResource(R.string.workout_result_card_percent, it) }
                    ?: stringResource(R.string.workout_result_no_target),
                result.stepsDone(),
            ).joinToString(SEPARATOR),
            onClick = onClick,
            hasDivider = false,
        )
    }
}

@Composable
private fun ResultSummary(result: WorkoutResult, activity: Activity?, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    RideCompCard {
        Text(text = result.name, style = RideCompTheme.typography.cardTitle, color = colors.textPrimary)
        activity?.let {
            Text(
                text = it.summary(format),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
        val percent = result.seconds.percent
        if (percent == null) {
            Text(
                text = stringResource(R.string.workout_result_no_target),
                style = RideCompTheme.typography.body,
                color = colors.textSecondary,
            )
        } else {
            val color = result.seconds.state.color()
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
            ) {
                Text(
                    text = stringResource(R.string.workout_result_percent, percent),
                    style = RideCompTheme.typography.display,
                    color = color,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = stringResource(R.string.workout_result_in_target),
                    style = RideCompTheme.typography.body,
                    color = colors.textSecondary,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            ShareBar(fraction = (percent / Units.PERCENT).toFloat(), color = color)
        }
        Text(text = result.stepsDone(), style = RideCompTheme.typography.caption, color = colors.textSecondary)
    }
}

@Composable
private fun WorkoutResult.stepsDone(): String =
    stringResource(R.string.workout_result_steps_done, doneCount, steps.size)

@Composable
private fun ShareBar(fraction: Float, color: Color) {
    val shape = RoundedCornerShape(RideCompDimens.zoneBarHeight / 2)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(RideCompDimens.zoneBarHeight)
            .clip(shape)
            .background(RideCompTheme.colors.surfaceRaised),
    ) {
        Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(shape).background(color))
    }
}

@Composable
private fun StepTable(result: WorkoutResult, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    ListCard {
        // Every row reads its own columns aloud.
        TableRow(modifier = Modifier.clearAndSetSemantics {}) {
            HeaderCell(R.string.workout_result_col_step, Modifier.weight(STEP_WEIGHT))
            HeaderCell(R.string.workout_result_col_target, Modifier.weight(TARGET_WEIGHT))
            HeaderCell(R.string.workout_result_col_actual, Modifier.weight(ACTUAL_WEIGHT))
            HeaderCell(R.string.workout_result_col_fit, Modifier.width(RideCompDimens.zonePercentWidth), TextAlign.End)
        }
        result.steps.forEach { step ->
            HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = colors.divider)
            StepRow(step, format)
        }
    }
}

@Composable
private fun StepRow(step: WorkoutStepResult, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    val target = step.flat.step.target
    val name = step.flat.title()
    val planned = step.flat.step.end.label(format)
    val outcome = step.outcome.labelRes()?.let { stringResource(it) }
    val range = target.range(format)
    val actual = step.actual?.let { "${target.format(it, format)} ${target.unit(format)}" }
    val percent = step.seconds.percent?.let { stringResource(R.string.workout_result_percent, it) }
    val spoken = listOfNotNull(
        "$name, $planned",
        outcome,
        range?.let { "${stringResource(R.string.workout_result_col_target)} $it" },
        actual?.let { "${stringResource(R.string.workout_result_col_actual)} $it" },
        percent?.let { "$it ${stringResource(R.string.workout_result_in_target)}" },
        step.seconds.state.labelRes()?.let { stringResource(it) },
    ).joinToString()
    TableRow(modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Column(modifier = Modifier.weight(STEP_WEIGHT)) {
            Text(text = name, style = typography.chipCompact, color = colors.textPrimary)
            Text(text = planned, style = typography.caption, color = colors.textSecondary)
            outcome?.let { Text(text = it, style = typography.caption, color = colors.textSecondary) }
        }
        Text(
            text = range?.unbrokenUnit() ?: NOTHING,
            style = typography.caption,
            color = colors.textSecondary,
            modifier = Modifier.weight(TARGET_WEIGHT),
        )
        Text(
            text = actual?.unbrokenUnit() ?: NOTHING,
            style = typography.caption,
            color = if (actual == null) colors.textSecondary else colors.textPrimary,
            modifier = Modifier.weight(ACTUAL_WEIGHT),
        )
        Text(
            text = percent ?: NOTHING,
            style = typography.chipCompact,
            color = step.seconds.state.color(),
            textAlign = TextAlign.End,
            modifier = Modifier.width(RideCompDimens.zonePercentWidth),
        )
    }
}

@Composable
private fun TableRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RideCompDimens.cardPaddingHorizontal, vertical = RideCompDimens.cardGap),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun HeaderCell(@StringRes text: Int, modifier: Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text = stringResource(text).uppercase(),
        style = RideCompTheme.typography.navLabel,
        color = RideCompTheme.colors.textSecondary,
        textAlign = textAlign,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingM)) {
        listOf(ZoneState.IN, ZoneState.ABOVE, ZoneState.BELOW).forEach { state ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.chartLabelGap),
            ) {
                Box(Modifier.size(RideCompDimens.recDotSize).clip(CircleShape).background(state.color()))
                state.labelRes()?.let {
                    Text(
                        text = stringResource(it),
                        style = RideCompTheme.typography.caption,
                        color = RideCompTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoneState.color(): Color = when (this) {
    ZoneState.IN -> RideCompTheme.colors.ok
    ZoneState.ABOVE -> RideCompTheme.colors.warnText
    ZoneState.BELOW -> RideCompTheme.colors.track
    ZoneState.UNKNOWN -> RideCompTheme.colors.textSecondary
}

@StringRes
private fun ZoneState.labelRes(): Int? = when (this) {
    ZoneState.IN -> R.string.workout_result_legend_in
    ZoneState.ABOVE -> R.string.workout_result_legend_above
    ZoneState.BELOW -> R.string.workout_result_legend_below
    ZoneState.UNKNOWN -> null
}

@StringRes
private fun WorkoutStepOutcome.labelRes(): Int? = when (this) {
    WorkoutStepOutcome.DONE -> null
    WorkoutStepOutcome.SKIPPED -> R.string.workout_result_skipped
    WorkoutStepOutcome.ENDED_EARLY -> R.string.workout_result_ended_early
    WorkoutStepOutcome.NOT_RIDDEN -> R.string.workout_result_not_ridden
}

/** "Work 2": numbered only inside a repeat block. */
@Composable
private fun FlatStep.title(): String {
    val kind = stringResource(
        when (step.kind) {
            StepKind.WARMUP -> R.string.workout_result_kind_warmup
            StepKind.WORK -> R.string.workout_result_kind_work
            StepKind.RECOVERY -> R.string.workout_result_kind_recovery
            StepKind.COOLDOWN -> R.string.workout_result_kind_cooldown
        },
    )
    return round?.let { stringResource(R.string.workout_result_step_round, kind, it) } ?: kind
}

private fun StepEnd.label(format: UnitFormatter): String = when (this) {
    is StepEnd.Time -> format.duration(durationS * Units.MS_PER_SECOND)
    is StepEnd.Distance -> "${format.plannedDistance(distanceM)} ${format.distanceUnit}"
}

@Composable
private fun StepTarget.range(format: UnitFormatter): String? {
    val (low, high) = when (this) {
        StepTarget.None -> return null
        is StepTarget.HeartRate -> minBpm.toDouble() to maxBpm.toDouble()
        is StepTarget.Power -> minW.toDouble() to maxW.toDouble()
        is StepTarget.Speed -> minMps to maxMps
        is StepTarget.Cadence -> minRpm.toDouble() to maxRpm.toDouble()
    }
    return stringResource(R.string.workout_result_range, format(low, format), format(high, format), unit(format))
}

@Composable
private fun StepTarget.unit(format: UnitFormatter): String = when (this) {
    StepTarget.None -> ""
    is StepTarget.HeartRate -> stringResource(R.string.detail_unit_bpm)
    is StepTarget.Power -> stringResource(R.string.detail_unit_watt)
    is StepTarget.Speed -> format.speedUnit
    is StepTarget.Cadence -> stringResource(R.string.detail_unit_rpm)
}

private fun StepTarget.format(value: Double, format: UnitFormatter): String =
    if (this is StepTarget.Speed) format.speed(value) else format.integer(value.roundToInt())

/** "Dec 22, 2026 · 1:12:05 · 38.4 km". */
private fun Activity.summary(format: UnitFormatter): String = listOf(
    DateTimeFormatter.ofLocalizedDate(
        FormatStyle.MEDIUM,
    ).format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault())),
    format.duration(totals.movingS * Units.MS_PER_SECOND),
    "${format.distance(totals.distanceM)} ${format.distanceUnit}",
).joinToString(SEPARATOR)

/** Keeps "km/h" on one line in a narrow column (word joiner after the slash). */
private fun String.unbrokenUnit(): String = replace("/", "/\u2060")

private const val SEPARATOR = " · "
private const val NOTHING = "—"
private const val STEP_WEIGHT = 1.3f
private const val TARGET_WEIGHT = 1.1f
private const val ACTUAL_WEIGHT = 0.9f

private const val PREVIEW_STEP_S = 1_200L

private fun previewStep(
    kind: StepKind,
    target: StepTarget,
    actual: Double?,
    seconds: TargetSeconds,
    outcome: WorkoutStepOutcome = WorkoutStepOutcome.DONE,
) = WorkoutStepResult(FlatStep(WorkoutStep(kind, StepEnd.Time(PREVIEW_STEP_S), target)), outcome, actual, seconds)

private val previewResult = WorkoutResult(
    name = "Tempo Minggu pagi",
    steps = listOf(
        previewStep(StepKind.WARMUP, StepTarget.HeartRate(100, 130), 128.0, TargetSeconds(2, 96, 2)),
        previewStep(StepKind.WORK, StepTarget.Power(230, 250), 256.0, TargetSeconds(9, 61, 30)),
        previewStep(
            StepKind.RECOVERY,
            StepTarget.Cadence(85, 95),
            82.0,
            TargetSeconds(40, 54, 6),
            WorkoutStepOutcome.SKIPPED,
        ),
        previewStep(StepKind.COOLDOWN, StepTarget.None, null, TargetSeconds(), WorkoutStepOutcome.NOT_RIDDEN),
    ),
)

@ThemePreviews
@Composable
private fun WorkoutResultScreenPreview() {
    RideCompPreview {
        WorkoutResultScreen(
            WorkoutResultUiState(
                activity = Activity(
                    id = 1,
                    uuid = "",
                    name = "",
                    status = ActivityStatus.FINISHED,
                    startedAtMs = 0,
                    endedAtMs = null,
                    totals = RideTotals(distanceM = 38_400.0, movingS = 4_325),
                    lastCheckpointAtMs = 0,
                ),
                result = previewResult,
                isLoaded = true,
            ),
            onBack = {},
        )
    }
}

@ThemePreviews
@Composable
private fun WorkoutResultCardPreview() {
    RideCompPreview { WorkoutResultCard(previewResult, onClick = {}) }
}
