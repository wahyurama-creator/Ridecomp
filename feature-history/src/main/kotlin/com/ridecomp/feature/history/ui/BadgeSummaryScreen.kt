package com.ridecomp.feature.history.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgeSummaryViewModel
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isLandscape
import com.ridecomp.ui.util.isNarrow
import org.koin.androidx.compose.koinViewModel

/** On Home: opens the badges counted from the rides before the update, once and never during a ride (T39.4). */
@Composable
fun BadgeSummaryPrompt(onShow: () -> Unit, viewModel: BadgeSummaryViewModel = koinViewModel()) {
    val isDue by viewModel.isDue.collectAsStateWithLifecycle()
    LaunchedEffect(isDue) {
        if (isDue) {
            viewModel.onShown()
            onShow()
        }
    }
}

@Composable
fun BadgeSummaryRoute(
    onOpenBadges: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BadgesViewModel = koinViewModel(),
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    BadgeSummaryScreen(overview, onOpenBadges, onClose, modifier)
}

/** [overview]: null while loading. */
@Composable
fun BadgeSummaryScreen(
    overview: BadgeOverview?,
    onOpenBadges: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(modifier = modifier) {
        if (overview == null) return@ScreenScaffold
        BadgeGrid(overview.earned.asReversed(), overview.bikeNames, Modifier.weight(1f), isClosed = false) {
            SummaryHeading(overview)
        }
        Foot {
            BigButton(stringResource(R.string.summary_all), onOpenBadges, size = BigButtonSize.SECONDARY)
            BigButton(
                stringResource(R.string.badges_close),
                onClose,
                style = BigButtonStyle.TEXT,
                size = BigButtonSize.TERTIARY,
            )
        }
    }
}

@Composable
private fun SummaryHeading(overview: BadgeOverview) {
    val badges = overview.earned.size
    val rides = overview.shelves.firstOrNull { it.group == BadgeGroup.RIDES }?.value?.toInt() ?: 0
    val stamps = overview.stamps.size
    val fromRides = pluralStringResource(R.plurals.summary_from_rides, rides, wholeNumber(rides))
    Column(
        modifier = Modifier.padding(top = RideCompDimens.spacingL, bottom = RideCompDimens.spacingS),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        Text(
            text = pluralStringResource(R.plurals.summary_title, badges, badges),
            style = RideCompTheme.typography.display,
            color = RideCompTheme.colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = if (stamps == 0) {
                fromRides
            } else {
                pluralStringResource(R.plurals.summary_and_stamps, stamps, fromRides, wholeNumber(stamps))
            },
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textTertiary,
        )
    }
}

/** Badges with their names below [heading], in the middle where they do not fill the page. */
@Composable
internal fun BadgeGrid(
    slots: List<BadgeSlot>,
    bikeNames: Map<String, String>,
    modifier: Modifier = Modifier,
    isClosed: Boolean,
    picture: Modifier = Modifier,
    heading: @Composable () -> Unit,
) {
    val columns = when {
        isNarrow() -> COLUMNS / 2
        isLandscape() -> COLUMNS * 2
        else -> COLUMNS
    }
    LazyVerticalGrid(
        // No empty columns beside a few badges.
        columns = GridCells.Fixed(columns.coerceAtMost(slots.size.coerceAtLeast(1))),
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = RideCompDimens.screenPaddingHorizontal),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap, Alignment.CenterVertically),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { heading() }
        items(slots, key = { it.id }) { slot ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
            ) {
                BadgePicture(slot, Modifier.widthIn(max = RideCompDimens.medalOnShelfMax).then(picture), isClosed)
                if (!isClosed) {
                    Text(
                        text = badgeName(slot, bikeNames),
                        style = RideCompTheme.typography.caption,
                        color = RideCompTheme.colors.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private const val COLUMNS = 4

@ThemePreviews
@Composable
private fun BadgeSummaryPreview() {
    RideCompPreview { BadgeSummaryScreen(previewBadges(), onOpenBadges = {}, onClose = {}) }
}
