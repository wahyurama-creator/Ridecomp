package com.ridecomp.feature.training.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.usecase.BuiltInWorkouts
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.WorkoutSuggestion
import com.ridecomp.core.usecase.WorkoutSummary
import com.ridecomp.core.usecase.zone
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.model.color
import com.ridecomp.feature.training.model.summary
import com.ridecomp.feature.training.model.titleRes
import com.ridecomp.feature.training.viewmodel.WorkoutTemplate
import com.ridecomp.feature.training.viewmodel.WorkoutsEffect
import com.ridecomp.feature.training.viewmodel.WorkoutsUiEvent
import com.ridecomp.feature.training.viewmodel.WorkoutsUiState
import com.ridecomp.feature.training.viewmodel.WorkoutsViewModel
import com.ridecomp.feature.training.viewmodel.ZoneReference
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.CardTone
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel

/** Entry on the Training tab to the workout list (T23.2b). */
@Composable
fun WorkoutsEntryCard(onOpen: () -> Unit) {
    RideCompCard(onClick = onOpen) {
        Text(
            text = stringResource(R.string.workouts_title),
            style = RideCompTheme.typography.cardTitle,
            color = RideCompTheme.colors.textPrimary,
        )
        Text(
            text = stringResource(R.string.workouts_entry_body),
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textSecondary,
        )
    }
}

@Composable
fun WorkoutsRoute(
    onOpenWorkout: (Long) -> Unit,
    onOpenTemplate: (BuiltInWorkout) -> Unit,
    onCreate: () -> Unit,
    onRide: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(WorkoutsUiEvent.Refresh)
        onPauseOrDispose {}
    }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is WorkoutsEffect.Ride -> onRide(effect.workoutId)
        }
    }
    WorkoutsScreen(
        state = state,
        onOpenWorkout = onOpenWorkout,
        onOpenTemplate = onOpenTemplate,
        onCreate = onCreate,
        onBack = onBack,
        modifier = modifier,
        onRideTemplate = { template, name -> viewModel.onEvent(WorkoutsUiEvent.RideTemplate(template, name)) },
    )
}

/** The coach's suggestion, own workouts, templates, and "create" pinned at the bottom (mockup 8.1). */
@Composable
fun WorkoutsScreen(
    state: WorkoutsUiState,
    onOpenWorkout: (Long) -> Unit,
    onOpenTemplate: (BuiltInWorkout) -> Unit,
    onCreate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRideTemplate: (BuiltInWorkout, name: String) -> Unit = { _, _ -> },
) {
    val formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.workouts_title),
        onBack = onBack,
        backLabel = stringResource(R.string.plans_back),
    ) {
        if (!state.isLoaded) return@ScreenScaffold
        WorkoutList(state, formatter, onOpenWorkout, onOpenTemplate, onRideTemplate, Modifier.weight(1f))
        BigButton(
            text = stringResource(R.string.workouts_create),
            onClick = onCreate,
            style = BigButtonStyle.OUTLINE,
            size = BigButtonSize.TERTIARY,
            iconRes = UiR.drawable.ic_plus,
            modifier = Modifier.padding(
                horizontal = RideCompDimens.screenPaddingHorizontal,
                vertical = RideCompDimens.spacingSm,
            ),
        )
    }
}

@Composable
private fun WorkoutList(
    state: WorkoutsUiState,
    formatter: UnitFormatter,
    onOpenWorkout: (Long) -> Unit,
    onOpenTemplate: (BuiltInWorkout) -> Unit,
    onRideTemplate: (BuiltInWorkout, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.padding(horizontal = RideCompDimens.screenPaddingHorizontal),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        state.suggestion?.let { suggestion ->
            item {
                SuggestionCard(
                    suggestion = suggestion,
                    onClick = { onOpenTemplate(suggestion.template) },
                    onRide = { onRideTemplate(suggestion.template, it) },
                )
            }
        }
        item { SectionHeader(stringResource(R.string.workouts_mine), horizontalPadding = RideCompDimens.none) }
        if (state.workouts.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.workouts_empty),
                    style = RideCompTheme.typography.body,
                    color = RideCompTheme.colors.textSecondary,
                )
            }
        }
        items(state.workouts, key = { it.workout.id }) { summary ->
            val workout = summary.workout
            WorkoutCard(workout.name, summary, state.zones, formatter, onClick = { onOpenWorkout(workout.id) })
        }
        item { SectionHeader(stringResource(R.string.workouts_templates), horizontalPadding = RideCompDimens.none) }
        items(state.templates, key = { it.template.name }) { (template, summary) ->
            WorkoutCard(
                name = stringResource(template.titleRes()),
                summary = summary,
                zones = state.zones,
                formatter = formatter,
                onClick = { onOpenTemplate(template) },
            )
        }
    }
}

/** Tap opens the template; the button rides it. */
@Composable
private fun SuggestionCard(suggestion: WorkoutSuggestion, onClick: () -> Unit, onRide: (name: String) -> Unit) {
    val name = stringResource(suggestion.template.titleRes())
    RideCompCard(tone = CardTone.ACCENT, onClick = onClick) {
        Text(
            text = stringResource(R.string.workouts_suggestion_label).uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = RideCompTheme.colors.accent,
        )
        Text(
            text = name,
            style = RideCompTheme.typography.cardTitle,
            color = RideCompTheme.colors.textPrimary,
        )
        Text(
            text = stringResource(
                R.string.workouts_suggestion_body,
                suggestion.targetDurationS / Units.SECONDS_PER_MINUTE.toInt(),
            ),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
        )
        BigButton(
            text = stringResource(R.string.workout_ride),
            onClick = { onRide(name) },
            size = BigButtonSize.TERTIARY,
        )
    }
}

@Composable
private fun WorkoutCard(
    name: String,
    summary: WorkoutSummary,
    zones: ZoneReference,
    formatter: UnitFormatter,
    onClick: () -> Unit,
) {
    RideCompCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            Text(
                text = name,
                style = RideCompTheme.typography.cardTitle,
                color = RideCompTheme.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = summary.totals.summary(formatter),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
        StepStrip(summary.steps, zones)
    }
}

/** The steps as bars: as wide as they last, as high as they are hard. One canvas, decorative. */
@Composable
private fun StepStrip(steps: List<WorkoutStep>, zones: ZoneReference) {
    val colors = RideCompTheme.colors
    val bars = remember(steps, zones, colors) {
        steps.map { Triple(it.stripSeconds(), it.stripHeight(zones), it.color(colors, zones)) }
    }
    Canvas(modifier = Modifier.fillMaxWidth().height(RideCompDimens.workoutStripHeight)) {
        val gap = RideCompDimens.workoutStripGap.toPx()
        val totalSeconds = bars.sumOf { it.first }
        val available = size.width - gap * (bars.size - 1)
        if (totalSeconds <= 0.0 || available <= 0f) return@Canvas
        var x = 0f
        bars.forEach { (seconds, heightFraction, color) ->
            val width = (available * seconds / totalSeconds).toFloat()
            val height = size.height * heightFraction
            drawRoundRect(color, Offset(x, size.height - height), Size(width, height), CornerRadius(gap))
            x += width + gap
        }
    }
}

/** Distance steps get a width as if ridden at an easy pace; only for the drawing. */
private fun WorkoutStep.stripSeconds(): Double = when (val stepEnd = end) {
    is StepEnd.Time -> stepEnd.durationS.toDouble()
    is StepEnd.Distance -> stepEnd.distanceM / STRIP_SPEED_MPS
}

private fun WorkoutStep.stripHeight(zones: ZoneReference): Float = when (kind) {
    StepKind.WARMUP -> STRIP_WARMUP
    StepKind.RECOVERY, StepKind.COOLDOWN -> STRIP_EASY
    StepKind.WORK -> target.zone(zones.hrMaxBpm, zones.ftpW)
        ?.let { (STRIP_EASY + it * STRIP_PER_ZONE).coerceAtMost(1f) } ?: STRIP_WORK
}

private const val STRIP_SPEED_MPS = 7.0
private const val STRIP_WARMUP = 0.4f
private const val STRIP_EASY = 0.3f
private const val STRIP_WORK = 0.6f
private const val STRIP_PER_ZONE = 0.14f

@ThemePreviews
@Composable
private fun WorkoutsPreview() {
    val zones = ZoneReference(hrMaxBpm = 190, ftpW = 250)
    val templates = BuiltInWorkout.entries.map {
        WorkoutTemplate(it, SummarizeWorkoutUseCase()(BuiltInWorkouts.workout(it, zones.hrMaxBpm, zones.ftpW)))
    }
    RideCompPreview {
        WorkoutsScreen(
            state = WorkoutsUiState(
                workouts = persistentListOf(
                    templates[1].summary.run {
                        copy(workout.copy(id = 1, name = "Tempo Minggu pagi"))
                    },
                ),
                templates = templates.toImmutableList(),
                suggestion = WorkoutSuggestion(BuiltInWorkout.VO2_4X4, targetDurationS = 3_300),
                zones = zones,
                isLoaded = true,
            ),
            onOpenWorkout = {},
            onOpenTemplate = {},
            onCreate = {},
            onBack = {},
        )
    }
}

@ThemePreviews
@Composable
private fun WorkoutsEmptyPreview() {
    val templates = BuiltInWorkout.entries.map {
        WorkoutTemplate(it, SummarizeWorkoutUseCase()(BuiltInWorkouts.workout(it, null, null)))
    }
    RideCompPreview {
        WorkoutsScreen(
            state = WorkoutsUiState(templates = templates.toImmutableList(), isLoaded = true),
            onOpenWorkout = {},
            onOpenTemplate = {},
            onCreate = {},
            onBack = {},
        )
    }
}
