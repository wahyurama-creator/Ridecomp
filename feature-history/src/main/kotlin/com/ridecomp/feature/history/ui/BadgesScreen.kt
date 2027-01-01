package com.ridecomp.feature.history.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeShelf
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.StatGrid
import com.ridecomp.ui.component.StatItem
import com.ridecomp.ui.component.shortDate
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isNarrow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.collections.immutable.persistentListOf
import org.koin.androidx.compose.koinViewModel

/** The collection (T39.3, mockup T39.1): the latest badges, what goes on now, and every badge. */
@Composable
fun BadgesRoute(
    onBack: () -> Unit,
    onOpenPassport: () -> Unit,
    onOpenCities: () -> Unit,
    onOpenNew: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BadgesViewModel = koinViewModel(),
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    BadgesScreen(
        overview,
        onBack,
        onOpenPassport,
        onOpenCities,
        onOpenNew,
        onPickMission = { mission -> overview?.let { viewModel.pickMission(it.mission.monday, mission) } },
        modifier,
    )
}

/** [overview]: null while loading. */
@Composable
fun BadgesScreen(
    overview: BadgeOverview?,
    onBack: () -> Unit,
    onOpenPassport: () -> Unit,
    /** To the badges of cities (T39.10b). */
    onOpenCities: () -> Unit,
    /** To the badges the rider has not opened yet (T39.4). */
    onOpenNew: () -> Unit,
    onPickMission: (Mission) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isStreakOpen by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(modifier = modifier, title = stringResource(R.string.badges_title), onBack = onBack) {
        if (overview != null) {
            BadgeSheets(overview, onOpenNew) { onOpenBadge ->
                BadgeList(
                    overview,
                    onOpenBadge = onOpenBadge,
                    onOpenNew = onOpenNew,
                    onOpenStreak = { isStreakOpen = true },
                    onPickMission = onPickMission,
                    onOpenPassport = onOpenPassport,
                    onOpenCities = onOpenCities,
                )
            }
            if (isStreakOpen) {
                StreakSheet(overview.streak, overview.mission, onPickMission, onDismiss = { isStreakOpen = false })
            }
        }
    }
}

@Composable
private fun BadgeList(
    overview: BadgeOverview,
    onOpenBadge: (BadgeSlot) -> Unit,
    onOpenNew: () -> Unit,
    onOpenStreak: () -> Unit,
    onPickMission: (Mission) -> Unit,
    onOpenPassport: () -> Unit,
    onOpenCities: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            bottom = RideCompDimens.screenPaddingBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
    ) {
        if (overview.unopened.isNotEmpty()) item { NewBadges(overview.unopened, onOpenNew) }
        item { Totals(overview) }
        if (overview.earned.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.badges_recent), horizontalPadding = RideCompDimens.none) }
            item { RecentBadges(overview, onOpenBadge) }
        }
        item { SectionHeader(stringResource(R.string.badges_now), horizontalPadding = RideCompDimens.none) }
        item { StreakCard(overview.streak, onOpenStreak) }
        item { MissionCard(overview.mission, onPickMission) }
        item { PassportCard(overview.passport, onOpenPassport) }
        item { SectionHeader(stringResource(R.string.badges_all), horizontalPadding = RideCompDimens.none) }
        item {
            ListCard {
                overview.shelves.forEachIndexed { index, shelf ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = RideCompDimens.dividerThickness,
                            color = RideCompTheme.colors.divider,
                        )
                    }
                    if (shelf.group == BadgeGroup.SPOT) {
                        CityShelfRow(shelf, onOpenCities)
                    } else {
                        Shelf(shelf, overview.bikeNames, onOpenBadge)
                    }
                }
            }
        }
    }
}

/** "2 badge belum dibuka". */
@Composable
private fun NewBadges(slots: List<BadgeSlot>, onClick: () -> Unit) {
    RideCompCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            BadgeMedal(slots.first(), Modifier.size(RideCompDimens.medalBesideText), isClosed = true)
            CardHeading(
                title = pluralStringResource(R.plurals.badges_unopened, slots.size, slots.size),
                subtitle = stringResource(R.string.reward_tap),
            )
        }
    }
}

@Composable
private fun Totals(overview: BadgeOverview) {
    val weeks = overview.streak.streak.weeks
    StatGrid(
        persistentListOf(
            StatItem(stringResource(R.string.badges_count), wholeNumber(overview.earned.size)),
            StatItem(stringResource(R.string.badges_stamps), wholeNumber(overview.stamps.size)),
            StatItem(
                stringResource(R.string.badges_streak),
                wholeNumber(weeks),
                unit = pluralStringResource(R.plurals.streak_week_unit, weeks),
            ),
        ),
    )
}

/** Beside each other, or each with its name beside it where the names would break. */
@Composable
private fun RecentBadges(overview: BadgeOverview, onOpen: (BadgeSlot) -> Unit) {
    val recent = overview.earned.take(RECENT_BADGES)
    if (isNarrow()) {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            recent.forEach { slot ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(slot) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
                ) {
                    BadgeMedal(slot, Modifier.size(RideCompDimens.medalBesideText))
                    Column { RecentLabel(slot, overview) }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            recent.forEach { slot ->
                Column(
                    modifier = Modifier.weight(1f).clickable(role = Role.Button) { onOpen(slot) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BadgeMedal(
                        slot,
                        Modifier.widthIn(max = RideCompDimens.medalRecent).padding(bottom = RideCompDimens.spacingS),
                    )
                    RecentLabel(slot, overview, TextAlign.Center)
                }
            }
            repeat(RECENT_BADGES - recent.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun RecentLabel(slot: BadgeSlot, overview: BadgeOverview, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text = if (slot.isUnopened) stringResource(R.string.reward_new) else badgeName(slot, overview.bikeNames),
        style = RideCompTheme.typography.bodyStrong,
        color = RideCompTheme.colors.textPrimary,
        textAlign = textAlign,
    )
    slot.earned?.let {
        Text(
            text = badgeDate(it, overview.streak.today),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
            textAlign = textAlign,
        )
    }
}

/** "Hari ini" or "23 Jan". */
@Composable
internal fun badgeDate(badge: EarnedBadge, today: LocalDate): String {
    val zone = ZoneId.systemDefault()
    val isToday = Instant.ofEpochMilli(badge.earnedAtMs).atZone(zone).toLocalDate() == today
    return if (isToday) {
        stringResource(UiR.string.day_today)
    } else {
        shortDate(badge.earnedAtMs, today.atStartOfDay(zone).toInstant().toEpochMilli())
    }
}

/** One kind of badges, six in a row at most; each medal opens its sheet. */
@Composable
private fun Shelf(shelf: BadgeShelf, bikeNames: Map<String, String>, onOpen: (BadgeSlot) -> Unit) {
    ShelfFrame(shelf, bikeNames) {
        shelf.slots.chunked(MEDALS_IN_ROW).forEach { row ->
            Row {
                row.forEach { slot ->
                    val name = badgeName(slot, bikeNames)
                    val description = when {
                        slot.isUnopened -> stringResource(R.string.badges_medal_closed)
                        slot.isEarned -> name
                        else -> stringResource(R.string.badges_medal_locked, name)
                    }
                    BadgeMedal(
                        slot,
                        Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = RideCompDimens.medalOnShelfMax)
                            .clickable(role = Role.Button) { onOpen(slot) }
                            .padding(MEDAL_INSET),
                        description = description,
                    )
                }
                repeat(MEDALS_IN_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The first city with the medals the rider has in front; the whole row opens the page of all cities. */
@Composable
private fun CityShelfRow(shelf: BadgeShelf, onClick: () -> Unit) {
    ShelfFrame(shelf, emptyMap(), Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row {
            val shown = shelf.slots.take(MEDALS_IN_ROW)
            shown.forEach {
                BadgeMedal(
                    it,
                    Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = RideCompDimens.medalOnShelfMax)
                        .padding(MEDAL_INSET),
                )
            }
            repeat(MEDALS_IN_ROW - shown.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Title and progress over the medals of a shelf. */
@Composable
private fun ShelfFrame(
    shelf: BadgeShelf,
    bikeNames: Map<String, String>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.padding(
            horizontal = RideCompDimens.cardPaddingHorizontal,
            vertical = RideCompDimens.spacingSm,
        ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(shelf.group.titleRes()),
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = shelfProgress(shelf, bikeNames),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
        content()
    }
}

/** A badge as [BadgeSheets] keeps it. */
internal val BadgeSlot.id: String get() = group.id(key)

private const val RECENT_BADGES = 3
private const val MEDALS_IN_ROW = 6

/** Around each medal, inside its touch area. */
private val MEDAL_INSET = RideCompDimens.spacingXs

@ThemePreviews
@Composable
private fun BadgesScreenPreview() {
    RideCompPreview {
        BadgesScreen(
            previewBadges(),
            onBack = {},
            onOpenPassport = {},
            onOpenCities = {},
            onOpenNew = {},
            onPickMission = {},
        )
    }
}
