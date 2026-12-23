package com.ridecomp.feature.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.ghost.ComparedSegment
import com.ridecomp.core.engine.ghost.ComparedSplit
import com.ridecomp.core.engine.ghost.DeltaPoint
import com.ridecomp.core.engine.ghost.RideComparison
import com.ridecomp.core.engine.ghost.RidePart
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.usecase.ComparableRides
import com.ridecomp.core.usecase.GhostCandidate
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.model.ComparisonCells
import com.ridecomp.feature.history.model.ComparisonMetric
import com.ridecomp.feature.history.model.Verdict
import com.ridecomp.feature.history.model.compareParts
import com.ridecomp.feature.history.model.deltaText
import com.ridecomp.feature.history.model.shownDeltaMs
import com.ridecomp.feature.history.viewmodel.RideComparisonArgs
import com.ridecomp.feature.history.viewmodel.RideComparisonUiEvent
import com.ridecomp.feature.history.viewmodel.RideComparisonUiState
import com.ridecomp.feature.history.viewmodel.RideComparisonViewModel
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceChips
import com.ridecomp.ui.component.ErrorState
import com.ridecomp.ui.component.MessageState
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.rideDate
import com.ridecomp.ui.util.rideShortDate
import kotlin.math.abs
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Two rides over the same route (T29.2, mockups 9.7 and 9.8); opened from the ride detail. */
@Composable
fun RideComparisonRoute(
    args: RideComparisonArgs,
    onBack: () -> Unit,
    onRideRoute: (routeId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RideComparisonViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RideComparisonScreen(state, viewModel::onEvent, onBack, onRideRoute, modifier)
}

@Composable
fun RideComparisonScreen(
    state: RideComparisonUiState,
    onEvent: (RideComparisonUiEvent) -> Unit,
    onBack: () -> Unit,
    onRideRoute: (routeId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.compare_title),
        subtitle = state.rides?.route?.name,
        onBack = onBack,
        backLabel = stringResource(R.string.detail_back),
    ) {
        val rides = state.rides
        val other = state.other
        val comparison = state.comparison
        when {
            rides != null && other != null && comparison != null ->
                Comparison(state, comparison, rides.ride, other, onEvent)
            rides != null && state.isAlone -> MessageState(
                message = stringResource(R.string.compare_alone),
                detail = stringResource(R.string.compare_alone_detail, rides.route.name),
                actionLabel = stringResource(R.string.compare_ride_again),
                onAction = { onRideRoute(rides.route.id) },
            )
            state.isLoaded -> ErrorState(message = stringResource(R.string.compare_missing))
            // Two long rides take a moment to read on a slow phone.
            else -> MessageState(message = stringResource(R.string.compare_loading))
        }
    }
}

@Composable
private fun Comparison(
    state: RideComparisonUiState,
    comparison: RideComparison,
    ride: GhostCandidate,
    other: GhostCandidate,
    onEvent: (RideComparisonUiEvent) -> Unit,
) {
    val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    val otherLabel = rideShortDate(other.activity.startedAtMs)
    val segmentsTitle = stringResource(R.string.compare_segments)
    val splitsTitle = stringResource(R.string.compare_per_split, format.distanceUnit)
    // Lazy: a long ride has hundreds of splits.
    LazyColumn(
        contentPadding = PaddingValues(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            bottom = RideCompDimens.screenPaddingBottom,
        ),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
                Summary(comparison, ride, other, format)
                DeltaCard(comparison, format)
                MetricChips(state, onEvent)
            }
        }
        table(segmentsTitle, otherLabel, comparison.segments.map { TableLine(it.name, it.own, it.other) }) {
            compareParts(it.own, it.other, state.metric, format)
        }
        table(splitsTitle, otherLabel, comparison.splits.map { TableLine(format.splitLabel(it), it.own, it.other) }) {
            compareParts(it.own, it.other, state.metric, format)
        }
    }
}

/** "4"; the last, shorter part shows where it ends: "42.60". */
private fun UnitFormatter.splitLabel(split: ComparedSplit): String {
    val text = distance(split.endM)
    return if (text.takeLastWhile { it.isDigit() }.all { it == '0' }) text.takeWhile { it.isDigit() } else text
}

@Composable
private fun Summary(comparison: RideComparison, ride: GhostCandidate, other: GhostCandidate, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    val deltaMs = shownDeltaMs(comparison.own.timeMs, comparison.other.timeMs)
    val amount = format.duration(abs(deltaMs))
    RideCompCard {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            RideTotalsColumn(
                stringResource(R.string.compare_this_ride),
                ride,
                comparison.own,
                colors.accent,
                format,
                Modifier.weight(1f),
            )
            RideTotalsColumn(null, other, comparison.other, colors.track, format, Modifier.weight(1f))
        }
        HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = colors.divider)
        Text(
            text = when {
                deltaMs < 0 -> stringResource(R.string.compare_faster, amount)
                deltaMs > 0 -> stringResource(R.string.compare_slower, amount)
                else -> stringResource(R.string.compare_same)
            },
            style = RideCompTheme.typography.bodyStrong,
            color = deltaColor(deltaMs),
        )
        Text(
            text = stringResource(R.string.compare_time_note),
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun RideTotalsColumn(
    label: String?,
    ride: GhostCandidate,
    part: RidePart,
    color: Color,
    format: UnitFormatter,
    modifier: Modifier,
) {
    val colors = RideCompTheme.colors
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.chartLabelGap),
        ) {
            Box(Modifier.size(RideCompDimens.recDotSize).clip(CircleShape).background(color))
            Text(
                text = label ?: stringResource(R.string.compare_other_ride),
                style = RideCompTheme.typography.caption,
                color = colors.textTertiary,
            )
        }
        Text(
            text = rideDate(ride.activity.startedAtMs),
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
        )
        Text(
            text = format.duration(part.timeMs),
            style = RideCompTheme.typography.statValue,
            color = colors.textPrimary,
        )
        val speed = "${format.speed(part.speedMps)} ${format.speedUnit}"
        Text(
            text = part.heartRateBpm?.let { stringResource(R.string.compare_speed_hr, speed, it) } ?: speed,
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun DeltaCard(comparison: RideComparison, format: UnitFormatter) {
    val deltaMs = shownDeltaMs(comparison.own.timeMs, comparison.other.timeMs)
    val shown = format.deltaText(deltaMs)
    val color = deltaColor(deltaMs)
    val title = stringResource(R.string.compare_delta_title)
    val fromM = comparison.deltas.first().alongM
    val toM = comparison.deltas.last().alongM
    RideCompCard {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            Text(
                text = title,
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(text = shown, style = RideCompTheme.typography.bodyStrong, color = color)
        }
        DeltaChart(
            points = comparison.deltas,
            color = color,
            texts = DeltaChartTexts(
                faster = stringResource(R.string.compare_chart_faster),
                slower = stringResource(R.string.compare_chart_slower),
                description = "$title: $shown",
            ),
            labels = listOf(fromM, (fromM + toM) / 2, toM).map { "${format.distance(it)} ${format.distanceUnit}" },
        )
    }
}

@Composable
private fun MetricChips(state: RideComparisonUiState, onEvent: (RideComparisonUiEvent) -> Unit) {
    val choices = buildList {
        add(Choice(ComparisonMetric.TIME, stringResource(R.string.compare_metric_time)))
        add(Choice(ComparisonMetric.SPEED, stringResource(R.string.compare_metric_speed)))
        if (state.hasHeartRate) add(Choice(ComparisonMetric.HEART_RATE, stringResource(R.string.compare_metric_hr)))
    }
    ChoiceChips(
        label = stringResource(R.string.compare_show),
        choices = choices.toImmutableList(),
        selected = state.metric,
        onSelect = { onEvent(RideComparisonUiEvent.ShowMetric(it)) },
        horizontalPadding = RideCompDimens.none,
        columns = choices.size,
    )
}

/** One row of a table before it is formatted for the chosen metric. */
private class TableLine(val label: String, val own: RidePart, val other: RidePart)

/** A card whose rows are items of the list; nothing without [lines]. */
private fun LazyListScope.table(
    title: String,
    otherLabel: String,
    lines: List<TableLine>,
    cells: (TableLine) -> ComparisonCells,
) {
    if (lines.isEmpty()) return
    item {
        val header = ComparisonCells(
            own = stringResource(R.string.compare_this_ride),
            other = otherLabel,
            delta = stringResource(R.string.compare_delta),
            verdict = Verdict.NEUTRAL,
        )
        Box(modifier = Modifier.padding(top = RideCompDimens.blockGap)) {
            TableRow(title, header, isHeader = true, isLast = false)
        }
    }
    itemsIndexed(lines) { index, line ->
        val shown = cells(line)
        val spoken = stringResource(
            R.string.compare_row_spoken,
            line.label,
            shown.own,
            otherLabel,
            shown.other,
            shown.delta,
        )
        TableRow(
            label = line.label,
            cells = shown,
            isLast = index == lines.lastIndex,
            modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        )
    }
}

@Composable
private fun TableRow(
    label: String,
    cells: ComparisonCells,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    isHeader: Boolean = false,
) {
    val colors = RideCompTheme.colors
    val top = if (isHeader) RideCompDimens.cornerRadiusCard else RideCompDimens.none
    val bottom = if (isLast) RideCompDimens.cornerRadiusCard else RideCompDimens.none
    val style = if (isHeader) RideCompTheme.typography.navLabel else RideCompTheme.typography.body
    val color = if (isHeader) colors.textSecondary else colors.textPrimary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(colors.surface)
            .padding(horizontal = RideCompDimens.cardPaddingHorizontal),
    ) {
        Row(
            modifier = Modifier.padding(vertical = RideCompDimens.spacingS),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            Text(text = label, style = style, color = color, modifier = Modifier.weight(LABEL_WEIGHT))
            listOf(cells.own, cells.other).forEach {
                Text(text = it, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
            Text(
                text = cells.delta,
                style = if (isHeader) style else style.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isHeader) color else cells.verdict.color(),
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        if (!isLast) HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = colors.divider)
    }
}

@Composable
private fun Verdict.color(): Color = when (this) {
    Verdict.FASTER -> RideCompTheme.colors.ok
    Verdict.SLOWER -> RideCompTheme.colors.accent
    Verdict.NEUTRAL -> RideCompTheme.colors.textPrimary
}

@Composable
private fun deltaColor(deltaMs: Long): Color = when {
    deltaMs < 0 -> Verdict.FASTER
    deltaMs > 0 -> Verdict.SLOWER
    else -> Verdict.NEUTRAL
}.color()

private const val LABEL_WEIGHT = 1.4f

private const val PREVIEW_STEP_M = 10_650.0
private const val PREVIEW_SPEED_MPS = 7.6
private const val PREVIEW_DAY_MS = 86_400_000L
private const val PREVIEW_START_MS = 1_797_037_200_000L

private fun previewRide(id: Long, movingMs: Long) = GhostCandidate(
    Activity(
        id = id,
        uuid = id.toString(),
        name = "",
        status = ActivityStatus.FINISHED,
        startedAtMs = PREVIEW_START_MS - id * PREVIEW_DAY_MS,
        endedAtMs = null,
        totals = RideTotals(),
        lastCheckpointAtMs = 0,
    ),
    movingMs,
)

private fun previewPart(timeMs: Long, heartRateBpm: Int) = RidePart(timeMs, PREVIEW_SPEED_MPS, heartRateBpm)

private val previewRides = ComparableRides(
    Route(1, "Loop Pagi", null, distanceM = 42_600.0, ascentM = 0.0, createdAtMs = 0),
    previewRide(1, 5_645_000),
    listOf(previewRide(2, 5_560_000)),
)

private val previewComparison = RideComparison(
    own = previewPart(5_645_000, 148),
    other = previewPart(5_560_000, 151),
    deltas = listOf(0L, 9_000L, -6_000L, 30_000L, 85_000L).mapIndexed { i, ms -> DeltaPoint(i * PREVIEW_STEP_M, ms) },
    splits = listOf(
        ComparedSplit(1_000.0, previewPart(140_000, 141), previewPart(136_000, 144)),
        ComparedSplit(2_000.0, previewPart(131_000, 146), previewPart(132_000, 149)),
        ComparedSplit(2_600.0, previewPart(75_000, 150), previewPart(75_000, 150)),
    ),
    segments = listOf(ComparedSegment(1, "Tanjakan Kampung", previewPart(108_000, 166), previewPart(102_000, 171))),
)

@ThemePreviews
@Composable
private fun RideComparisonScreenPreview() {
    RideCompPreview {
        RideComparisonScreen(
            RideComparisonUiState(previewRides, previewRides.others.first(), previewComparison, isLoaded = true),
            onEvent = {},
            onBack = {},
            onRideRoute = {},
        )
    }
}

@ThemePreviews
@Composable
private fun RideComparisonAlonePreview() {
    RideCompPreview {
        RideComparisonScreen(
            RideComparisonUiState(previewRides.copy(others = emptyList()), isLoaded = true),
            onEvent = {},
            onBack = {},
            onRideRoute = {},
        )
    }
}
