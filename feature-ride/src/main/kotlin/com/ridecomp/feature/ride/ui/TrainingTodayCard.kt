package com.ridecomp.feature.ride.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.DailyPlanConfig
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.TrainingDayReview
import com.ridecomp.core.engine.training.TrainingDayReviewEngine
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.usecase.TrainingDashboard
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.model.TrainingTarget
import com.ridecomp.feature.ride.model.todayTarget
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.ProgressRing
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.LocalDate

/**
 * Today's coach recommendation (T16.7, redesigned T16.12): a ring that fills with the minutes ridden today; the card
 * opens the Training tab. Without a goal, an invite to set one instead (Fase 16 §4).
 */
@Composable
internal fun TrainingTodayCard(goal: TrainingGoal?, dashboard: TrainingDashboard?, onOpenTraining: () -> Unit) {
    if (goal == null) {
        EmptyState(
            message = stringResource(R.string.home_training_empty_body),
            actionLabel = stringResource(R.string.home_training_empty_cta),
            onAction = onOpenTraining,
        )
    } else {
        val plan = dashboard?.todayPlan ?: return
        dashboard.todayTarget()?.let { TargetCard(plan, it, onOpenTraining) }
    }
}

@Composable
private fun TargetCard(plan: DailyPlan, target: TrainingTarget, onOpenTraining: () -> Unit) {
    val colors = RideCompTheme.colors
    val color = dayTypeColor(plan.dayType)
    RideCompCard(onClick = onOpenTraining) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompTheme.dimens.cardPaddingHorizontal),
        ) {
            ProgressRing(progress = target.fraction, color = color) { RingContent(plan.dayType, target, color) }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
            ) {
                Text(
                    text = stringResource(R.string.home_training_label).uppercase(),
                    style = RideCompTheme.typography.dataLabel,
                    color = colors.textSecondary,
                )
                DayTypeTitle(plan.dayType, color)
                targetText(plan, target)?.let {
                    Text(text = it, style = RideCompTheme.typography.body, color = colors.textTertiary)
                }
            }
            Icon(
                painter = painterResource(UiR.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
        }
    }
}

@Composable
private fun DayTypeTitle(dayType: TrainingDayType, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        // On a rest day the icon is in the ring.
        if (dayType != TrainingDayType.REST) RingIcon(dayTypeIconRes(dayType), color, RideCompDimens.iconSize)
        Text(
            text = stringResource(dayTypeRes(dayType)),
            // The smaller size of narrow screens, or "Tempo" breaks in the middle.
            style = RideCompTheme.typography.title.copy(fontSize = RideCompTheme.dimens.messageTitleSize),
            color = RideCompTheme.colors.textPrimary,
        )
    }
}

@Composable
private fun RingContent(dayType: TrainingDayType, target: TrainingTarget, color: Color) {
    when {
        dayType == TrainingDayType.REST -> RingIcon(dayTypeIconRes(dayType), color, RideCompDimens.bannerIconSize)
        target.isReached -> RingIcon(UiR.drawable.ic_check, color, RideCompDimens.bannerIconSize)
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = target.leftMin.toString(),
                style = RideCompTheme.typography.statValue,
                color = RideCompTheme.colors.textPrimary,
            )
            Text(
                text = stringResource(
                    if (target.riddenMin > 0) R.string.home_training_minutes_left else R.string.home_training_minutes,
                ),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textTertiary,
            )
        }
    }
}

@Composable
private fun RingIcon(@DrawableRes iconRes: Int, tint: Color, size: Dp) {
    Icon(painter = painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

/** What was ridden today; before the first ride, why the coach picked this day type. */
@Composable
private fun targetText(plan: DailyPlan, target: TrainingTarget): String? = when {
    plan.dayType == TrainingDayType.REST || target.riddenMin == 0L -> plan.reason?.let { stringResource(reasonRes(it)) }
    target.isReached -> stringResource(R.string.home_training_reached, target.riddenMin)
    else -> stringResource(R.string.home_training_progress, target.riddenMin, target.targetMin)
}

@Composable
private fun dayTypeColor(dayType: TrainingDayType): Color = when (dayType) {
    TrainingDayType.REST -> RideCompTheme.colors.textSecondary
    TrainingDayType.EASY -> RideCompTheme.colors.ok
    TrainingDayType.TEMPO -> RideCompTheme.colors.accent
    TrainingDayType.INTERVAL -> RideCompTheme.colors.warnText
}

@DrawableRes
private fun dayTypeIconRes(dayType: TrainingDayType): Int = when (dayType) {
    TrainingDayType.REST -> UiR.drawable.ic_rest
    TrainingDayType.EASY -> UiR.drawable.ic_heart
    TrainingDayType.TEMPO -> UiR.drawable.ic_power
    TrainingDayType.INTERVAL -> UiR.drawable.ic_interval
}

/** Mirrors feature-training's own day-type/reason mapping; modules can't share private composables. */
@StringRes
private fun dayTypeRes(dayType: TrainingDayType): Int = when (dayType) {
    TrainingDayType.REST -> R.string.home_training_day_rest
    TrainingDayType.EASY -> R.string.home_training_day_easy
    TrainingDayType.TEMPO -> R.string.home_training_day_tempo
    TrainingDayType.INTERVAL -> R.string.home_training_day_interval
}

@StringRes
private fun reasonRes(reason: PlanReason): Int = when (reason) {
    PlanReason.REST_SCHEDULED -> R.string.home_training_reason_rest_scheduled
    PlanReason.REST_LOW_FORM -> R.string.home_training_reason_rest_low_form
    PlanReason.EASY_LOW_FORM -> R.string.home_training_reason_easy_low_form
    PlanReason.EASY_WEIGHT_LOSS -> R.string.home_training_reason_easy_weight_loss
    PlanReason.TEMPO_BUILD -> R.string.home_training_reason_tempo_build
    PlanReason.INTERVAL_FRESH -> R.string.home_training_reason_interval_fresh
    PlanReason.EVENT_TAPER -> R.string.home_training_reason_event_taper
    PlanReason.EVENT_BUILD -> R.string.home_training_reason_event_build
}

@ThemePreviews
@Composable
private fun TrainingTodayCardPreview() {
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
            PreviewCard(TrainingDayType.EASY, PlanReason.EASY_LOW_FORM, riddenMin = 0)
            PreviewCard(TrainingDayType.TEMPO, PlanReason.TEMPO_BUILD, riddenMin = 20)
            PreviewCard(TrainingDayType.INTERVAL, PlanReason.INTERVAL_FRESH, riddenMin = 32)
            PreviewCard(TrainingDayType.REST, PlanReason.REST_SCHEDULED, riddenMin = 0)
        }
    }
}

@Composable
private fun PreviewCard(dayType: TrainingDayType, reason: PlanReason, riddenMin: Long) {
    val today = LocalDate.now()
    val targetS = if (dayType == TrainingDayType.REST) 0 else DailyPlanConfig.DEFAULT_EASY_DURATION_S
    val riddenS = riddenMin * Units.SECONDS_PER_MINUTE
    val decision = TrainingDayReviewEngine.decide(dayType, targetS, riddenS)
    TrainingTodayCard(
        goal = TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.ENDURANCE),
        dashboard = TrainingDashboard(
            todayPlan = DailyPlan(1, today, dayType, targetS, reason, generatedAtMs = 0),
            tomorrowPlan = null,
            review = TrainingDayReview(1, today, dayType, targetS, riddenS, decision.status, decision.insight),
        ),
        onOpenTraining = {},
    )
}
