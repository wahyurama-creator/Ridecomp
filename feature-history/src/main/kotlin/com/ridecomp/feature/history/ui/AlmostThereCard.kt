package com.ridecomp.feature.history.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.NextBadge
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import org.koin.androidx.compose.koinViewModel

/** "Sedikit lagi" in the detail of the newest ride (T39.4); nothing on an older one or without a near target. */
@Composable
fun AlmostThereEntry(
    activityId: Long,
    onOpenBadges: () -> Unit,
    onOpenPassport: () -> Unit,
    viewModel: BadgesViewModel = koinViewModel(),
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val next = overview?.takeIf { it.lastRideId == activityId }?.almostThere ?: return
    AlmostThereCard(
        next,
        overview?.bikeNames.orEmpty(),
        onClick = if (next.slot.group == BadgeGroup.STAMP) onOpenPassport else onOpenBadges,
    )
}

/** The nearest badge or stamp still to get; with its bar where it opens a page. */
@Composable
internal fun AlmostThereCard(next: NextBadge, bikeNames: Map<String, String>, onClick: (() -> Unit)? = null) {
    val colors = RideCompTheme.colors
    RideCompCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            BadgePicture(next.slot, Modifier.size(RideCompDimens.medalBesideText))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.almost_title),
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                )
                Text(
                    text = almostText(next, bikeNames),
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                )
                if (onClick != null) {
                    ShareBar(next.share.toFloat(), Modifier.padding(top = RideCompDimens.spacingS))
                }
            }
            if (onClick != null) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(RideCompDimens.iconSize),
                )
            }
        }
    }
}

/** The medal, or the stamp of a city. */
@Composable
internal fun BadgePicture(slot: BadgeSlot, modifier: Modifier = Modifier, isClosed: Boolean = slot.isUnopened) {
    val city = slot.city
    if (city != null && !isClosed) {
        CityStamp(city, slot.isEarned, modifier)
    } else {
        BadgeMedal(slot, modifier, isClosed = isClosed)
    }
}

/** "24 km lagi ke Pematangsiantar". */
@Composable
private fun almostText(next: NextBadge, bikeNames: Map<String, String>): String {
    val name = badgeName(next.slot, bikeNames)
    val toGo = wholeNumber(next.toGo)
    return when (next.slot.group) {
        BadgeGroup.LONGEST_RIDE -> longestText(next)
        BadgeGroup.ASCENT -> stringResource(R.string.almost_ascent, toGo, name)
        BadgeGroup.RIDES -> pluralStringResource(R.plurals.almost_rides, next.toGo, toGo, name)
        BadgeGroup.STREAK -> pluralStringResource(R.plurals.almost_weeks, next.toGo, toGo, name)
        BadgeGroup.MISSION -> pluralStringResource(R.plurals.almost_missions, next.toGo, toGo, name)
        BadgeGroup.STAMP -> stringResource(R.string.passport_to_go, toGo, next.slot.city?.name.orEmpty())
        BadgeGroup.EVENT -> when (next.slot.event?.event?.challenge?.kind) {
            ChallengeKind.TOTAL_KM -> stringResource(R.string.almost_bike, toGo, name)
            ChallengeKind.LONGEST_KM -> longestText(next)
            ChallengeKind.RIDES, null -> pluralStringResource(R.plurals.almost_rides, next.toGo, toGo, name)
        }
        // The others have nothing to count, so they are never the nearest.
        BadgeGroup.BIKE, BadgeGroup.MONTH, BadgeGroup.MOMENT, BadgeGroup.SECRET, BadgeGroup.PASSPORT,
        BadgeGroup.SPOT, BadgeGroup.CITY,
        -> stringResource(R.string.almost_bike, toGo, name)
    }
}

/** "42 dari 50 km di satu ride". */
@Composable
private fun longestText(next: NextBadge): String {
    val target = next.slot.target ?: 0
    return stringResource(R.string.almost_longest, wholeNumber(target - next.toGo), wholeNumber(target))
}

@ThemePreviews
@Composable
private fun AlmostThereCardPreview() {
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            AlmostThereCard(previewNext(), emptyMap(), onClick = {})
            AlmostThereCard(NextBadge(BadgeSlot(BadgeGroup.LONGEST_RIDE, "50"), 0.84, 8), emptyMap())
        }
    }
}
