package com.ridecomp.feature.history.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.PassportCity
import com.ridecomp.core.engine.badges.PassportProgress
import com.ridecomp.core.engine.badges.PassportRoute
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.Stamp
import com.ridecomp.ui.component.StampShape
import com.ridecomp.ui.component.ValueWithUnit
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isLandscape
import com.ridecomp.ui.util.thenIf
import org.koin.androidx.compose.koinViewModel

/** The way from Sabang to Merauke with its stamps (T39.3, mockup T39.1). */
@Composable
fun PassportPageRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: BadgesViewModel = koinViewModel()) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    PassportScreen(overview, onBack, modifier)
}

/** [overview]: null while loading. */
@Composable
fun PassportScreen(overview: BadgeOverview?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(modifier = modifier, title = stringResource(R.string.passport_title), onBack = onBack) {
        if (overview == null) return@ScreenScaffold
        var sharedId by rememberSaveable { mutableStateOf<String?>(null) }
        val share = stringResource(R.string.badges_share)
        val stops = PassportRoute.cities.drop(1)
        val stampsInRow = if (isLandscape()) STAMPS_IN_ROW * 2 else STAMPS_IN_ROW
        LazyColumn(
            contentPadding = PaddingValues(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                bottom = RideCompDimens.screenPaddingBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        ) {
            item { Journey(overview.passport) }
            item { if (overview.passport.next == null) Arrival(overview) else Leg(overview.passport) }
            item {
                SectionHeader(
                    stringResource(R.string.passport_stamps, overview.stamps.size, stops.size),
                    horizontalPadding = RideCompDimens.none,
                )
            }
            items(stops.chunked(stampsInRow)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
                    row.forEach { city ->
                        val isEarned = city.id in overview.stamps
                        CityStamp(
                            city,
                            isEarned,
                            Modifier.weight(1f).thenIf(isEarned) {
                                clip(CircleShape).clickable(role = Role.Button, onClickLabel = share) {
                                    sharedId = city.id
                                }
                            },
                        )
                    }
                    repeat(stampsInRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        sharedId?.let { BadgeShareSheet(BadgeSlot(BadgeGroup.STAMP, it), onDismiss = { sharedId = null }) }
    }
}

/** The passport on the Badge page. */
@Composable
internal fun PassportCard(progress: PassportProgress, onClick: () -> Unit) {
    RideCompCard(onClick = onClick) {
        CardHeading(
            title = stringResource(R.string.passport_title),
            subtitle = progress.next?.let {
                stringResource(R.string.passport_to_go, wholeNumber(progress.toGoKm), it.name)
            } ?: stringResource(R.string.passport_arrived),
        )
        PassportMap(progress)
    }
}

@Composable
private fun Journey(progress: PassportProgress) {
    RideCompCard {
        ValueWithUnit(
            value = wholeNumber(progress.totalKm),
            unit = stringResource(R.string.passport_from_sabang),
            style = RideCompTheme.typography.display,
        )
        PassportMap(progress)
        Row {
            listOf(R.string.passport_sabang, R.string.passport_merauke).forEachIndexed { index, nameRes ->
                Text(
                    text = stringResource(nameRes),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                    textAlign = if (index == 0) TextAlign.Start else TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** From the last city to the next, with the bike where the rider is. */
@Composable
private fun Leg(progress: PassportProgress) {
    val colors = RideCompTheme.colors
    val next = progress.next ?: return
    RideCompCard {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            listOf(progress.last, next).forEachIndexed { index, city ->
                Text(
                    text = city.name,
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                    textAlign = if (index == 0) TextAlign.Start else TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Column {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val bike = RideCompDimens.passportBikeWidth
                Icon(
                    painter = painterResource(R.drawable.ic_bike_side),
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier
                        .offset(x = (maxWidth * progress.legShare.toFloat() - bike).coerceAtLeast(0.dp))
                        .size(bike, RideCompDimens.passportBikeHeight),
                )
            }
            ShareBar(progress.legShare.toFloat())
        }
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(
                    R.string.passport_leg,
                    wholeNumber(progress.legDoneKm),
                    wholeNumber(progress.legKm),
                ),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
            Text(
                text = stringResource(R.string.passport_leg_to_go, wholeNumber(progress.toGoKm)),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.accent,
            )
        }
    }
}

@Composable
private fun Arrival(overview: BadgeOverview) {
    val merauke = overview.earned.firstOrNull { it.group == BadgeGroup.PASSPORT }
        ?: BadgeSlot(BadgeGroup.PASSPORT, PassportRoute.cities.last().id)
    RideCompCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            BadgeMedal(merauke, Modifier.size(RideCompDimens.medalRecent))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.passport_arrived),
                    style = RideCompTheme.typography.cardTitle,
                    color = RideCompTheme.colors.textPrimary,
                )
                Text(
                    text = badgeText(merauke),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                )
            }
        }
    }
}

/** The stamp of a city: every one on the way has its own shape and ink. */
@Composable
internal fun CityStamp(city: PassportCity, isEarned: Boolean, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    // Sabang, the start, has none.
    val index = PassportRoute.cities.indexOf(city) - 1
    val inks = listOf(colors.accent, colors.track, colors.ok, colors.warnText, colors.danger)
    val km = wholeNumber(city.km)
    Stamp(
        city = city.shortName,
        distance = stringResource(R.string.passport_stamp_km, km),
        shape = StampShape.entries[index % StampShape.entries.size],
        color = if (isEarned) inks[index % inks.size] else colors.textSecondary,
        description = stringResource(
            if (isEarned) R.string.passport_stamp_earned else R.string.passport_stamp_locked,
            city.name,
            km,
        ),
        modifier = modifier,
        isEarned = isEarned,
        turnDeg = STAMP_TURNS_DEG[index % STAMP_TURNS_DEG.size],
    )
}

/** Indonesia with the whole way, and the part the rider has done in accent. */
@Composable
internal fun PassportMap(progress: PassportProgress, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    val description = stringResource(R.string.passport_map, wholeNumber(progress.totalKm))
    Box(
        modifier = modifier.fillMaxWidth().aspectRatio(MapFrame.WIDTH / MapFrame.HEIGHT)
            .semantics { contentDescription = description },
    ) {
        Icon(
            painter = painterResource(R.drawable.map_indonesia),
            contentDescription = null,
            tint = colors.divider,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cities = PassportRoute.cities
            val lastIndex = cities.indexOf(progress.last)
            val from = MapFrame.at(progress.last, this)
            val here =
                progress.next?.let { from + (MapFrame.at(it, this) - from) * progress.legShare.toFloat() } ?: from
            val done = cities.take(lastIndex + 1).map { MapFrame.at(it, this) } + here
            val ahead = listOf(here) + cities.drop(lastIndex + 1).map { MapFrame.at(it, this) }
            val dash = WAY_DASH.toPx()
            drawPath(
                line(ahead),
                colors.textSecondary,
                style = Stroke(WAY_WIDTH.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
            )
            drawPath(
                line(done),
                colors.accent,
                style = Stroke(DONE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(colors.textPrimary, END_RADIUS.toPx(), done.first())
            drawCircle(colors.textSecondary, END_RADIUS.toPx(), ahead.last())
            drawCircle(colors.accent, RIDER_RADIUS.toPx(), here)
            drawCircle(colors.textPrimary, RIDER_RADIUS.toPx() * RIDER_CORE, here)
        }
    }
}

private fun line(points: List<Offset>): Path = Path().apply {
    points.forEachIndexed { index, point ->
        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
}

/** The projection `map_indonesia` is drawn in: degrees, straight, from its left top corner. */
internal object MapFrame {
    const val WIDTH = 320f
    const val HEIGHT = 122f
    private const val WEST_DEG = 94.8
    private const val NORTH_DEG = 6.2
    private const val WIDTH_DEG = 46.4

    fun at(city: PassportCity, scope: DrawScope): Offset {
        val perDegree = scope.size.width / WIDTH_DEG
        return Offset(
            x = ((city.lonDeg - WEST_DEG) * perDegree).toFloat(),
            y = ((NORTH_DEG - city.latDeg) * perDegree).toFloat(),
        )
    }
}

private const val STAMPS_IN_ROW = 3
private val STAMP_TURNS_DEG = listOf(-7f, 4f, -4f, 6f, 5f)
private val WAY_WIDTH = 1.dp
private val WAY_DASH = 2.5.dp
private val DONE_WIDTH = 2.5.dp
private val END_RADIUS = 2.5.dp
private val RIDER_RADIUS = 5.dp
private const val RIDER_CORE = 0.4f

@ThemePreviews
@Composable
private fun PassportScreenPreview() {
    RideCompPreview { PassportScreen(previewBadges(), onBack = {}) }
}
