package com.ridecomp.feature.history.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.cities.CityPlace
import com.ridecomp.core.engine.cities.CityShelf
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isLandscape
import java.time.LocalDate
import org.koin.androidx.compose.koinViewModel

/** The badges of one city (T39.10b, mockup 07): its climbs, then its places. */
@Composable
fun CityRoute(
    cityId: String,
    onBack: () -> Unit,
    onOpenNew: () -> Unit,
    onMakeRoute: (spotId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BadgesViewModel = koinViewModel(),
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    CityScreen(cityId, overview, onBack, onOpenNew, onMakeRoute, modifier)
}

/** [overview]: null while loading. */
@Composable
fun CityScreen(
    cityId: String,
    overview: BadgeOverview?,
    onBack: () -> Unit,
    /** To the badges the rider has not opened yet. */
    onOpenNew: () -> Unit,
    /** Draws the way to a spot the rider still has to reach. */
    onMakeRoute: (spotId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shelf = overview?.cities?.find { it.city.id == cityId }
    ScreenScaffold(
        modifier = modifier,
        title = shelf?.city?.name ?: stringResource(R.string.cities_title),
        onBack = onBack,
    ) {
        if (shelf == null) return@ScreenScaffold
        BadgeSheets(overview, onOpenNew, onMakeRoute) { onOpen -> SpotGrid(shelf, overview.streak.today, onOpen) }
    }
}

/** [content] with the sheet of the badge it opens, and then that to share it. */
@Composable
internal fun BadgeSheets(
    overview: BadgeOverview,
    onOpenNew: () -> Unit,
    onMakeRoute: ((spotId: String) -> Unit)? = null,
    content: @Composable (onOpen: (BadgeSlot) -> Unit) -> Unit,
) {
    // The id, so the sheet is there again after turning the screen.
    var openBadge by rememberSaveable { mutableStateOf<String?>(null) }
    var sharedBadge by rememberSaveable { mutableStateOf<String?>(null) }
    content { if (it.isUnopened) onOpenNew() else openBadge = it.id }
    openBadge?.let { id ->
        BadgeDetailSheet(
            overview,
            id,
            onShare = {
                sharedBadge = id
                openBadge = null
            },
            onDismiss = { openBadge = null },
            onMakeRoute = onMakeRoute?.let { makeRoute ->
                { spotId ->
                    openBadge = null
                    makeRoute(spotId)
                }
            },
        )
    }
    overview.earned.firstOrNull { it.id == sharedBadge }?.let {
        BadgeShareSheet(it, onDismiss = { sharedBadge = null }, overview.bikeNames)
    }
}

@Composable
private fun SpotGrid(shelf: CityShelf, today: LocalDate, onOpen: (BadgeSlot) -> Unit) {
    val (climbs, places) = shelf.spots.partition { it.climb != null }
    LazyVerticalGrid(
        columns = GridCells.Fixed(spotColumns()),
        contentPadding = PaddingValues(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            bottom = RideCompDimens.screenPaddingBottom,
        ),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            val whole = shelf.whole
            CityProgressCard(
                whole,
                title = badgeName(whole),
                text = whole.earned?.let { badgeDate(it, today) } ?: badgeText(whole),
                onClick = { onOpen(whole) },
            )
        }
        spots(R.string.city_climbs, climbs, today, onOpen)
        spots(R.string.city_places, places, today, onOpen)
    }
}

private fun LazyGridScope.spots(
    @StringRes titleRes: Int,
    slots: List<BadgeSlot>,
    today: LocalDate,
    onOpen: (BadgeSlot) -> Unit,
) {
    if (slots.isEmpty()) return
    item(span = { GridItemSpan(maxLineSpan) }) {
        SectionHeader(stringResource(titleRes), horizontalPadding = RideCompDimens.none)
    }
    items(slots, key = { it.id }) { SpotCard(it, today, onClick = { onOpen(it) }) }
}

/** How far the rider is with the whole city, with its badge in front. */
@Composable
internal fun CityProgressCard(whole: BadgeSlot, title: String, text: String? = null, onClick: (() -> Unit)? = null) {
    val place = whole.place ?: return
    RideCompCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            BadgeMedal(whole, Modifier.size(RideCompDimens.medalOfCity))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = RideCompTheme.typography.bodyStrong, color = RideCompTheme.colors.textPrimary)
                text?.let {
                    Text(it, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
                }
                StepBar(place.earned, place.total, Modifier.padding(top = RideCompDimens.spacingS))
            }
        }
    }
}

/** "Semarang 3 dari 8", under a badge that was just opened. */
@Composable
internal fun CityProgressCard(place: CityPlace) {
    CityProgressCard(
        whole = BadgeSlot(
            BadgeGroup.CITY,
            place.city.id,
            // The badge itself is not at hand here; in colour as soon as every spot is there.
            earned = EarnedBadge(BadgeGroup.CITY.id(place.city.id), 0, rideId = null, openedAtMs = 0)
                .takeIf { place.earned == place.total },
            place = place,
        ),
        title = stringResource(
            R.string.city_progress,
            place.city.name,
            wholeNumber(place.earned),
            wholeNumber(place.total),
        ),
    )
}

/** A spot with its short name, and when the rider was there. */
@Composable
internal fun SpotCard(slot: BadgeSlot, today: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    RideCompCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BadgeMedal(slot, Modifier.size(RideCompDimens.medalOnCard).padding(bottom = RideCompDimens.spacingXs))
            Text(
                text = when {
                    slot.isUnopened -> stringResource(R.string.reward_new)
                    else -> slot.place?.spot?.name ?: badgeName(slot)
                },
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = slot.earned?.let { badgeDate(it, today) } ?: stringResource(R.string.city_spot_open),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
internal fun spotColumns(): Int = if (isLandscape()) SPOTS_IN_ROW * 2 else SPOTS_IN_ROW

internal fun LazyListScope.section(@StringRes titleRes: Int) {
    item { SectionHeader(stringResource(titleRes), horizontalPadding = RideCompDimens.none) }
}

private const val SPOTS_IN_ROW = 2

@ThemePreviews
@Composable
private fun CityScreenPreview() {
    RideCompPreview {
        CityScreen("semarang", previewBadges(), onBack = {}, onOpenNew = {}, onMakeRoute = {})
    }
}
