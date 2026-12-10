package com.ridecomp.feature.training.ui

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import com.ridecomp.core.engine.training.ComplianceStatus
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.LoadMethod
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.ReviewInsight
import com.ridecomp.core.engine.training.TrainingConfig
import com.ridecomp.core.engine.training.TrainingDayReview
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.PlanRef
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.model.TrainingReminderSettings
import com.ridecomp.core.usecase.TrainingOverview
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.TrainingUiEvent
import com.ridecomp.feature.training.viewmodel.TrainingUiState
import com.ridecomp.feature.training.viewmodel.TrainingViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.CardTone
import com.ridecomp.ui.component.ChartSeries
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceChips
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.LineStyle
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.StatGrid
import com.ridecomp.ui.component.StatItem
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.component.TrendChart
import com.ridecomp.ui.component.ValueTone
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.LocalDate
import java.time.ZoneOffset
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
    viewModel: TrainingViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrainingContent(
        state = state,
        modifier = modifier,
        onOpenPlans = onOpenPlans,
        onOpenPlan = onOpenPlan,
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
    onOpenPlans: () -> Unit = {},
    onOpenPlan: (PlanRef) -> Unit = {},
    onSetGoal: (TrainingGoalType, Long?) -> Unit = { _, _ -> },
    onSetReminder: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
) {
    var isGoalSheetOpen by rememberSaveable { mutableStateOf(false) }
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
            EmptyState(
                message = stringResource(R.string.training_goal_empty_body),
                actionLabel = stringResource(R.string.training_goal_empty_cta),
                onAction = { isGoalSheetOpen = true },
            )
        } else {
            TodayHeroCard(state.todayPlan, formatter)
            if (state.tomorrowPlan != null || state.review != null) {
                ListCard {
                    state.tomorrowPlan?.let { TomorrowRow(it, formatter, hasDivider = state.review != null) }
                    state.review?.let { ReviewRow(it, hasDivider = false) }
                }
            }
        }
        SectionHeader(
            text = stringResource(R.string.training_settings_section),
            horizontalPadding = RideCompDimens.none,
        )
        ListCard {
            if (state.goal != null) {
                ListCardRow(
                    title = stringResource(R.string.training_goal_change),
                    onClick = { isGoalSheetOpen = true },
                )
            }
            ReminderRows(state.reminder, onSetReminder)
        }
        PlanCard(state.activePlan, onOpenPlans, onOpenPlan)
        val overview = state.overview
        if (overview == null || !state.hasLoad) {
            TrainingLoadEmptyNotice(stringResource(R.string.training_empty))
        } else {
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
    if (isGoalSheetOpen) {
        GoalSheet(
            current = state.goal?.goal,
            onPick = { goal, eventDateEpochMs ->
                onSetGoal(goal, eventDateEpochMs)
                isGoalSheetOpen = false
            },
            onDismiss = { isGoalSheetOpen = false },
        )
    }
}

/**
 * Today's recommendation (§5 "kartu Hari ini", redesigned T16.11/D-169): day type, duration, one-line
 * reason. The card's [CardTone] follows the day type (rest=neutral, easy=calm, tempo=focus, interval=high
 * intensity) so today's card reads as the screen's one highlight, instead of a flat list of lookalike cards.
 */
@Composable
private fun TodayHeroCard(plan: DailyPlan?, formatter: UnitFormatter) {
    if (plan == null) return
    RideCompCard(tone = toneForDayType(plan.dayType)) {
        Text(
            text = stringResource(R.string.training_today).uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = RideCompTheme.colors.textSecondary,
        )
        Text(text = stringResource(dayTypeRes(plan.dayType)), style = RideCompTheme.typography.statValue)
        if (plan.dayType != TrainingDayType.REST) {
            Text(
                text = formatter.duration(plan.targetDurationS * Units.MS_PER_SECOND),
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.textSecondary,
            )
        }
        plan.reason?.let {
            Text(
                text = stringResource(reasonRes(it)),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textTertiary,
            )
        }
    }
}

@Composable
private fun toneForDayType(dayType: TrainingDayType): CardTone = when (dayType) {
    TrainingDayType.REST -> CardTone.NORMAL
    TrainingDayType.EASY -> CardTone.OK
    TrainingDayType.TEMPO -> CardTone.ACCENT
    TrainingDayType.INTERVAL -> CardTone.WARNING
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

/**
 * Why the stats below (FitnessCards/TrendCard/WeekCard/ZonesCard) are missing (§10.2 12-FEATURE-SPECS,
 * redesigned T16.11/D-170): a small left-aligned notice, not [EmptyState] — that component is meant for a
 * whole empty screen (big, bold, centered), which read as jarring squeezed between populated cards above.
 */
@Composable
private fun TrainingLoadEmptyNotice(message: String) {
    RideCompCard {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            IconTile(UiR.drawable.ic_info, tint = RideCompTheme.colors.textSecondary)
            Text(
                text = message,
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Toggle + time of the daily reminder (§7, T16.8, redesigned T16.11): grouped into the settings [ListCard]
 * with "Ganti tujuan" instead of its own card — it's configuration, not a coach recommendation. */
@Composable
private fun ReminderRows(reminder: TrainingReminderSettings, onSetReminder: (Boolean, Int, Int) -> Unit) {
    var isTimePickerOpen by rememberSaveable { mutableStateOf(false) }
    SwitchRow(
        label = stringResource(R.string.training_reminder_title),
        description = stringResource(R.string.training_reminder_description),
        isChecked = reminder.isEnabled,
        onCheckedChange = { isEnabled -> onSetReminder(isEnabled, reminder.hour, reminder.minute) },
    )
    HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = RideCompTheme.colors.divider)
    ListCardRow(
        title = stringResource(R.string.training_reminder_time, reminder.hour, reminder.minute),
        onClick = { isTimePickerOpen = true },
        hasDivider = false,
    )
    if (isTimePickerOpen) {
        ReminderTimePickerDialog(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onPick: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPick(state.hour, state.minute) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
        text = { TimePicker(state = state) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(current: TrainingGoalType?, onPick: (TrainingGoalType, Long?) -> Unit, onDismiss: () -> Unit) {
    var pendingEventDateMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var isDatePickerOpen by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        ChoiceChips(
            label = stringResource(
                if (current == null) R.string.training_goal_pick_title else R.string.training_goal_change,
            ),
            choices = persistentListOf(
                Choice(TrainingGoalType.ENDURANCE, stringResource(R.string.training_goal_endurance)),
                Choice(TrainingGoalType.PERFORMANCE, stringResource(R.string.training_goal_performance)),
                Choice(TrainingGoalType.WEIGHT_LOSS, stringResource(R.string.training_goal_weight_loss)),
                Choice(TrainingGoalType.EVENT_PREP, stringResource(R.string.training_goal_event_prep)),
            ),
            selected = current ?: TrainingGoalType.ENDURANCE,
            onSelect = { goal ->
                if (goal == TrainingGoalType.EVENT_PREP) {
                    isDatePickerOpen = true
                } else {
                    onPick(goal, null)
                }
            },
        )
    }
    if (isDatePickerOpen) {
        val todayStartMs = remember { LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = pendingEventDateMs,
            selectableDates = remember(todayStartMs) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayStartMs
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { isDatePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingEventDateMs = datePickerState.selectedDateMillis
                        datePickerState.selectedDateMillis?.let { onPick(TrainingGoalType.EVENT_PREP, it) }
                        isDatePickerOpen = false
                    },
                ) { Text(stringResource(R.string.training_goal_save)) }
            },
        ) { DatePicker(state = datePickerState) }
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
            color = colors.track,
            modifier = Modifier.weight(1f),
        )
        MetricCard(
            label = stringResource(R.string.training_fatigue),
            value = today?.atl?.roundToInt()?.toString().orEmpty(),
            caption = stringResource(R.string.training_fatigue_caption),
            color = colors.accent,
            modifier = Modifier.weight(1f),
        )
        MetricCard(
            label = stringResource(R.string.training_form),
            value = signed(form.roundToInt()),
            caption = stringResource(formStatusRes(form)),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, caption: String, color: Color, modifier: Modifier) {
    RideCompCard(modifier = modifier) {
        Text(text = label.uppercase(), style = RideCompTheme.typography.navLabel, color = color)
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
                        .height(RideCompDimens.storageBarHeight)
                        .clip(RoundedCornerShape(RideCompDimens.storageBarHeight))
                        .background(colors.divider),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(seconds.toFloat() / longest)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(RideCompDimens.storageBarHeight))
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
