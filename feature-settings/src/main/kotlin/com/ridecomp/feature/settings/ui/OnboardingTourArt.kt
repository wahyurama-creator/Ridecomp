package com.ridecomp.feature.settings.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ArtBox
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** This part of the whole animation as its own 0..1, eased. */
internal fun Float.part(from: Float, to: Float): Float =
    FastOutSlowInEasing.transform(((this - from) / (to - from)).coerceIn(0f, 1f))

@Composable
internal fun appLocale(): Locale = LocalConfiguration.current.locales[0]

internal fun parsePath(data: String): Path = PathParser().parsePathString(data).toPath()

// The drawing, in units of the 408 × 380 card.
private const val ROADS =
    "M-300 45L420 110L700 130M-300 200L420 150L700 130M60 -10L110 390M190 -10L170 390M310 -10L330 390" +
        "M-300 360L420 310L700 295M-60 -10L-40 390M460 -10L480 390"
private const val RIVER = "M250 -10C270 90 380 130 420 210S560 300 700 280"
private const val ROUTE = "M88 390L78 318L176 328L182 100L318 97L312 -10"
private const val ROAD_WIDTH = 9f
private const val RIVER_WIDTH = 24f
private const val RIDER_RADIUS = 13f
private const val RIDER_EDGE = 4f

/** The rider stops here on the route, before the turn the card announces. */
private const val RIDER_AT = 0.33f

// When each part of the pictures moves.
private const val ROUTE_END = 0.85f
private const val RIDER_START = 0.15f
private const val CARD_START = 0.55f
private const val COUNT_END = 0.8f
private const val BAR_STEP = 0.04f
private const val BAR_LENGTH = 0.4f

private const val SAMPLE_SPEED = 27.4
private const val TARGET_MIN = 45
private const val DONE_MIN = 28
private const val YEAR_KM = 1_284
private val MONTHS = listOf(62f, 88f, 104f, 71f, 132f, 168f, 121f, 96f, 143f, 118f, 97f, 84f)

/** Page 1: the route draws itself, the rider follows it, the turn card drops in. */
@Composable
internal fun NavigateArt(progress: Float, maxHeight: Dp) {
    val colors = RideCompTheme.colors
    val roads = remember { parsePath(ROADS) }
    val river = remember { parsePath(RIVER) }
    val route = remember { PathMeasure().apply { setPath(parsePath(ROUTE), forceClosed = false) } }
    ArtBox(
        height = RideCompDimens.tourArtHeight,
        description = stringResource(R.string.tour_navigate_art),
        maxHeight = maxHeight,
        background = colors.map.land,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            inCard {
                drawPath(river, colors.map.water, style = Stroke(RIVER_WIDTH))
                drawPath(roads, colors.map.roadMinor, style = Stroke(ROAD_WIDTH))
                val shown = Path()
                route.getSegment(0f, route.length * progress.part(0f, ROUTE_END), shown, startWithMoveTo = true)
                drawPath(
                    shown,
                    colors.track,
                    style = Stroke(ROAD_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val rider = route.getPosition(route.length * RIDER_AT * progress.part(RIDER_START, ROUTE_END))
                drawCircle(colors.onDanger, RIDER_RADIUS + RIDER_EDGE, rider)
                drawCircle(colors.accent, RIDER_RADIUS, rider)
            }
        }
        val card = progress.part(CARD_START, 1f)
        TurnCard(
            modifier = Modifier
                .padding(RideCompDimens.spacingSm)
                .offset(y = lerp(-RideCompDimens.touchTargetIncident, RideCompDimens.none, card)),
        )
        SpeedBox(
            speed = SAMPLE_SPEED * progress.part(0f, COUNT_END),
            modifier = Modifier.align(Alignment.BottomEnd).padding(RideCompDimens.spacingSm),
        )
    }
}

/** Card units, centred when the card is wider than the drawing. */
internal fun DrawScope.inCard(block: DrawScope.() -> Unit) {
    val unit = density
    val left = (size.width - RideCompDimens.artWidth.toPx()) / 2
    withTransform({
        translate(left)
        scale(unit, unit, Offset.Zero)
    }, block)
}

@Composable
private fun TurnCard(modifier: Modifier) {
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg, RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .padding(horizontal = RideCompDimens.cardPaddingHorizontal, vertical = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Icon(
            painterResource(UiR.drawable.ic_turn_right),
            contentDescription = null,
            tint = colors.track,
            modifier = Modifier.size(RideCompDimens.iconTileSize),
        )
        Column {
            Text(
                stringResource(R.string.tour_turn_distance),
                style = RideCompTheme.typography.screenTitle,
                color = colors.textPrimary,
            )
            Text(
                stringResource(R.string.tour_turn),
                style = RideCompTheme.typography.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun SpeedBox(speed: Double, modifier: Modifier) {
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier
            .background(colors.bg, RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingXs),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Text(
            text = "%.1f".format(appLocale(), speed),
            style = RideCompTheme.typography.turnDistance,
            color = colors.textPrimary,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = stringResource(R.string.welcome_sample_speed_unit),
            style = RideCompTheme.typography.bodyStrong,
            color = colors.textSecondary,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** Page 2: the ring fills while the minutes left count down. */
@Composable
internal fun TrainArt(progress: Float, maxHeight: Dp) {
    val colors = RideCompTheme.colors
    val done = DONE_MIN * progress.part(0f, COUNT_END)
    ArtBox(
        height = RideCompDimens.tourArtHeight,
        description = stringResource(R.string.tour_train_art, DONE_MIN, TARGET_MIN),
        maxHeight = maxHeight,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap, Alignment.CenterVertically),
        ) {
            Box(modifier = Modifier.size(RideCompDimens.tourRing), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(RideCompDimens.tourRingStroke / 2)) {
                    val stroke = Stroke(RideCompDimens.tourRingStroke.toPx(), cap = StrokeCap.Round)
                    drawCircle(colors.divider, style = stroke)
                    val sweep = FULL_CIRCLE_DEG * done / TARGET_MIN
                    if (sweep > 0f) drawArc(colors.accent, TOP_DEG, sweep, useCenter = false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = (TARGET_MIN - done).roundToInt().toString(),
                        style = RideCompTheme.typography.welcomeSpeed,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.tour_minutes_left),
                        style = RideCompTheme.typography.body,
                        color = colors.textTertiary,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.tour_train_type),
                    style = RideCompTheme.typography.title,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.tour_train_target, TARGET_MIN),
                    style = RideCompTheme.typography.body,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/** Page 3: twelve months grow one after the other while the year's distance counts up. */
@Composable
internal fun LookBackArt(progress: Float, maxHeight: Dp) {
    val colors = RideCompTheme.colors
    val longest = MONTHS.max()
    ArtBox(
        height = RideCompDimens.tourArtHeight,
        description = stringResource(R.string.tour_results_art),
        maxHeight = maxHeight,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(RideCompDimens.spacingL),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                val km = (YEAR_KM * progress.part(0f, COUNT_END)).roundToInt()
                Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
                    Text(
                        text = NumberFormat.getIntegerInstance(appLocale()).format(km),
                        style = RideCompTheme.typography.welcomeSpeed,
                        color = colors.textPrimary,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = stringResource(R.string.tour_km),
                        style = RideCompTheme.typography.title,
                        color = colors.textPrimary,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Text(
                    text = stringResource(R.string.tour_year_rides),
                    style = RideCompTheme.typography.body,
                    color = colors.textTertiary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(RideCompDimens.tourChartHeight),
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
                verticalAlignment = Alignment.Bottom,
            ) {
                MONTHS.forEachIndexed { index, value ->
                    val start = index * BAR_STEP
                    val height = value / longest * progress.part(start, start + BAR_LENGTH)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(max(height, MIN_BAR))
                            .background(
                                if (value == longest) colors.accent else colors.disabled,
                                RoundedCornerShape(RideCompDimens.spacingXs),
                            ),
                    )
                }
            }
        }
    }
}

private const val MIN_BAR = 0.01f
private const val FULL_CIRCLE_DEG = 360f
private const val TOP_DEG = -90f

@ThemePreviews
@Composable
private fun TourArtPreview() {
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            NavigateArt(progress = 1f, maxHeight = Dp.Unspecified)
            TrainArt(progress = 1f, maxHeight = Dp.Unspecified)
            LookBackArt(progress = 1f, maxHeight = Dp.Unspecified)
        }
    }
}
