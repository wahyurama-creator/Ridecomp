package com.ridecomp.feature.history.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.SentRide
import com.ridecomp.core.model.StravaStatus
import com.ridecomp.core.model.StravaUpload
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiEvent
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiState
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isNarrow

private const val UP_TO_RIGHT_DEG = 90f

/**
 * A ride gone on with after its upload (T37.4, D-345): what Strava has against the ride as it is now. Strava
 * cannot replace an activity, so the rider deletes the old one there and sends the ride again.
 */
@Composable
internal fun StravaOutdatedCard(
    state: ActivityDetailUiState,
    now: RideTotals,
    format: UnitFormatter,
    onEvent: (ActivityDetailUiEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActivity: (Long) -> Unit,
) {
    val old = state.outdatedOnStrava ?: return
    val upload = state.stravaUpload ?: return
    val isConnected = state.stravaStatus is StravaStatus.Connected
    val colors = RideCompTheme.colors
    RideCompCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            IconTile(UiR.drawable.ic_upload, tint = colors.warnText)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.detail_strava_outdated_title),
                    style = RideCompTheme.typography.cardTitle,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(upload.statusText(isConnected)),
                    style = RideCompTheme.typography.caption,
                    color = if (upload.isRefused) colors.danger else colors.textSecondary,
                )
            }
        }
        Comparison(old, SentRide(now), format)
        val view: @Composable (Modifier) -> Unit = { modifier ->
            BigButton(
                text = stringResource(R.string.detail_strava_view),
                onClick = { upload.stravaActivityId?.let(onOpenActivity) },
                modifier = modifier,
                style = BigButtonStyle.RAISED,
                size = BigButtonSize.COMPACT,
            )
        }
        val send: @Composable (Modifier) -> Unit = { modifier ->
            BigButton(
                text = stringResource(R.string.detail_strava_upload_again),
                onClick = { if (isConnected) onEvent(ActivityDetailUiEvent.UploadToStrava) else onOpenSettings() },
                modifier = modifier,
                isEnabled = !isConnected || !upload.isOnItsWay,
                size = BigButtonSize.COMPACT,
            )
        }
        if (isNarrow()) {
            view(Modifier)
            send(Modifier)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
                view(Modifier.weight(1f))
                send(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Comparison(old: SentRide, now: SentRide, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceRaised, RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
            .padding(horizontal = RideCompDimens.cardPaddingVertical, vertical = RideCompDimens.cardGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
    ) {
        Version(stringResource(R.string.history_on_strava), old, format, colors.textSecondary, Modifier.weight(1f))
        // Decorative: the labels say which is which.
        Icon(
            painter = painterResource(UiR.drawable.ic_arrow_up),
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(RideCompDimens.iconSize).rotate(UP_TO_RIGHT_DEG),
        )
        Version(stringResource(R.string.detail_in_ridecomp), now, format, colors.textPrimary, Modifier.weight(1f))
    }
}

@Composable
private fun Version(label: String, ride: SentRide, format: UnitFormatter, color: Color, modifier: Modifier) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(text = label, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
        NumberWithLabel(
            value = format.distance(ride.distanceM),
            unit = format.distanceUnit,
            label = format.duration(ride.movingS * Units.MS_PER_SECOND),
            style = RideCompTheme.typography.title,
            color = color,
        )
    }
}

/** Being sent or processed; one waiting for internet can be tried again. */
private val StravaUpload.isOnItsWay: Boolean
    get() = state == StravaUploadState.PROCESSING || (state == StravaUploadState.QUEUED && error == null)

private val StravaUpload.isRefused: Boolean
    get() = state == StravaUploadState.DUPLICATE || state == StravaUploadState.FAILED

@StringRes
private fun StravaUpload.statusText(isConnected: Boolean): Int = when {
    !isConnected -> R.string.detail_strava_connect_first
    else -> when (state) {
        StravaUploadState.QUEUED -> error.queuedText()
        StravaUploadState.PROCESSING -> R.string.detail_strava_processing
        StravaUploadState.FAILED -> error.failedText()
        StravaUploadState.DUPLICATE -> R.string.detail_strava_outdated_still_there
        StravaUploadState.DONE -> R.string.detail_strava_outdated_text
    }
}

@ThemePreviews
@Composable
private fun StravaOutdatedCardPreview() {
    val upload = StravaUpload(1, StravaUploadState.DONE, 77, 900, sent = SentRide(24_410.0, 3_186))
    RideCompPreview {
        StravaOutdatedCard(
            state = ActivityDetailUiState(
                activity = PREVIEW_RIDE,
                stravaStatus = StravaStatus.Connected(athleteName = null),
                stravaUpload = upload,
            ),
            now = PREVIEW_RIDE.totals,
            format = UnitFormatter(UnitSystem.METRIC),
            onEvent = {},
            onOpenSettings = {},
            onOpenActivity = {},
        )
    }
}

private val PREVIEW_RIDE = Activity(
    id = 1,
    uuid = "u",
    name = "Gowes Pagi",
    status = ActivityStatus.FINISHED,
    startedAtMs = 0,
    endedAtMs = 0,
    totals = RideTotals(distanceM = 31_870.0, movingS = 4_182),
    lastCheckpointAtMs = 0,
)
