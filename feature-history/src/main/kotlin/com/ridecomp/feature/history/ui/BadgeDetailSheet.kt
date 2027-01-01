package com.ridecomp.feature.history.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.ridecomp.core.config.Units.METERS_PER_KM
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeShelf
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.cities.CitySpot
import com.ridecomp.feature.history.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SheetAction
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One badge big: what it took and when, or how far it still is. Nothing when [id] is not there any more. */
@Composable
internal fun BadgeDetailSheet(
    overview: BadgeOverview,
    id: String,
    onShare: (BadgeSlot) -> Unit,
    onDismiss: () -> Unit,
    /** Null where no route can be made. */
    onMakeRoute: ((spotId: String) -> Unit)? = null,
) {
    val shelf = overview.shelves.firstOrNull { shelf -> shelf.slots.any { it.id == id } }
    val slot = shelf?.slots?.first { it.id == id }
        ?: overview.earned.firstOrNull { it.id == id }
        ?: overview.cities.firstNotNullOfOrNull { city -> (city.spots + city.whole).find { it.id == id } }
        ?: return
    val spot = slot.place?.spot
    val action = when {
        slot.isEarned -> SheetAction(
            label = stringResource(R.string.badges_share),
            onClick = { onShare(slot) },
            iconRes = UiR.drawable.ic_share,
        )
        spot != null && onMakeRoute != null ->
            SheetAction(label = stringResource(R.string.badges_route), onClick = { onMakeRoute(spot.id) })
        else -> null
    }
    RideCompBottomSheet(
        onDismissRequest = onDismiss,
        closeLabel = stringResource(R.string.badges_close),
        action = action,
    ) {
        if (spot != null && !slot.isEarned) OpenSpot(slot, spot) else BadgeDetail(slot, shelf, overview.bikeNames)
    }
}

@Composable
private fun ColumnScope.BadgeDetail(slot: BadgeSlot, shelf: BadgeShelf?, bikeNames: Map<String, String>) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    val center = Modifier.align(Alignment.CenterHorizontally)
    BadgeMedal(slot, center.size(RideCompDimens.medalDetail))
    Text(
        text = badgeName(slot, bikeNames),
        style = typography.title,
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = center.padding(top = RideCompDimens.spacingSm).semantics { heading() },
    )
    Text(
        text = badgeText(slot),
        style = typography.body,
        color = colors.textTertiary,
        textAlign = TextAlign.Center,
        modifier = center.padding(top = RideCompDimens.spacingXs),
    )
    Text(
        text = slot.earned?.let { earnedLine(it) } ?: stringResource(R.string.badges_not_yet),
        style = typography.caption,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = center.padding(top = RideCompDimens.spacingS),
    )
    val next = shelf?.next?.takeIf { slot.isEarned }
    val wanted = if (slot.isEarned) next else slot
    val progress = wanted?.let { badgeProgress(shelf ?: return@let null, it) } ?: return
    RideCompCard(modifier = Modifier.padding(top = RideCompDimens.spacingM)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            if (next != null) BadgeMedal(next, Modifier.size(RideCompDimens.medalBesideText))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
            ) {
                if (next != null) {
                    Text(
                        text = stringResource(R.string.badges_next, badgeName(next, bikeNames)),
                        style = typography.bodyStrong,
                        color = colors.textPrimary,
                    )
                }
                Text(text = progress, style = typography.caption, color = colors.textSecondary)
                ShareBar(((shelf?.valueFor(wanted) ?: 0.0) / (wanted.target ?: 1)).toFloat())
            }
        }
    }
}

/** A spot still to reach: where it is, and what to do there. */
@Composable
private fun ColumnScope.OpenSpot(slot: BadgeSlot, spot: CitySpot) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    val center = Modifier.align(Alignment.CenterHorizontally)
    BadgeMedal(slot, center.size(RideCompDimens.medalDetail))
    Text(
        text = badgeName(slot),
        style = typography.title,
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = center.padding(top = RideCompDimens.spacingSm).semantics { heading() },
    )
    Text(
        text = slot.climb?.let {
            stringResource(R.string.city_spot_climb, spot.area, oneDecimal(it.lengthM / METERS_PER_KM))
        } ?: spot.area,
        style = typography.caption,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = center.padding(top = RideCompDimens.spacingXs),
    )
    RideCompCard(modifier = Modifier.padding(top = RideCompDimens.spacingM)) {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
            Text(stringResource(R.string.badge_how), style = typography.bodyStrong, color = colors.textPrimary)
            Text(badgeText(slot), style = typography.body, color = colors.textTertiary)
        }
    }
}

/** How much of a target is done. */
@Composable
internal fun ShareBar(share: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { share.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth(),
        color = RideCompTheme.colors.accent,
        trackColor = RideCompTheme.colors.divider,
    )
}

/** "Kamis, 11 Februari 2027 · Gowes Ngabuburit"; the date alone once the ride is gone. */
@Composable
private fun earnedLine(badge: EarnedBadge): String {
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(appLocale())
        .format(Instant.ofEpochMilli(badge.earnedAtMs).atZone(ZoneId.systemDefault()))
    return badge.rideName?.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.badges_date_and_ride, date, it) } ?: date
}
