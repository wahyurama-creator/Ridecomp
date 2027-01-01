package com.ridecomp.feature.history.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.cities.CityShelf
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import org.koin.androidx.compose.koinViewModel

/** Every city with badges (T39.10b, mockup 07): the one with the most of them, then the others. */
@Composable
fun CitiesRoute(
    onBack: () -> Unit,
    onOpenCity: (cityId: String) -> Unit,
    onOpenNew: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BadgesViewModel = koinViewModel(),
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    CitiesScreen(overview, onBack, onOpenCity, onOpenNew, modifier)
}

/** [overview]: null while loading. */
@Composable
fun CitiesScreen(
    overview: BadgeOverview?,
    onBack: () -> Unit,
    onOpenCity: (cityId: String) -> Unit,
    /** To the badges the rider has not opened yet. */
    onOpenNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(modifier = modifier, title = stringResource(R.string.cities_title), onBack = onBack) {
        if (overview == null) return@ScreenScaffold
        BadgeSheets(overview, onOpenNew) { onOpenBadge -> CityList(overview, onOpenCity, onOpenBadge) }
    }
}

@Composable
private fun CityList(overview: BadgeOverview, onOpenCity: (String) -> Unit, onOpenBadge: (BadgeSlot) -> Unit) {
    val cities = overview.cities
    val columns = spotColumns()
    LazyColumn(
        contentPadding = PaddingValues(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            bottom = RideCompDimens.screenPaddingBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
    ) {
        cities.firstOrNull()?.let { first ->
            val isMost = first.earned > 0 && cities.size > 1
            section(if (isMost) R.string.cities_most else R.string.cities_first)
            item { FirstCity(first, onClick = { onOpenCity(first.city.id) }) }
        }
        if (cities.size > 1) {
            section(R.string.cities_others)
            item { OtherCities(cities.drop(1), onOpenCity) }
        }
        if (overview.unlisted.isNotEmpty()) {
            section(R.string.cities_unlisted)
            items(overview.unlisted.chunked(columns)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
                    row.forEach { SpotCard(it, overview.streak.today, { onOpenBadge(it) }, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.cities_more_come),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun FirstCity(shelf: CityShelf, onClick: () -> Unit) {
    RideCompCard(onClick = onClick) {
        CardHeading(shelf.city.name, cityCount(shelf))
        val shown = shelf.spots.sortedByDescending { it.isEarned }.take(SHIELDS_IN_CARD)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
        ) {
            shown.forEach { slot ->
                BadgeMedal(slot, Modifier.weight(1f, fill = false).widthIn(max = RideCompDimens.medalOnShelfMax))
            }
            repeat(SHIELDS_IN_CARD - shown.size) { Spacer(Modifier.weight(1f)) }
        }
        ShareBar(shelf.earned.toFloat() / shelf.spots.size)
    }
}

// shortcut: all rows at once, fine for some dozens of cities; give each its own item when there are more.
@Composable
private fun OtherCities(shelves: List<CityShelf>, onOpenCity: (String) -> Unit) {
    ListCard {
        shelves.forEachIndexed { index, shelf ->
            ListCardRow(
                title = shelf.city.name,
                subtitle = if (shelf.earned > 0) cityCount(shelf) else knownSpots(shelf),
                onClick = { onOpenCity(shelf.city.id) },
                hasDivider = index < shelves.lastIndex,
                leading = {
                    BadgeMedal(shelf.spots.maxBy { it.isEarned }, Modifier.size(RideCompDimens.medalBesideText))
                },
            )
        }
    }
}

/** "3 dari 8 badge". */
@Composable
private fun cityCount(shelf: CityShelf): String {
    val total = shelf.spots.size
    return pluralStringResource(R.plurals.city_count, total, wholeNumber(shelf.earned), wholeNumber(total))
}

/** "Warung Ijo, Cinomati, dan lainnya". */
@Composable
private fun knownSpots(shelf: CityShelf): String {
    val names = shelf.city.spots.take(SPOTS_NAMED).joinToString { it.name }
    return if (shelf.spots.size > SPOTS_NAMED) stringResource(R.string.city_spots_more, names) else names
}

private const val SHIELDS_IN_CARD = 5
private const val SPOTS_NAMED = 2

@ThemePreviews
@Composable
private fun CitiesScreenPreview() {
    RideCompPreview { CitiesScreen(previewBadges(), onBack = {}, onOpenCity = {}, onOpenNew = {}) }
}
