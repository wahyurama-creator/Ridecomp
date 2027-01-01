package com.ridecomp.feature.history.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionDone
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.PickedMission
import com.ridecomp.core.engine.badges.WeekMission
import com.ridecomp.core.usecase.MissionReward
import com.ridecomp.feature.history.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.RadioCard
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SheetAction
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.floor

/** The weekly mission on the Badge page and in the streak sheet (T39.7): to pick, going on, or done. */
@Composable
internal fun MissionCard(mission: WeekMission, onPick: (Mission) -> Unit) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val picked = mission.picked
    val done = picked?.done
    when {
        picked == null -> PickCard(onClick = { isPicking = true })
        done == null -> RunningMission(picked.mission, mission)
        else -> DoneMission(picked.mission, done)
    }
    if (isPicking && picked == null) MissionSheet(mission, onPick, onDismiss = { isPicking = false })
}

@Composable
private fun PickCard(onClick: () -> Unit) {
    RideCompCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            IconTile(UiR.drawable.ic_flag)
            CardHeading(stringResource(R.string.mission_pick_title), stringResource(R.string.mission_pick_hint))
        }
    }
}

@Composable
private fun RunningMission(mission: Mission, week: WeekMission) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    RideCompCard {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.mission_title, missionName(mission)),
                style = typography.bodyStrong,
                color = colors.textPrimary,
            )
            Text(
                text = if (week.daysToGo > 0) {
                    pluralStringResource(R.plurals.mission_days_to_go, week.daysToGo, week.daysToGo)
                } else {
                    stringResource(R.string.mission_last_day)
                },
                style = typography.caption,
                color = colors.textSecondary,
            )
        }
        // A dawn ride is there or not.
        if (mission.kind != MissionKind.DAWN) ShareBar((week.value / mission.target).toFloat())
        Text(
            text = missionProgress(mission, week.value),
            style = typography.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun DoneMission(mission: Mission, done: MissionDone) {
    val colors = RideCompTheme.colors
    RideCompCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            IconTile(UiR.drawable.ic_check, tint = colors.ok)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.mission_done),
                    style = RideCompTheme.typography.cardTitle,
                    color = colors.textPrimary,
                )
                val result = if (mission.kind == MissionKind.DAWN) {
                    missionName(mission)
                } else {
                    missionProgress(mission, done.value, isDone = true)
                }
                Text(
                    text = stringResource(R.string.mission_done_text, result),
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/** The three missions of the week; the first is chosen, as the easiest to reach in parts. */
@Composable
private fun MissionSheet(week: WeekMission, onPick: (Mission) -> Unit, onDismiss: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(0) }
    RideCompBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.mission_pick_title),
        closeLabel = stringResource(R.string.mission_later),
        action = SheetAction(
            label = stringResource(R.string.mission_pick),
            onClick = {
                week.offers.getOrNull(selected)?.let(onPick)
                onDismiss()
            },
        ),
    ) {
        Text(
            text = stringResource(R.string.mission_pick_until, dayAndDate(week.monday.plusDays(SUNDAY))),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
        )
        Column(
            modifier = Modifier.padding(top = RideCompDimens.spacingM).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        ) {
            week.offers.forEachIndexed { index, mission ->
                RadioCard(
                    title = offerName(mission),
                    hint = offerHint(mission.kind),
                    isSelected = index == selected,
                    onClick = { selected = index },
                    iconRes = mission.kind.iconRes(),
                )
            }
        }
    }
}

/** How far the next badge for missions is, after a mission that is done. */
@Composable
internal fun NextMissionBadge(reward: MissionReward) {
    val next = reward.next ?: return
    NextBadgeCard(
        slot = BadgeSlot(BadgeGroup.MISSION, next.toString()),
        title = stringResource(R.string.mission_next_badge, wholeNumber(next)),
        toGo = pluralStringResource(R.plurals.missions_to_go, next - reward.done, next - reward.done),
        share = reward.done.toFloat() / next,
    )
}

/** "45 km minggu ini". */
@Composable
private fun missionName(mission: Mission): String {
    val target = wholeNumber(mission.target)
    return when (mission.kind) {
        MissionKind.WEEK_KM -> stringResource(R.string.mission_name_week_km, target)
        MissionKind.LONGEST_KM -> stringResource(R.string.mission_name_longest, target)
        MissionKind.RIDES -> pluralStringResource(R.plurals.mission_name_rides, mission.target, target)
        MissionKind.ASCENT_M -> stringResource(R.string.mission_name_ascent, target)
        MissionKind.DAWN -> stringResource(R.string.badge_name_dawn)
    }
}

@Composable
private fun offerName(mission: Mission): String {
    val target = wholeNumber(mission.target)
    return when (mission.kind) {
        MissionKind.WEEK_KM -> stringResource(R.string.mission_offer_week_km, target)
        MissionKind.LONGEST_KM -> stringResource(R.string.mission_offer_longest, target)
        MissionKind.RIDES -> pluralStringResource(R.plurals.mission_offer_rides, mission.target, target)
        MissionKind.ASCENT_M -> stringResource(R.string.mission_offer_ascent, target)
        MissionKind.DAWN -> stringResource(R.string.badge_name_dawn)
    }
}

@Composable
private fun offerHint(kind: MissionKind): String = stringResource(
    when (kind) {
        MissionKind.WEEK_KM, MissionKind.ASCENT_M -> R.string.mission_hint_sum
        MissionKind.LONGEST_KM -> R.string.mission_hint_longest
        MissionKind.RIDES -> R.string.mission_hint_rides
        MissionKind.DAWN -> R.string.mission_hint_dawn
    },
)

/** "31 dari 45 km": never rounded up to a target that is not reached, with a decimal once it is. */
@Composable
private fun missionProgress(mission: Mission, value: Double, isDone: Boolean = false): String {
    val whole = wholeNumber(floor(value).toInt())
    val km = if (isDone) oneDecimal(value) else whole
    val target = wholeNumber(mission.target)
    return when (mission.kind) {
        MissionKind.WEEK_KM -> stringResource(R.string.badge_progress_km, km, target)
        MissionKind.LONGEST_KM -> stringResource(R.string.almost_longest, km, target)
        MissionKind.RIDES -> pluralStringResource(R.plurals.badge_progress_rides, mission.target, whole, target)
        MissionKind.ASCENT_M -> stringResource(R.string.badge_progress_m, whole, target)
        MissionKind.DAWN -> stringResource(R.string.mission_hint_dawn)
    }
}

/** "Targetnya 45 km minggu ini, dan kamu sudah 47,2 km." */
@Composable
internal fun missionRewardText(reward: MissionReward): String {
    val mission = reward.mission
    return when (mission.kind) {
        MissionKind.WEEK_KM, MissionKind.LONGEST_KM -> stringResource(
            R.string.mission_reward,
            missionName(mission),
            stringResource(R.string.mission_amount_km, oneDecimal(reward.value)),
        )
        MissionKind.ASCENT_M -> stringResource(
            R.string.mission_reward,
            missionName(mission),
            stringResource(R.string.mission_amount_m, wholeNumber(floor(reward.value).toInt())),
        )
        MissionKind.RIDES ->
            pluralStringResource(R.plurals.mission_reward_rides, mission.target, wholeNumber(mission.target))
        MissionKind.DAWN -> stringResource(R.string.mission_reward_dawn)
    }
}

@DrawableRes
private fun MissionKind.iconRes(): Int = when (this) {
    MissionKind.WEEK_KM -> UiR.drawable.ic_distance
    MissionKind.LONGEST_KM -> UiR.drawable.ic_target
    MissionKind.RIDES -> UiR.drawable.ic_nav_ride
    MissionKind.ASCENT_M -> UiR.drawable.ic_mountain
    MissionKind.DAWN -> UiR.drawable.ic_sunrise
}

/** "Minggu, 14 Februari". */
@Composable
private fun dayAndDate(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern(DAY_AND_DATE, appLocale()))

private const val DAY_AND_DATE = "EEEE, d MMMM"

/** Days after Monday. */
private const val SUNDAY = 6L

@ThemePreviews
@Composable
private fun MissionCardPreview() {
    val week = previewBadges().mission
    val picked = PickedMission(week.monday, Mission(MissionKind.WEEK_KM, 45))
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            MissionCard(week, onPick = {})
            MissionCard(week.copy(picked = picked, value = 31.4), onPick = {})
            MissionCard(week.copy(picked = picked.copy(done = MissionDone(1, 47.2))), onPick = {})
            NextMissionBadge(MissionReward(picked.mission, 47.2, done = 2, next = 5))
        }
    }
}
