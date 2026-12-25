package com.ridecomp.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.ridecomp.ui.R
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.rideDate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** One ride to pick, its [speed] (with unit) and [time] ready to show. */
@Immutable
data class RidePickItem(
    val id: Long,
    val startedAtMs: Long,
    val time: String,
    val speed: String,
    val heartRateBpm: Int?,
    val isFastest: Boolean,
)

/** Texts of a [RidePickSheet]. */
@Immutable
data class RidePickTexts(val title: String, val text: String, val confirm: String)

/** Picks an earlier ride on a route (T29.1b ghost, T29.2 comparison): the choice counts once it is confirmed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RidePickSheet(
    rides: ImmutableList<RidePickItem>,
    selectedId: Long?,
    texts: RidePickTexts,
    onSelect: (id: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    RideCompBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        title = texts.title,
    ) {
        RidePickContent(rides, selectedId, texts, onSelect)
    }
}

@Composable
private fun ColumnScope.RidePickContent(
    rides: ImmutableList<RidePickItem>,
    selected: Long?,
    texts: RidePickTexts,
    onSelect: (id: Long) -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf(selected) }
    Column(
        modifier = Modifier.weight(1f, fill = false),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Text(
            text = texts.text,
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textSecondary,
        )
        // The button stays on screen; only a long list scrolls.
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            items(rides, key = { it.id }) { ride ->
                RidePickRow(ride, isSelected = ride.id == selectedId, onClick = { selectedId = ride.id })
            }
        }
        BigButton(text = texts.confirm, onClick = { selectedId?.let(onSelect) })
    }
}

@Composable
private fun RidePickRow(ride: RidePickItem, isSelected: Boolean, onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    val heartRateText = ride.heartRateBpm?.let { stringResource(R.string.ride_pick_hr, it) }
        ?: stringResource(R.string.ride_pick_no_hr)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(shape)
            .background(colors.surfaceRaised)
            .border(RideCompDimens.borderSelected, if (isSelected) colors.accent else colors.surfaceRaised, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rideDate(ride.startedAtMs),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            Text(
                text = "${ride.speed} · $heartRateText",
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
            if (ride.isFastest) Badge(stringResource(R.string.ride_pick_fastest), tone = BadgeTone.OK)
        }
        Text(
            text = ride.time,
            style = RideCompTheme.typography.statValue,
            color = colors.textPrimary,
        )
    }
}

@ThemePreviews
@Composable
private fun RidePickSheetPreview() {
    val rides = persistentListOf(
        RidePickItem(1, 1_797_037_200_000, "1:32:40", "27.6 km/h", heartRateBpm = 151, isFastest = true),
        RidePickItem(2, 1_795_914_000_000, "1:34:58", "26.9 km/h", heartRateBpm = null, isFastest = false),
    )
    RideCompPreview {
        Column {
            RidePickContent(
                rides = rides,
                selected = 1,
                texts = RidePickTexts("Compare with", "Other rides on Loop Pagi.", "Compare"),
                onSelect = {},
            )
        }
    }
}
