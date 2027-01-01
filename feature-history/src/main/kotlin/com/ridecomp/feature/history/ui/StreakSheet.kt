package com.ridecomp.feature.history.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.MarkedWeek
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.StreakOverview
import com.ridecomp.core.engine.badges.WeekMark
import com.ridecomp.core.engine.badges.WeekMission
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.StatCard
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.limited
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import org.koin.androidx.compose.koinViewModel

/** The weekly streak for the header of Home, with its sheet (D-377). Nothing without a streak. */
@Composable
fun StreakButton(modifier: Modifier = Modifier, viewModel: BadgesViewModel = koinViewModel()) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val badges = overview ?: return
    val streak = badges.streak
    var isOpen by rememberSaveable { mutableStateOf(false) }
    if (streak.streak.weeks > 0) StreakPill(streak, onClick = { isOpen = true }, modifier)
    if (isOpen) {
        StreakSheet(
            streak,
            badges.mission,
            onPickMission = { viewModel.pickMission(badges.mission.monday, it) },
            onDismiss = { isOpen = false },
        )
    }
}

/** Lit once this week has a ride. */
@Composable
private fun StreakPill(streak: StreakOverview, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val weeks = streak.streak.weeks
    val isLit = streak.streak.isRiddenThisWeek
    val description = weeksInARow(weeks)
    Row(
        modifier = modifier
            .heightIn(min = RideCompDimens.streakPillHeight)
            .clip(CircleShape)
            .background(RideCompTheme.colors.surfaceRaised)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingSm)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Flame(isLit, RideCompDimens.iconSize)
        Text(
            text = wholeNumber(weeks),
            style = RideCompTheme.typography.cardTitle,
            color = if (isLit) RideCompTheme.colors.textPrimary else RideCompTheme.colors.textSecondary,
        )
    }
}

@Composable
internal fun Flame(isLit: Boolean, size: Dp) {
    Image(
        painter = painterResource(if (isLit) UiR.drawable.ic_streak_lit else UiR.drawable.ic_streak_unlit),
        contentDescription = null,
        modifier = Modifier.size(size),
    )
}

/** The streak on the Badge page: its length and the last weeks. */
@Composable
internal fun StreakCard(streak: StreakOverview, onClick: () -> Unit) {
    val weeks = streak.streak.weeks
    RideCompCard(onClick = onClick) {
        CardHeading(
            title = if (weeks > 0) weeksInARow(weeks) else stringResource(R.string.streak_none),
            subtitle = stringResource(if (weeks > 0) R.string.streak_rule_short else R.string.streak_none_hint),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            streak.recentWeeks.forEachIndexed { index, week ->
                val isNewMonth = index == 0 || week.monday.month != streak.recentWeeks[index - 1].monday.month
                WeekBox(week, if (isNewMonth) dayAndMonth(week.monday) else week.monday.dayOfMonth.toString())
            }
        }
    }
}

/** Title and text with the chevron of a card that opens something. */
@Composable
internal fun CardHeading(title: String, subtitle: String) {
    val colors = RideCompTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = RideCompTheme.typography.cardTitle, color = colors.textPrimary)
            Text(text = subtitle, style = RideCompTheme.typography.caption, color = colors.textSecondary)
        }
        Icon(
            painter = painterResource(UiR.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(RideCompDimens.iconSize),
        )
    }
}

@Composable
private fun RowScope.WeekBox(week: MarkedWeek, label: String) {
    val (descriptionRes, iconRes) = when (week.mark) {
        WeekMark.RIDDEN -> R.string.streak_week_ridden to UiR.drawable.ic_check
        WeekMark.OFF -> R.string.streak_week_off to UiR.drawable.ic_pause
        WeekMark.EMPTY -> R.string.streak_week_empty to null
    }
    Mark(
        isDone = week.mark == WeekMark.RIDDEN,
        iconRes = iconRes,
        label = label,
        description = stringResource(descriptionRes, dayAndMonth(week.monday)),
        size = RideCompDimens.streakWeekSize,
        shape = RoundedCornerShape(RideCompDimens.cornerRadius),
    )
}

/** The week in days, the mission, the next badge, the longest streak, the reminder and the rule (mockup 01, 11, 12). */
@Composable
internal fun StreakSheet(
    overview: StreakOverview,
    mission: WeekMission,
    onPickMission: (Mission) -> Unit,
    onDismiss: () -> Unit,
) {
    val streak = overview.streak
    RideCompBottomSheet(onDismissRequest = onDismiss, closeLabel = stringResource(R.string.badges_close)) {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            StreakHeading(overview)
            ThisWeek(overview)
            MissionCard(mission, onPickMission)
            overview.nextTarget?.let { NextStreakBadge(streak.weeks, it) }
            Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
                StatCard(
                    label = stringResource(R.string.streak_longest),
                    value = wholeNumber(streak.longest),
                    unit = pluralStringResource(R.plurals.streak_week_unit, streak.longest),
                    modifier = Modifier.weight(1f),
                )
                val weeksOff = if (streak.isWeekOffLeft) 1 else 0
                StatCard(
                    label = stringResource(
                        R.string.streak_weeks_off,
                        monthName(YearMonth.from(overview.recentWeeks.last().monday)),
                    ),
                    value = wholeNumber(weeksOff),
                    unit = pluralStringResource(R.plurals.streak_week_unit, weeksOff),
                    modifier = Modifier.weight(1f),
                )
            }
            StreakReminderRow()
            Text(
                text = stringResource(R.string.streak_rule),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun StreakHeading(overview: StreakOverview) {
    val weeks = overview.streak.weeks
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
    ) {
        Flame(isLit = overview.streak.isRiddenThisWeek, RideCompDimens.streakFlame)
        Column {
            Text(
                text = wholeNumber(weeks),
                style = RideCompTheme.typography.turnDistance,
                color = RideCompTheme.colors.textPrimary,
            )
            Text(
                text = pluralStringResource(R.plurals.streak_weeks_label, weeks),
                style = RideCompTheme.typography.cardTitle,
                color = RideCompTheme.colors.textPrimary,
            )
        }
    }
}

@Composable
private fun ThisWeek(overview: StreakOverview) {
    val colors = RideCompTheme.colors
    RideCompCard {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.streak_this_week),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            val isSafe = overview.streak.isRiddenThisWeek
            Text(
                text = stringResource(if (isSafe) R.string.streak_safe else R.string.streak_waiting),
                style = RideCompTheme.typography.caption,
                fontWeight = FontWeight.Bold,
                color = if (isSafe) colors.ok else colors.textSecondary,
            )
        }
        WeekDays(overview)
    }
}

/** The running week, with a mark on the days that have a ride. */
@Composable
internal fun WeekDays(overview: StreakOverview, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { day ->
            val isRidden = day in overview.rideDays
            val name = day.getDisplayName(TextStyle.FULL, appLocale())
            Mark(
                isDone = isRidden,
                iconRes = UiR.drawable.ic_check.takeIf { isRidden },
                label = day.getDisplayName(TextStyle.SHORT, appLocale()),
                description = if (isRidden) stringResource(R.string.streak_day_ridden, name) else name,
                size = RideCompDimens.streakDaySize,
                shape = CircleShape,
                isNow = day == overview.today.dayOfWeek,
            )
        }
    }
}

/** A day or a week: filled with a ride, an outline without. */
@Composable
private fun RowScope.Mark(
    isDone: Boolean,
    @DrawableRes iconRes: Int?,
    label: String,
    description: String,
    size: Dp,
    shape: Shape,
    isNow: Boolean = false,
) {
    val colors = RideCompTheme.colors
    Column(
        modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .then(
                    if (isDone) {
                        Modifier.background(colors.accent)
                    } else {
                        Modifier.border(RideCompDimens.borderSelected, colors.indicatorInactive, shape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            iconRes?.let {
                Icon(
                    painter = painterResource(it),
                    contentDescription = null,
                    tint = if (isDone) colors.onAccent else colors.textSecondary,
                    modifier = Modifier.size(size * MARK_ICON_SHARE),
                )
            }
        }
        Text(
            text = label,
            style = RideCompTheme.typography.navLabel.limited(),
            fontWeight = if (isNow) FontWeight.Bold else FontWeight.Normal,
            color = if (isNow) colors.textPrimary else colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}

@Composable
private fun NextStreakBadge(weeks: Int, target: Int) {
    NextBadgeCard(
        slot = BadgeSlot(BadgeGroup.STREAK, target.toString()),
        title = stringResource(R.string.streak_next_badge, wholeNumber(target)),
        toGo = pluralStringResource(R.plurals.streak_weeks_to_go, target - weeks, target - weeks),
        share = weeks.toFloat() / target,
    )
}

/** A badge still to get, with what is left and how much is done. */
@Composable
internal fun NextBadgeCard(slot: BadgeSlot, title: String, toGo: String, share: Float) {
    val colors = RideCompTheme.colors
    RideCompCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            BadgeMedal(slot, Modifier.size(RideCompDimens.medalBesideText))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                )
                Text(
                    text = toGo,
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                )
                ShareBar(share, Modifier.padding(top = RideCompDimens.spacingS))
            }
        }
    }
}

@Composable
internal fun weeksInARow(weeks: Int): String = pluralStringResource(R.plurals.streak_weeks, weeks, weeks)

/** "28 Des". */
@Composable
private fun dayAndMonth(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern(DAY_AND_MONTH, appLocale()))

private const val DAY_AND_MONTH = "d MMM"
private const val MARK_ICON_SHARE = 0.56f

@ThemePreviews
@Composable
private fun StreakPreview() {
    val streak = previewBadges().streak
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            StreakPill(streak, onClick = {})
            StreakCard(streak, onClick = {})
            StreakHeading(streak)
            ThisWeek(streak)
            NextStreakBadge(streak.streak.weeks, 12)
        }
    }
}
