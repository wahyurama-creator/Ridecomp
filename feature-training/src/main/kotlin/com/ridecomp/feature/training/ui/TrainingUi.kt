package com.ridecomp.feature.training.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.training.ComplianceStatus
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.DailyTraining
import com.ridecomp.core.engine.training.LoadMethod
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.RainAdvice
import com.ridecomp.core.engine.training.ReviewInsight
import com.ridecomp.core.engine.training.TrainingConfig
import com.ridecomp.core.engine.training.TrainingDayReview
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.PlanRef
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.model.TrainingReminderSettings
import com.ridecomp.core.repository.TrainingTotals
import com.ridecomp.core.usecase.ActivePlan
import com.ridecomp.core.usecase.TrainingOverview
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.TrainingUiEvent
import com.ridecomp.feature.training.viewmodel.TrainingUiState
import com.ridecomp.feature.training.viewmodel.TrainingViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.Badge
import com.ridecomp.ui.component.BadgeTone
import com.ridecomp.ui.component.ChartSeries
import com.ridecomp.ui.component.FutureDatePicker
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.LineStyle
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.StatGrid
import com.ridecomp.ui.component.StatItem
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.component.TimePickerSheet
import com.ridecomp.ui.component.TrendChart
import com.ridecomp.ui.component.ValueTone
import com.ridecomp.ui.component.WeatherRow
import com.ridecomp.ui.component.WeatherSourceLink
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompColors
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.clockTime
import com.ridecomp.ui.util.rememberNotificationAccess
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel

/** Training tab (T4.4/T16.6, 13-UI-SCREENS #20). Values are estimates for trends (§10). */
@Composable
fun TrainingRoute(
    modifier: Modifier = Modifier,
    onOpenPlans: () -> Unit = {},
    onOpenPlan: (PlanRef) -> Unit = {},
    onOpenWorkouts: () -> Unit = {},
    viewModel: TrainingViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rainAdvice by viewModel.rainAdvice.collectAsStateWithLifecycle()
    TrainingContent(
        state = state,
        rainAdvice = rainAdvice,
        modifier = modifier,
        onOpenPlans = onOpenPlans,
        onOpenPlan = onOpenPlan,
        onOpenWorkouts = onOpenWorkouts,
        onSetGoal = { goal, eventDateEpochMs -> viewModel.onEvent(TrainingUiEvent.SetGoal(goal, eventDateEpochMs)) },
        onSetReminder = { isEnabled, hour, minute ->
            viewModel.onEvent(TrainingUiEvent.SetReminder(isEnabled, hour, minute))
        },
    )
}

/** Goal + today/tomorrow/review cards (T16.6, §5) first, then the plan card (T7.4) and load overview. */
@Composable
fun TrainingContent(
    state: TrainingUiState,
    modifier: Modifier = Modifier,
    rainAdvice: RainAdvice? = null,
    onOpenPlans: () -> Unit = {},
    onOpenPlan: (PlanRef) -> Unit = {},
    onOpenWorkouts: () -> Unit = {},
    onSetGoal: (TrainingGoalType, Long?) -> Unit = { _, _ -> },
    onSetReminder: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
) {
    var isGoalSheetOpen by rememberSaveable { mutableStateOf(false) }
    var isEventDateOpen by rememberSaveable { mutableStateOf(false) }
    val pickGoal = { goal: TrainingGoalType ->
        if (goal == TrainingGoalType.EVENT_PREP) {
            isEventDateOpen = true
        } else {
            onSetGoal(goal, null)
            isGoalSheetOpen = false
        }
    }
    val formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                bottom = RideCompDimens.screenPaddingBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
    ) {
        if (state.goal == null) {
            GoalTiles(pickGoal)
        } else {
            TodayHeroCard(state.todayPlan)
            rainAdvice?.let { RainAdviceCard(it) }
            if (state.tomorrowPlan != null || state.review != null) {
                ListCard {
                    state.tomorrowPlan?.let { TomorrowRow(it, formatter, hasDivider = state.review != null) }
                    state.review?.let { ReviewRow(it, hasDivider = false) }
                }
            }
        }
        ProgramSection(state.activePlan, onOpenPlans, onOpenPlan, onOpenWorkouts)
        val overview = state.overview.takeIf { state.hasLoad }
        SectionHeader(
            text = stringResource(R.string.training_settings_section),
            horizontalPadding = RideCompDimens.none,
        )
        ListCard {
            if (state.goal != null) {
                ListCardRow(
                    title = stringResource(R.string.training_goal_change),
                    leading = { RowIcon(UiR.drawable.ic_target) },
                    onClick = { isGoalSheetOpen = true },
                )
            }
            ReminderRows(state.reminder, hasDivider = overview == null, onSetReminder)
            if (overview == null) NoLoadRow()
        }
        if (overview != null) {
            SectionHeader(
                text = stringResource(R.string.training_analysis_section),
                horizontalPadding = RideCompDimens.none,
            )
            Text(
                text = stringResource(R.string.training_disclaimer),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textTertiary,
            )
            FitnessCards(overview)
            TrendCard(overview)
            WeekCard(overview, formatter)
            ZonesCard(state.zonesS, formatter)
        }
    }
    val goal = state.goal
    if (isGoalSheetOpen && goal != null) {
        GoalSheet(current = goal.goal, onPick = pickGoal, onDismiss = { isGoalSheetOpen = false })
    }
    if (isEventDateOpen) {
        FutureDatePicker(
            initialMs = goal?.eventDateEpochMs,
            confirmLabel = stringResource(R.string.training_goal_save),
            onPick = {
                onSetGoal(TrainingGoalType.EVENT_PREP, it)
                isEventDateOpen = false
                isGoalSheetOpen = false
            },
            onDismiss = { isEventDateOpen = false },
        )
    }
}

/** The plan being followed, or the way to one, and the workouts. */
@Composable
private fun ProgramSection(
    activePlan: ActivePlan?,
    onOpenPlans: () -> Unit,
    onOpenPlan: (PlanRef) -> Unit,
    onOpenWorkouts: () -> Unit,
) {
    SectionHeader(
        text = stringResource(R.string.training_program_section),
        horizontalPadding = RideCompDimens.none,
    )
    activePlan?.let { PlanCard(it, onOpenPlan) }
    ListCard {
        if (activePlan == null) {
            ListCardRow(
                title = stringResource(R.string.plans_title),
                subtitle = stringResource(R.string.plans_entry_body),
                leading = { RowIcon(UiR.drawable.ic_list) },
                onClick = onOpenPlans,
            )
        }
        ListCardRow(
            title = stringResource(R.string.workouts_title),
            subtitle = stringResource(R.string.workouts_entry_body),
            leading = { RowIcon(UiR.drawable.ic_interval) },
            onClick = onOpenWorkouts,
            hasDivider = false,
        )
    }
}

@Composable
private fun RowIcon(@DrawableRes iconRes: Int) = IconTile(iconRes, tint = RideCompTheme.colors.textSecondary)

/**
 * Today's recommendation (§5 "kartu Hari ini", redesigned T16.11/D-169, duration-forward layout T18.2
 * lanjutan): the target duration leads as a big number (what a rider checks first), the day type and an
 * icon tile sit above/beside it, reason below. The card itself is a plain, neutral [RideCompCard] —
 * mockup feedback found a full colored card (previous tone-per-day-type) too loud next to the big
 * number; only the duration and icon tint now carry the day type's color.
 */
@Composable
private fun TodayHeroCard(plan: DailyPlan?) {
    if (plan == null) return
    val colors = RideCompTheme.colors
    val accentColor = colorForDayType(plan.dayType, colors)
    RideCompCard {
        Text(
            text = stringResource(R.string.training_today).uppercase() + TODAY_SEPARATOR +
                stringResource(dayTypeRes(plan.dayType)),
            style = RideCompTheme.typography.dataLabel,
            color = colors.textSecondary,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (plan.dayType == TrainingDayType.REST) {
                    Text(text = stringResource(dayTypeRes(plan.dayType)), style = RideCompTheme.typography.statValue)
                } else {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
                    ) {
                        Text(
                            text = (plan.targetDurationS / Units.SECONDS_PER_MINUTE.toInt()).toString(),
                            style = RideCompTheme.typography.statValue,
                            color = accentColor,
                        )
                        Text(
                            text = stringResource(R.string.training_today_minutes_unit),
                            style = RideCompTheme.typography.body,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            IconTile(dayTypeIconRes(plan.dayType), tint = accentColor)
        }
        plan.reason?.let {
            Text(
                text = stringResource(reasonRes(it)),
                style = RideCompTheme.typography.caption,
                color = colors.textTertiary,
            )
        }
    }
}

/** Likely rain and what to do about today's ride (T26.3, mockup A1–A3). */
@Composable
private fun RainAdviceCard(advice: RainAdvice) {
    Column {
        when (advice) {
            is RainAdvice.LeaveBy -> RainRow(
                stringResource(UiR.string.weather_rain_at, clockTime(advice.rainAtMs)),
                stringResource(R.string.training_rain_leave_by, clockTime(advice.leaveByMs)),
            )
            is RainAdvice.TooLate -> RainRow(
                stringResource(UiR.string.weather_rain_at, clockTime(advice.rainAtMs)),
                stringResource(R.string.training_rain_too_late),
            )
            RainAdvice.RainingNow -> RainRow(
                stringResource(UiR.string.weather_rain_now),
                stringResource(R.string.training_rain_now),
            )
        }
        WeatherSourceLink(WeatherConfig.SOURCE_PAGE_URL)
    }
}

@Composable
private fun RainRow(title: String, detail: String) = WeatherRow(UiR.drawable.ic_rain, title, detail, isWarning = true)

private const val TODAY_SEPARATOR = " · "

private fun colorForDayType(dayType: TrainingDayType, colors: RideCompColors): Color = when (dayType) {
    TrainingDayType.REST -> colors.textSecondary
    TrainingDayType.EASY -> colors.ok
    TrainingDayType.TEMPO -> colors.accent
    TrainingDayType.INTERVAL -> colors.warn
}

@DrawableRes
private fun dayTypeIconRes(dayType: TrainingDayType): Int = when (dayType) {
    TrainingDayType.REST -> UiR.drawable.ic_pause
    TrainingDayType.EASY -> UiR.drawable.ic_heart
    TrainingDayType.TEMPO -> UiR.drawable.ic_power
    TrainingDayType.INTERVAL -> UiR.drawable.ic_warning
}

/** Tomorrow's preview (§5 "kartu Besok", redesigned T16.11): a compact row, not a full card — it's a
 * preview, less important than today, explicitly labeled as subject to change. */
@Composable
private fun TomorrowRow(plan: DailyPlan, formatter: UnitFormatter, hasDivider: Boolean) {
    val dayTypeName = stringResource(dayTypeRes(plan.dayType))
    val value = if (plan.dayType == TrainingDayType.REST) {
        dayTypeName
    } else {
        dayTypeName + " · " + formatter.duration(plan.targetDurationS * Units.MS_PER_SECOND)
    }
    ListCardRow(
        title = stringResource(R.string.training_tomorrow),
        subtitle = stringResource(R.string.training_tomorrow_note),
        value = value,
        hasChevron = false,
        hasDivider = hasDivider,
    )
}

/** Plan vs actual once the day is settled (§5 "kartu review", redesigned T16.11): compact row grouped with
 * [TomorrowRow], hidden otherwise. */
@Composable
private fun ReviewRow(review: TrainingDayReview, hasDivider: Boolean) {
    ListCardRow(
        title = stringResource(R.string.training_review_title),
        subtitle = stringResource(insightRes(review.insight)),
        value = stringResource(complianceRes(review.status)),
        valueTone = toneForCompliance(review.status),
        hasChevron = false,
        hasDivider = hasDivider,
    )
}

private fun toneForCompliance(status: ComplianceStatus): ValueTone = when (status) {
    ComplianceStatus.ON_TARGET -> ValueTone.OK
    ComplianceStatus.LIGHTER -> ValueTone.NORMAL
    ComplianceStatus.HEAVIER -> ValueTone.WARN
}

/** Why the training load analysis is missing (§10.2 12-FEATURE-SPECS). */
@Composable
private fun NoLoadRow() {
    ListCardRow(
        title = stringResource(R.string.training_empty_title),
        subtitle = stringResource(R.string.training_empty),
        leading = { RowIcon(UiR.drawable.ic_heart) },
        hasDivider = false,
    )
}

/**
 * The daily reminder (§7, T16.8); its time shows once it is on (T36.2). Off while Android keeps the app from showing
 * notifications.
 */
@Composable
private fun ReminderRows(
    reminder: TrainingReminderSettings,
    hasDivider: Boolean,
    onSetReminder: (Boolean, Int, Int) -> Unit,
) {
    val access = rememberNotificationAccess()
    val isOn = reminder.isEnabled && access.isAllowed
    var isTimePickerOpen by rememberSaveable { mutableStateOf(false) }
    SwitchRow(
        label = stringResource(R.string.training_reminder_title),
        description = stringResource(R.string.training_reminder_description),
        isChecked = isOn,
        onCheckedChange = { isEnabled ->
            onSetReminder(isEnabled, reminder.hour, reminder.minute)
            if (isEnabled && !access.isAllowed) access.ask()
        },
        leading = { RowIcon(UiR.drawable.ic_bell) },
    )
    if (isOn || hasDivider) {
        HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = RideCompTheme.colors.divider)
    }
    if (isOn) {
        ListCardRow(
            title = stringResource(R.string.training_reminder_time, reminder.hour, reminder.minute),
            onClick = { isTimePickerOpen = true },
            hasDivider = hasDivider,
        )
    }
    if (isTimePickerOpen) {
        TimePickerSheet(
            title = stringResource(R.string.training_reminder_title),
            subtitle = stringResource(R.string.training_reminder_ask),
            confirmLabel = stringResource(R.string.training_goal_save),
            initialHour = reminder.hour,
            initialMinute = reminder.minute,
            onPick = { hour, minute ->
                onSetReminder(reminder.isEnabled, hour, minute)
                isTimePickerOpen = false
            },
            onDismiss = { isTimePickerOpen = false },
        )
    }
}

@StringRes
private fun dayTypeRes(dayType: TrainingDayType): Int = when (dayType) {
    TrainingDayType.REST -> R.string.training_day_rest
    TrainingDayType.EASY -> R.string.training_day_easy
    TrainingDayType.TEMPO -> R.string.training_day_tempo
    TrainingDayType.INTERVAL -> R.string.training_day_interval
}

@StringRes
private fun reasonRes(reason: PlanReason): Int = when (reason) {
    PlanReason.REST_SCHEDULED -> R.string.training_reason_rest_scheduled
    PlanReason.REST_LOW_FORM -> R.string.training_reason_rest_low_form
    PlanReason.EASY_LOW_FORM -> R.string.training_reason_easy_low_form
    PlanReason.EASY_WEIGHT_LOSS -> R.string.training_reason_easy_weight_loss
    PlanReason.TEMPO_BUILD -> R.string.training_reason_tempo_build
    PlanReason.INTERVAL_FRESH -> R.string.training_reason_interval_fresh
    PlanReason.EVENT_TAPER -> R.string.training_reason_event_taper
    PlanReason.EVENT_BUILD -> R.string.training_reason_event_build
}

@StringRes
private fun complianceRes(status: ComplianceStatus): Int = when (status) {
    ComplianceStatus.ON_TARGET -> R.string.training_review_on_target
    ComplianceStatus.LIGHTER -> R.string.training_review_lighter
    ComplianceStatus.HEAVIER -> R.string.training_review_heavier
}

@StringRes
private fun insightRes(insight: ReviewInsight): Int = when (insight) {
    ReviewInsight.REST_TAKEN -> R.string.training_review_insight_rest_taken
    ReviewInsight.RODE_ON_REST_DAY -> R.string.training_review_insight_rode_on_rest_day
    ReviewInsight.ON_TARGET -> R.string.training_review_insight_on_target
    ReviewInsight.LIGHTER_THAN_PLAN -> R.string.training_review_insight_lighter_than_plan
    ReviewInsight.HEAVIER_THAN_PLAN -> R.string.training_review_insight_heavier_than_plan
    ReviewInsight.NO_RIDE_RECORDED -> R.string.training_review_insight_no_ride_recorded
}

/** FITNESS (blue) · KELELAHAN (orange) · FORM with its status. */
@Composable
private fun FitnessCards(overview: TrainingOverview) {
    val colors = RideCompTheme.colors
    val today = overview.today
    val form = today?.tsb ?: 0.0
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
        val change = overview.fitnessChange?.roundToInt()
        MetricCard(
            label = stringResource(R.string.training_fitness),
            value = today?.ctl?.roundToInt()?.toString().orEmpty(),
            caption = change?.let { stringResource(R.string.training_fitness_change, signed(it)) }.orEmpty(),
            tone = BadgeTone.TRACK,
            modifier = Modifier.weight(1f),
        )
        MetricCard(
            label = stringResource(R.string.training_fatigue),
            value = today?.atl?.roundToInt()?.toString().orEmpty(),
            caption = stringResource(R.string.training_fatigue_caption),
            tone = BadgeTone.ACCENT,
            modifier = Modifier.weight(1f),
        )
        MetricCard(
            label = stringResource(R.string.training_form),
            value = signed(form.roundToInt()),
            caption = stringResource(formStatusRes(form)),
            tone = BadgeTone.NEUTRAL,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, caption: String, tone: BadgeTone, modifier: Modifier) {
    RideCompCard(modifier = modifier) {
        Badge(text = label.uppercase(), tone = tone)
        Text(text = value, style = RideCompTheme.typography.statValue, color = RideCompTheme.colors.textPrimary)
        Text(text = caption, style = RideCompTheme.typography.navLabel, color = RideCompTheme.colors.textSecondary)
    }
}

/** TREN 8 MINGGU with the method the loads come from. */
@Composable
private fun TrendCard(overview: TrainingOverview) {
    val colors = RideCompTheme.colors
    val series = persistentListOf(
        ChartSeries(
            stringResource(R.string.training_fitness),
            overview.days.map { it.ctl }.toImmutableList(),
            colors.track,
            LineStyle.SOLID,
        ),
        ChartSeries(
            stringResource(R.string.training_fatigue),
            overview.days.map { it.atl }.toImmutableList(),
            colors.accent,
            LineStyle.DASHED,
        ),
        ChartSeries(
            stringResource(R.string.training_form),
            overview.days.map { it.tsb }.toImmutableList(),
            colors.textSecondary,
            LineStyle.DOTTED,
        ),
    )
    RideCompCard {
        Text(
            text = pluralStringResource(R.plurals.training_trend, TREND_WEEKS, TREND_WEEKS).uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(methodRes(overview.methods)),
            style = RideCompTheme.typography.caption,
            color = colors.textTertiary,
        )
        // A single day is a dot, not a trend: say when it will appear instead of an empty box (novice test).
        if (overview.days.size < MIN_TREND_DAYS) {
            Text(
                text = stringResource(R.string.training_trend_later),
                style = RideCompTheme.typography.body,
                color = colors.textSecondary,
            )
        } else {
            TrendChart(series = series, summary = stringResource(R.string.training_trend_summary))
        }
    }
}

private const val MIN_TREND_DAYS = 2

/** MINGGU INI: rides · distance · hours · load. */
@Composable
private fun WeekCard(overview: TrainingOverview, formatter: UnitFormatter) {
    val week = overview.week
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
        Text(
            text = stringResource(R.string.training_week).uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = RideCompTheme.colors.textSecondary,
        )
        StatGrid(
            persistentListOf(
                StatItem(stringResource(R.string.training_week_rides), week.rides.toString()),
                StatItem(
                    stringResource(R.string.training_week_distance, formatter.distanceUnit),
                    formatter.distance(week.distanceM),
                ),
                StatItem(
                    stringResource(R.string.training_week_time),
                    formatter.duration(week.movingS * Units.MS_PER_SECOND),
                ),
                StatItem(stringResource(R.string.training_week_load), week.load.roundToInt().toString()),
            ),
            columns = WEEK_COLUMNS,
        )
    }
}

/** ZONA HR MINGGU INI: a bar per zone, longest = full width. */
@Composable
private fun ZonesCard(zonesS: List<Long>, formatter: UnitFormatter) {
    if (zonesS.isEmpty()) return
    val colors = RideCompTheme.colors
    val longest = zonesS.max().coerceAtLeast(1)
    RideCompCard {
        Text(
            text = stringResource(R.string.training_zones).uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = colors.textSecondary,
        )
        zonesS.forEachIndexed { index, seconds ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
            ) {
                Text(
                    text = stringResource(R.string.training_zone, index + 1),
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.width(RideCompDimens.zoneLabelWidth),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(RideCompDimens.zoneBarHeight)
                        .clip(RoundedCornerShape(RideCompDimens.zoneBarHeight))
                        .background(colors.divider),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(seconds.toFloat() / longest)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(RideCompDimens.zoneBarHeight))
                            .background(colors.gradeBands.getOrElse(index) { colors.accent }),
                    )
                }
                Text(
                    text = formatter.duration(seconds * Units.MS_PER_SECOND),
                    style = RideCompTheme.typography.caption,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@StringRes
private fun formStatusRes(form: Double): Int = when {
    form > TrainingConfig.FORM_FRESH -> R.string.training_form_fresh
    form < TrainingConfig.FORM_TIRED -> R.string.training_form_tired
    else -> R.string.training_form_neutral
}

@StringRes
private fun methodRes(methods: List<LoadMethod>): Int = when {
    LoadMethod.POWER in methods && LoadMethod.HEART_RATE in methods -> R.string.training_method_mixed
    LoadMethod.POWER in methods -> R.string.training_method_power
    else -> R.string.training_method_hr
}

private fun signed(value: Int): String = if (value > 0) "+$value" else value.toString()

private const val WEEK_COLUMNS = 2
private const val TREND_WEEKS = TrainingConfig.TREND_WEEKS.toInt()

@ThemePreviews
@Composable
private fun TrainingContentPreview() {
    val days = (1..TREND_WEEKS).map { week ->
        DailyTraining(
            date = LocalDate.now().minusWeeks((TREND_WEEKS - week).toLong()),
            load = 60.0,
            ctl = 40.0 + week,
            atl = 38.0,
            tsb =
            2.0 + week,
        )
    }
    RideCompPreview {
        TrainingContent(
            state = TrainingUiState(
                goal = TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.ENDURANCE),
                todayPlan = DailyPlan(
                    activityProfileId = 1,
                    date = LocalDate.now(),
                    dayType = TrainingDayType.INTERVAL,
                    targetDurationS = PREVIEW_TODAY_MINUTES * Units.SECONDS_PER_MINUTE.toInt(),
                    reason = PlanReason.INTERVAL_FRESH,
                    generatedAtMs = 0,
                ),
                overview = TrainingOverview(
                    days = days,
                    week = TrainingTotals(rides = 3, distanceM = 85_000.0, movingS = 10_800, load = 210.0),
                    methods = listOf(LoadMethod.HEART_RATE),
                ),
                zonesS = persistentListOf(1_920L, 6_480L, 3_720L, 1_320L, 300L),
            ),
            rainAdvice = RainAdvice.TooLate(rainAtMs = 0),
        )
    }
}

private const val PREVIEW_TODAY_MINUTES = 50

@ThemePreviews
@Composable
private fun TrainingWithoutGoalPreview() {
    RideCompPreview { TrainingContent(state = TrainingUiState()) }
}
