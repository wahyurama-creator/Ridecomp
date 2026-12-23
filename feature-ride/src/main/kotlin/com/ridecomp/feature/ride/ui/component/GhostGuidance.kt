package com.ridecomp.feature.ride.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.ridecomp.core.engine.ghost.GhostPhase
import com.ridecomp.core.engine.ghost.GhostStatus
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.model.GhostLead
import com.ridecomp.feature.ride.model.MetricUnitLabels
import com.ridecomp.feature.ride.model.RideMetric
import com.ridecomp.feature.ride.model.deltaText
import com.ridecomp.feature.ride.model.gap
import com.ridecomp.feature.ride.model.ghostShortDate
import com.ridecomp.feature.ride.model.lead
import com.ridecomp.feature.ride.model.shownGapM
import com.ridecomp.feature.ride.model.withFallbacks
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.DataField
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** The race in one line above the other pages (T29.1b, mockups 9.4 and 9.9). */
@Composable
fun GhostStrip(status: GhostStatus, formatter: UnitFormatter, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    val color = leadColor(status.lead())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.ghostStripHeight)
            .background(colors.surface)
            .padding(horizontal = RideCompDimens.spacingM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Icon(
            painter = painterResource(UiR.drawable.ic_ghost),
            contentDescription = null,
            tint = colors.track,
            modifier = Modifier.size(RideCompDimens.iconSize),
        )
        Text(
            text = stringResource(status.stateRes()),
            style = RideCompTheme.typography.bodyStrong,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(text = status.deltaText(formatter), style = RideCompTheme.typography.statValue, color = color)
    }
}

/**
 * Ghost page (T29.1b, mockups 9.3 and 9.5): the time ahead of or behind the ghost, how far away it is, both on the
 * route, and four live values that give way on a short screen.
 */
@Composable
fun GhostPage(live: State<LiveRide>, formatter: UnitFormatter, labels: MetricUnitLabels) {
    val status = live.value.ghost ?: return
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingXs),
    ) {
        val dataRows = when {
            maxHeight >= RideCompDimens.ghostTwoDataRowsMinHeight -> MAX_DATA_ROWS
            maxHeight >= RideCompDimens.ghostOneDataRowMinHeight -> 1
            else -> 0
        }
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            RaceCard(status, live.value.route, formatter, Modifier.weight(RACE_WEIGHT))
            DataRows(dataRows, live, formatter, labels, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RaceCard(status: GhostStatus, route: RouteProgress?, formatter: UnitFormatter, modifier: Modifier) {
    val color = leadColor(status.lead())
    Column(
        modifier = modifier.card().padding(bottom = RideCompDimens.spacingSm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        DataField(
            label = stringResource(R.string.ride_ghost_title, ghostShortDate(status.startedAtMs)),
            value = status.deltaText(formatter),
            isHero = true,
            valueColor = color,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        Text(
            text = stringResource(status.stateRes()).uppercase(),
            style = RideCompTheme.typography.cardTitle,
            color = color,
            textAlign = TextAlign.Center,
        )
        status.detailText(formatter)?.let {
            Text(
                text = it,
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = RideCompDimens.spacingM),
            )
        }
        if (route != null) RaceTrack(status, route, formatter)
    }
}

/** Rider and ghost on the route from start to finish. Decorative: the texts say it. */
@Composable
private fun RaceTrack(status: GhostStatus, route: RouteProgress, formatter: UnitFormatter) {
    val colors = RideCompTheme.colors
    val lengthM = route.distanceAlongM + route.distanceRemainingM
    if (lengthM <= 0.0) return
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = RideCompDimens.spacingM)) {
        Box(modifier = Modifier.fillMaxWidth().height(RideCompDimens.iconSize)) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(RideCompDimens.progressBarHeight)
                    .clip(CircleShape)
                    .background(colors.divider),
            )
            status.ghostAlongM?.let { ghostM ->
                TrackMarker(colors.track, Modifier.align(alongTrack(ghostM / lengthM))) {
                    Icon(
                        painter = painterResource(UiR.drawable.ic_ghost),
                        contentDescription = null,
                        tint = colors.bg,
                        modifier = Modifier.padding(RideCompDimens.ghostMarkerInset),
                    )
                }
            }
            TrackMarker(
                colors.textPrimary,
                Modifier.align(alongTrack(route.distanceAlongM / lengthM)),
                size = RideCompDimens.riderMarkerSize,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TrackText("${formatter.distance(route.distanceAlongM)} ${formatter.distanceUnit}")
            TrackText(
                stringResource(
                    R.string.ride_ghost_remaining,
                    formatter.distance(route.distanceRemainingM),
                    formatter.distanceUnit,
                ),
            )
        }
    }
}

/** Alignment bias runs from -1 (start of the route) to 1 (its end). */
private fun alongTrack(fraction: Double) =
    BiasAlignment(horizontalBias = fraction.coerceIn(0.0, 1.0).toFloat() * 2 - 1, verticalBias = 0f)

@Composable
private fun TrackMarker(
    color: Color,
    modifier: Modifier,
    size: Dp = RideCompDimens.iconSize,
    content: @Composable () -> Unit = {},
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(RideCompDimens.borderSelected, RideCompTheme.colors.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun TrackText(text: String) {
    Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
}

@Composable
private fun DataRows(
    rows: Int,
    live: State<LiveRide>,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    modifier: Modifier,
) {
    val sensorsInUse = live.value.sensors.snapshot.states.keys
    val metrics = remember(sensorsInUse) { PAGE_METRICS.withFallbacks(sensorsInUse).chunked(COLUMNS) }
    metrics.take(rows).forEach { row ->
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            row.forEach { metric ->
                RideField(live, metric, formatter, labels, Modifier.weight(1f).fillMaxHeight().card())
            }
        }
    }
}

/** "Ghost 90 m behind" over the map (mockup 9.9). */
@Composable
fun GhostMapLabel(status: GhostStatus, formatter: UnitFormatter, modifier: Modifier = Modifier) {
    val gapM = status.shownGapM() ?: return
    val colors = RideCompTheme.colors
    Text(
        text = stringResource(
            if (gapM < 0) R.string.ride_ghost_map_behind else R.string.ride_ghost_map_ahead,
            formatter.gap(gapM),
        ),
        style = RideCompTheme.typography.bodyStrong,
        color = colors.track,
        modifier = modifier
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
            .background(colors.surface)
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingS),
    )
}

@Composable
private fun Modifier.card(): Modifier =
    clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard)).background(RideCompTheme.colors.surface)

/** Ahead is green, behind orange; the words and the sign say it too. */
@Composable
private fun leadColor(lead: GhostLead?): Color = when (lead) {
    GhostLead.AHEAD -> RideCompTheme.colors.ok
    GhostLead.BEHIND -> RideCompTheme.colors.accent
    GhostLead.LEVEL -> RideCompTheme.colors.textPrimary
    null -> RideCompTheme.colors.textSecondary
}

private fun GhostStatus.stateRes(): Int = when (lead()) {
    GhostLead.AHEAD -> R.string.ride_ghost_ahead
    GhostLead.BEHIND -> R.string.ride_ghost_behind
    GhostLead.LEVEL -> R.string.ride_ghost_level
    null -> if (phase == GhostPhase.OFF_ROUTE) R.string.ride_ghost_paused else R.string.ride_ghost_waiting
}

@Composable
private fun GhostStatus.detailText(formatter: UnitFormatter): String? = when (phase) {
    GhostPhase.WAITING -> stringResource(R.string.ride_ghost_waiting_detail)
    GhostPhase.OFF_ROUTE -> stringResource(R.string.ride_ghost_paused_detail)
    GhostPhase.FINISHED -> stringResource(R.string.ride_ghost_finished)
    GhostPhase.RACING -> shownGapM()?.let { gapM ->
        stringResource(
            if (gapM < 0) R.string.ride_ghost_gap_behind else R.string.ride_ghost_gap_ahead,
            formatter.gap(gapM),
        )
    }
}

private val PAGE_METRICS =
    listOf(RideMetric.SPEED, RideMetric.HEART_RATE, RideMetric.MOVING_TIME, RideMetric.CADENCE)
private const val COLUMNS = 2
private const val MAX_DATA_ROWS = 2
private const val RACE_WEIGHT = 2f

private val previewGhost = GhostStatus(
    activityId = 1,
    startedAtMs = 1_797_037_200_000,
    phase = GhostPhase.RACING,
    deltaMs = -12_000,
    ghostAlongM = 18_310.0,
    gapM = -90.0,
)

@Composable
private fun GhostPreview(status: GhostStatus) {
    val formatter = UnitFormatter(UnitSystem.METRIC)
    val route = RouteProgress(
        distanceAlongM = 18_400.0,
        distanceRemainingM = 24_200.0,
        distanceFromRouteM = 2.0,
        isOffRoute = false,
        etaMs = null,
        remainingAscentM = null,
    )
    val live = remember {
        mutableStateOf(LiveRide(status = RideStatus.RECORDING, speedMps = 7.9, route = route, ghost = status))
    }
    RideCompPreview {
        Column(modifier = Modifier.height(RideCompDimens.previewPageHeight)) {
            GhostStrip(status, formatter)
            GhostPage(live, formatter, rememberMetricUnitLabels())
        }
    }
}

@ThemePreviews
@Composable
private fun GhostAheadPreview() = GhostPreview(previewGhost)

@ThemePreviews
@Composable
private fun GhostOffRoutePreview() = GhostPreview(previewGhost.copy(phase = GhostPhase.OFF_ROUTE))
