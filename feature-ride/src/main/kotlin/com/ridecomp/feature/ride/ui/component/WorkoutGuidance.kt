package com.ridecomp.feature.ride.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.training.WorkoutStatus
import com.ridecomp.core.engine.training.ZoneState
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.model.MetricUnitLabels
import com.ridecomp.feature.ride.model.RideMetric
import com.ridecomp.feature.ride.model.TARGET_RANGE_FRACTION
import com.ridecomp.feature.ride.model.bounds
import com.ridecomp.feature.ride.model.canMeasure
import com.ridecomp.feature.ride.model.format
import com.ridecomp.feature.ride.model.metric
import com.ridecomp.feature.ride.model.range
import com.ridecomp.feature.ride.model.shownTarget
import com.ridecomp.feature.ride.model.stepFraction
import com.ridecomp.feature.ride.model.stepTitle
import com.ridecomp.feature.ride.model.summary
import com.ridecomp.feature.ride.model.targetPosition
import com.ridecomp.feature.ride.model.withFallbacks
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.DataField
import com.ridecomp.ui.component.TagTone
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass

/**
 * "Coming up: Recovery · 1 km" on every page once the running step is about to end (mockup 8.4). No seconds in
 * the text: the page counts them down, and TalkBack would read a changing banner every second.
 */
@Composable
fun WorkoutStepBanner(live: LiveRide, formatter: UnitFormatter, labels: MetricUnitLabels) {
    val status = live.workout?.takeIf { it.isEndingSoon } ?: return
    AlertBanner(
        message = status.next?.step?.let {
            stringResource(R.string.ride_workout_soon, it.summary(formatter, labels, live.canMeasure(it.target)))
        } ?: stringResource(R.string.ride_workout_soon_finish),
        severity = AlertSeverity.ACCENT,
        iconRes = UiR.drawable.ic_bell,
    )
}

/** The running step in one line, on top of the other pages (T23.3b); gone once the workout is done. */
@Composable
fun WorkoutStrip(status: WorkoutStatus, formatter: UnitFormatter, modifier: Modifier = Modifier) {
    if (status.isFinished) return
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Text(
            text = status.stepTitle(),
            style = RideCompTheme.typography.bodyStrong,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        targetLook(status.targetState)?.let { look ->
            Text(text = stringResource(look.labelRes), style = RideCompTheme.typography.dataLabel, color = look.color)
        }
        Text(
            text = status.remainingM?.let { "${formatter.distance(it)} ${formatter.distanceUnit}" }
                ?: formatter.duration(status.remainingMs),
            style = RideCompTheme.typography.statValue,
            color = colors.textPrimary,
        )
    }
}

/**
 * Workout page (T23.3b, mockup 8.4): the running step with what is left of it, the target, three live values with
 * the total left, and the next step. Data rows give way on a short screen or under many banners, then the next step.
 */
@Composable
fun WorkoutPage(live: State<LiveRide>, formatter: UnitFormatter, labels: MetricUnitLabels) {
    val status = live.value.workout ?: return
    val target = live.value.shownTarget()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingXs),
    ) {
        val hasExtras = maxHeight >= RideCompDimens.workoutExtrasMinHeight
        val dataRows = when {
            !hasExtras -> 0
            maxHeight >= RideCompDimens.workoutTwoDataRowsMinHeight -> MAX_DATA_ROWS
            // The "done" card is lower than the step and its target.
            status.isFinished -> if (maxHeight >= RideCompDimens.workoutOneDataRowMinHeight) MAX_DATA_ROWS else 1
            maxHeight >= RideCompDimens.workoutOneDataRowMinHeight -> 1
            else -> 0
        }
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            if (status.isFinished) {
                FinishedCard()
            } else {
                StepCard(status, formatter, Modifier.weight(STEP_WEIGHT))
                if (target != null) TargetCard(target, status, formatter, labels, Modifier.weight(TARGET_WEIGHT))
            }
            DataRows(dataRows, target, live, formatter, labels, Modifier.weight(1f))
            if (!status.isFinished &&
                (hasExtras || target == null)
            ) {
                NextStepRow(status.next?.step, live.value, formatter, labels)
            }
        }
    }
}

@Composable
private fun Modifier.card(background: Color = RideCompTheme.colors.surface): Modifier =
    fillMaxWidth().clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard)).background(background)

@Composable
private fun StepCard(status: WorkoutStatus, formatter: UnitFormatter, modifier: Modifier) {
    val remainingM = status.remainingM
    val isCompact = RideCompTheme.widthClass == WindowWidthClass.COMPACT
    Column(modifier = modifier.card()) {
        DataField(
            label = status.stepTitle(),
            value = if (remainingM != null) formatter.distance(remainingM) else formatter.duration(status.remainingMs),
            tag = if (remainingM != null) {
                stringResource(R.string.ride_workout_remaining_unit, formatter.distanceUnit)
            } else {
                stringResource(R.string.ride_workout_remaining)
            },
            isHero = !isCompact,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .padding(
                    start = RideCompDimens.spacingM,
                    end = RideCompDimens.spacingM,
                    bottom = RideCompDimens.spacingSm,
                )
                .fillMaxWidth()
                .height(RideCompDimens.storageBarHeight)
                .clip(RoundedCornerShape(RideCompDimens.storageBarHeight))
                .background(RideCompTheme.colors.divider),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(status.stepFraction())
                    .fillMaxHeight()
                    .background(RideCompTheme.colors.accent),
            )
        }
    }
}

/** How the rider is doing against the target; the words say it too, not only the color. */
private class TargetLook(val labelRes: Int, val tone: TagTone, val color: Color)

/** Null while it can't be told (no reading, or standing still). */
@Composable
private fun targetLook(state: ZoneState): TargetLook? = when (state) {
    ZoneState.IN -> TargetLook(R.string.ride_workout_on_target, TagTone.OK, RideCompTheme.colors.ok)
    ZoneState.BELOW -> TargetLook(R.string.ride_workout_below, TagTone.INFO, RideCompTheme.colors.track)
    ZoneState.ABOVE -> TargetLook(R.string.ride_workout_above, TagTone.ACCENT, RideCompTheme.colors.accent)
    ZoneState.UNKNOWN -> null
}

@Composable
private fun TargetCard(
    target: StepTarget,
    status: WorkoutStatus,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    modifier: Modifier,
) {
    val metric = target.metric() ?: return
    val colors = RideCompTheme.colors
    val look = targetLook(status.targetState)
    val range = target.range(formatter, labels).orEmpty()
    val isCompact = RideCompTheme.widthClass == WindowWidthClass.COMPACT
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    Column(
        modifier = modifier
            .card(if (status.targetState == ZoneState.IN) colors.okTint else colors.surface)
            .border(RideCompDimens.borderSelected, look?.color ?: colors.divider, shape),
    ) {
        DataField(
            // On a narrow screen the range must stay whole; its unit still tells what it measures.
            label = if (isCompact) {
                stringResource(R.string.ride_workout_target_short, range)
            } else {
                stringResource(R.string.ride_workout_target, stringResource(metric.labelRes), range)
            },
            value = target.format(status.targetValue, formatter),
            tag = look?.let { stringResource(it.labelRes) },
            tagTone = look?.tone ?: TagTone.NORMAL,
            isHero = !isCompact,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        TargetScale(target, status.targetValue, look?.color ?: colors.indicatorInactive)
    }
}

/** The target range in the middle of a bar, with a marker where the rider is. Decorative: the field says it. */
@Composable
private fun TargetScale(target: StepTarget, value: Double?, rangeColor: Color) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.workoutTargetScaleHeight)
    Box(
        modifier = Modifier
            .padding(start = RideCompDimens.spacingM, end = RideCompDimens.spacingM, bottom = RideCompDimens.spacingSm)
            .fillMaxWidth()
            .height(RideCompDimens.workoutTargetScaleHeight)
            .clip(shape)
            .background(colors.divider),
    ) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(TARGET_RANGE_FRACTION)
                .fillMaxHeight()
                .background(rangeColor.copy(alpha = RANGE_ALPHA)),
        )
        val (low, high) = target.bounds() ?: return@Box
        if (value != null) {
            // Alignment bias runs from -1 (left) to 1 (right).
            Box(
                Modifier
                    .align(BiasAlignment(horizontalBias = targetPosition(value, low, high) * 2 - 1, verticalBias = 0f))
                    .width(RideCompDimens.workoutTargetMarkerWidth)
                    .fillMaxHeight()
                    .background(colors.textPrimary),
            )
        }
    }
}

/** Heart rate, cadence and speed; the one the target card already shows makes room for the distance. */
@Composable
private fun DataRows(
    rows: Int,
    target: StepTarget?,
    live: State<LiveRide>,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    modifier: Modifier,
) {
    val sensorsInUse = live.value.sensors.snapshot.states.keys
    val isFinished = live.value.workout?.isFinished == true
    // The total left takes the fourth cell while there is one; null marks it.
    val cells: List<RideMetric?> = remember(target, sensorsInUse, isFinished) {
        val metrics = PAGE_METRICS.filter { it != target?.metric() }.withFallbacks(sensorsInUse)
        if (isFinished) metrics else metrics.take(PAGE_METRIC_COUNT) + null
    }
    // Speed and distance come last: they stay when a finished workout leaves room for one row.
    val lines = cells.chunked(COLUMNS)
    (if (isFinished) lines.takeLast(rows) else lines.take(rows)).forEach { row ->
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            row.forEach { metric ->
                val cell = Modifier.weight(1f).fillMaxHeight().card()
                if (metric != null) {
                    RideField(live, metric, formatter, labels, cell)
                } else {
                    TotalField(live.value.workout, formatter, cell)
                }
            }
        }
    }
}

/** Time left of the whole workout, plus the distance of its distance steps; those alone show the distance. */
@Composable
private fun TotalField(status: WorkoutStatus?, formatter: UnitFormatter, modifier: Modifier) {
    val timeMs = status?.totalRemainingMs ?: 0L
    val distanceM = status?.totalRemainingM ?: 0.0
    val isDistanceOnly = timeMs == 0L && distanceM > 0.0
    DataField(
        label = stringResource(R.string.ride_workout_total),
        value = if (isDistanceOnly) formatter.distance(distanceM) else formatter.duration(timeMs),
        unit = when {
            isDistanceOnly -> formatter.distanceUnit
            distanceM > 0.0 -> stringResource(
                R.string.ride_workout_total_more,
                "${formatter.distance(distanceM)} ${formatter.distanceUnit}",
            )
            else -> null
        },
        modifier = modifier,
    )
}

@Composable
private fun NextStepRow(next: WorkoutStep?, live: LiveRide, formatter: UnitFormatter, labels: MetricUnitLabels) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .card()
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.cardGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
    ) {
        Text(
            text = stringResource(R.string.ride_workout_next),
            style = RideCompTheme.typography.dataLabel,
            color = colors.textSecondary,
        )
        Text(
            text = next?.summary(formatter, labels, live.canMeasure(next.target))
                ?: stringResource(R.string.ride_workout_next_finish),
            style = RideCompTheme.typography.bodyStrong,
            color = colors.textPrimary,
            maxLines = NEXT_STEP_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FinishedCard() {
    val colors = RideCompTheme.colors
    Column(
        modifier = Modifier.card(colors.okTint).padding(RideCompDimens.spacingM),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        Text(
            text = stringResource(R.string.ride_workout_done),
            style = RideCompTheme.typography.screenTitle,
            color = colors.ok,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.ride_workout_done_detail),
            style = RideCompTheme.typography.body,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

private val PAGE_METRICS =
    listOf(RideMetric.HEART_RATE, RideMetric.CADENCE, RideMetric.SPEED, RideMetric.DISTANCE)
private const val PAGE_METRIC_COUNT = 3
private const val COLUMNS = 2
private const val MAX_DATA_ROWS = 2
private const val NEXT_STEP_MAX_LINES = 2
private const val STEP_WEIGHT = 1.6f
private const val TARGET_WEIGHT = 1.4f
private const val RANGE_ALPHA = 0.45f

private val previewStep =
    FlatStep(WorkoutStep(StepKind.WORK, StepEnd.Time(240), StepTarget.Speed(8.0, 9.0)), round = 1, rounds = 2)
private val previewStatus = WorkoutStatus(
    name = "Tempo",
    stepIndex = 2,
    stepCount = 6,
    step = previewStep,
    next = FlatStep(WorkoutStep(StepKind.RECOVERY, StepEnd.Distance(1_000.0), StepTarget.Cadence(85, 95))),
    remainingMs = 10_000,
    isEndingSoon = true,
    totalRemainingMs = 2_200_000,
    totalRemainingM = 1_000.0,
    targetValue = 8.4,
    targetState = ZoneState.IN,
)

@Composable
private fun WorkoutPreview(status: WorkoutStatus) {
    val formatter = UnitFormatter(UnitSystem.METRIC)
    val live = remember { mutableStateOf(LiveRide(status = RideStatus.RECORDING, speedMps = 8.4, workout = status)) }
    val labels = rememberMetricUnitLabels()
    RideCompPreview {
        Column(modifier = Modifier.height(RideCompDimens.previewPageHeight)) {
            WorkoutStepBanner(live.value, formatter, labels)
            WorkoutStrip(status, formatter)
            WorkoutPage(live, formatter, labels)
        }
    }
}

@ThemePreviews
@Composable
private fun WorkoutPagePreview() = WorkoutPreview(previewStatus)

/** Far below the target. */
@ThemePreviews
@Composable
private fun WorkoutPageBelowPreview() =
    WorkoutPreview(previewStatus.copy(isEndingSoon = false, targetValue = 5.0, targetState = ZoneState.BELOW))

/** No power meter: the target is hidden, the step still runs (D-191). */
@ThemePreviews
@Composable
private fun WorkoutPageNoSensorPreview() = WorkoutPreview(
    previewStatus.copy(
        step = previewStep.copy(step = previewStep.step.copy(target = StepTarget.Power(230, 250))),
        targetValue = null,
        targetState = ZoneState.UNKNOWN,
    ),
)

@ThemePreviews
@Composable
private fun WorkoutPageFinishedPreview() = WorkoutPreview(WorkoutStatus(name = "Tempo", stepIndex = 6, stepCount = 6))
