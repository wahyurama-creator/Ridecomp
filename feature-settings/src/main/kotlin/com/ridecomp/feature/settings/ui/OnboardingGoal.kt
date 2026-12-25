package com.ridecomp.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ridecomp.core.engine.training.DailyPlanDecision
import com.ridecomp.core.engine.training.SampleWeek
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.component.ArtBox
import com.ridecomp.ui.component.FutureDatePicker
import com.ridecomp.ui.component.SetupStep
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** The training goal, with a sample week that changes with it (T10.16). An event asks for its date first. */
@Composable
internal fun GoalStep(
    goal: TrainingGoalType,
    eventDateMs: Long?,
    onPick: (TrainingGoalType, Long?) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isDateOpen by rememberSaveable { mutableStateOf(false) }
    SetupStep(
        title = stringResource(R.string.onboarding_goal_title),
        text = stringResource(R.string.onboarding_goal_text),
        buttonText = stringResource(R.string.onboarding_next),
        onButton = onNext,
        modifier = modifier,
        art = { WeekArt(goal) },
    ) {
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        ) {
            GOALS.chunked(GOAL_COLUMNS).forEach { row ->
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
                ) {
                    row.forEach { option ->
                        GoalCard(option, option.goal == goal, eventDateMs) {
                            if (option.goal == TrainingGoalType.EVENT_PREP) {
                                isDateOpen = true
                            } else {
                                onPick(option.goal, null)
                            }
                        }
                    }
                }
            }
        }
    }
    if (isDateOpen) {
        FutureDatePicker(
            initialMs = eventDateMs,
            confirmLabel = stringResource(R.string.onboarding_goal_date_confirm),
            onPick = {
                isDateOpen = false
                onPick(TrainingGoalType.EVENT_PREP, it)
            },
            onDismiss = { isDateOpen = false },
        )
    }
}

private class GoalOption(
    val goal: TrainingGoalType,
    @param:StringRes val titleRes: Int,
    @param:StringRes val hintRes: Int,
)

private val GOALS = listOf(
    GoalOption(TrainingGoalType.ENDURANCE, R.string.onboarding_goal_endurance, R.string.onboarding_goal_endurance_hint),
    GoalOption(
        TrainingGoalType.PERFORMANCE,
        R.string.onboarding_goal_performance,
        R.string.onboarding_goal_performance_hint,
    ),
    GoalOption(
        TrainingGoalType.WEIGHT_LOSS,
        R.string.onboarding_goal_weight_loss,
        R.string.onboarding_goal_weight_loss_hint,
    ),
    GoalOption(TrainingGoalType.EVENT_PREP, R.string.onboarding_goal_event, R.string.onboarding_goal_event_hint),
)
private const val GOAL_COLUMNS = 2

@Composable
private fun RowScope.GoalCard(option: GoalOption, isSelected: Boolean, eventDateMs: Long?, onClick: () -> Unit) {
    val hint = stringResource(option.hintRes)
    val locale = appLocale()
    val text = if (option.goal == TrainingGoalType.EVENT_PREP && eventDateMs != null) {
        remember(eventDateMs, locale) {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)
                .format(Instant.ofEpochMilli(eventDateMs).atZone(ZoneOffset.UTC))
        }
    } else {
        hint
    }
    ChoiceCard(isSelected, onClick, Modifier.weight(1f).fillMaxHeight()) {
        Column(modifier = Modifier.padding(horizontal = RideCompDimens.spacingXs)) {
            Text(
                text = stringResource(option.titleRes),
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.textPrimary,
            )
            Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textTertiary)
        }
    }
}

/** Seven bars that grow, shrink and change colour with the goal; the minutes count along. */
@Composable
private fun WeekArt(goal: TrainingGoalType) {
    val colors = RideCompTheme.colors
    val week = remember(goal) { SampleWeek.of(goal) }
    ArtBox(RideCompDimens.weekArtHeight, stringResource(R.string.onboarding_goal_art)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(RideCompDimens.spacingM),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Crossfade(targetState = goal == TrainingGoalType.EVENT_PREP, label = "weekTitle") { isEvent ->
                Text(
                    text = stringResource(
                        if (isEvent) R.string.onboarding_goal_week_event else R.string.onboarding_goal_week,
                    ),
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textTertiary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(RideCompDimens.weekChartHeight),
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
                verticalAlignment = Alignment.Bottom,
            ) {
                week.forEachIndexed { index, day -> DayBar(DayOfWeek.entries[index], day) }
            }
            val legend = listOf(TrainingDayType.EASY, TrainingDayType.TEMPO, TrainingDayType.INTERVAL)
                .filter { type -> week.any { it.dayType == type } }
            Text(
                text = buildAnnotatedString {
                    legend.forEach { type ->
                        pushStyle(SpanStyle(color = type.color()))
                        append(LEGEND_DOT)
                        pop()
                        append(stringResource(type.nameRes()))
                        append(LEGEND_GAP)
                    }
                    append(stringResource(R.string.onboarding_goal_minutes))
                },
                style = RideCompTheme.typography.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun RowScope.DayBar(day: DayOfWeek, plan: DailyPlanDecision) {
    val minutes by animateIntAsState(plan.targetDurationS / SECONDS_PER_MINUTE, label = "dayMinutes")
    val color by animateColorAsState(plan.dayType.color(), label = "dayColor")
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Text(
            text = if (minutes > 0) minutes.toString() else "",
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textPrimary,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((minutes * DP_PER_MINUTE).dp.coerceAtLeast(RideCompDimens.progressBarHeight))
                .background(color, RoundedCornerShape(RideCompDimens.spacingXs)),
        )
        Text(
            text = day.getDisplayName(TextStyle.SHORT, appLocale()),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private const val SECONDS_PER_MINUTE = 60
private const val DP_PER_MINUTE = 2.2f
private const val LEGEND_DOT = "● "
private const val LEGEND_GAP = "    "

/** The same colours as today's training on Home (T16.12). */
@Composable
private fun TrainingDayType.color(): Color = when (this) {
    TrainingDayType.REST -> RideCompTheme.colors.disabled
    TrainingDayType.EASY -> RideCompTheme.colors.ok
    TrainingDayType.TEMPO -> RideCompTheme.colors.accent
    TrainingDayType.INTERVAL -> RideCompTheme.colors.warnText
}

@StringRes
private fun TrainingDayType.nameRes(): Int = when (this) {
    TrainingDayType.REST -> R.string.onboarding_goal_rest
    TrainingDayType.EASY -> R.string.onboarding_goal_easy
    TrainingDayType.TEMPO -> R.string.onboarding_goal_tempo
    TrainingDayType.INTERVAL -> R.string.onboarding_goal_interval
}

@ThemePreviews
@Composable
private fun GoalStepPreview() {
    RideCompPreview { GoalStep(TrainingGoalType.ENDURANCE, eventDateMs = null, onPick = { _, _ -> }, onNext = {}) }
}
