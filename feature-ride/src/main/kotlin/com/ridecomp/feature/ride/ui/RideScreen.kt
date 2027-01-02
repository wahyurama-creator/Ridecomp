package com.ridecomp.feature.ride.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.ghost.GhostPhase
import com.ridecomp.core.engine.map.BackToStart
import com.ridecomp.core.engine.recording.BatteryModePolicy
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.pointAt
import com.ridecomp.core.engine.route.riddenUntil
import com.ridecomp.core.engine.safety.IncidentAction
import com.ridecomp.core.engine.safety.IncidentState
import com.ridecomp.core.engine.sensors.TrainerState
import com.ridecomp.core.engine.wayback.WayBack
import com.ridecomp.core.model.BatteryMode
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.model.DataPage
import com.ridecomp.feature.ride.model.DefaultDataPages
import com.ridecomp.feature.ride.model.MetricUnitLabels
import com.ridecomp.feature.ride.model.RideMapView
import com.ridecomp.feature.ride.model.RideMetric
import com.ridecomp.feature.ride.model.RouteView
import com.ridecomp.feature.ride.model.isLapOfWorkout
import com.ridecomp.feature.ride.model.rideAction
import com.ridecomp.feature.ride.model.withFallbacks
import com.ridecomp.feature.ride.ui.component.BreadcrumbMap
import com.ridecomp.feature.ride.ui.component.ClimbPage
import com.ridecomp.feature.ride.ui.component.ErgPresets
import com.ridecomp.feature.ride.ui.component.GhostMapLabel
import com.ridecomp.feature.ride.ui.component.GhostPage
import com.ridecomp.feature.ride.ui.component.GhostStrip
import com.ridecomp.feature.ride.ui.component.IncidentAlertedBanner
import com.ridecomp.feature.ride.ui.component.IncidentCountdown
import com.ridecomp.feature.ride.ui.component.NextClimbInfo
import com.ridecomp.feature.ride.ui.component.RideBanners
import com.ridecomp.feature.ride.ui.component.RideControlBar
import com.ridecomp.feature.ride.ui.component.RideField
import com.ridecomp.feature.ride.ui.component.RideLockButton
import com.ridecomp.feature.ride.ui.component.RideScreenModeEffect
import com.ridecomp.feature.ride.ui.component.RideStatusBar
import com.ridecomp.feature.ride.ui.component.RouteGuidanceBanners
import com.ridecomp.feature.ride.ui.component.SegmentBanners
import com.ridecomp.feature.ride.ui.component.SegmentPage
import com.ridecomp.feature.ride.ui.component.SessionTargetBar
import com.ridecomp.feature.ride.ui.component.SosButton
import com.ridecomp.feature.ride.ui.component.TrainerAction
import com.ridecomp.feature.ride.ui.component.TrainerBar
import com.ridecomp.feature.ride.ui.component.UnlockBar
import com.ridecomp.feature.ride.ui.component.WorkoutPage
import com.ridecomp.feature.ride.ui.component.WorkoutStepBanner
import com.ridecomp.feature.ride.ui.component.WorkoutStrip
import com.ridecomp.feature.ride.ui.component.blockTouches
import com.ridecomp.feature.ride.ui.component.rememberMetricUnitLabels
import com.ridecomp.feature.ride.viewmodel.RideEffect
import com.ridecomp.feature.ride.viewmodel.RideViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.DataFieldDefaults
import com.ridecomp.ui.component.DataGrid
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.component.LineChart
import com.ridecomp.ui.component.PageIndicator
import com.ridecomp.ui.component.StatCard
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.RouteMap
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.volumeKeys
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel

/** Ride screen (T1.8): data pages, status bar, controls, banners, pause screen, screen mode. */
@Composable
fun RideRoute(
    onFinished: () -> Unit,
    onClosed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RideViewModel = koinViewModel(),
) {
    val live = viewModel.liveRide.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val isSosAvailable by viewModel.isSosAvailable.collectAsStateWithLifecycle()
    val contactNames by viewModel.contactNames.collectAsStateWithLifecycle()
    val map by viewModel.map.collectAsStateWithLifecycle()
    val isBackToStart by viewModel.isBackToStart.collectAsStateWithLifecycle()
    val backToStart by viewModel.backToStart.collectAsStateWithLifecycle()
    val wayBack by viewModel.wayBack.collectAsStateWithLifecycle()
    val trainer by viewModel.trainer.collectAsStateWithLifecycle()
    val ergPresets by viewModel.ergPresets.collectAsStateWithLifecycle()
    val route by viewModel.route.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            RideEffect.OpenSummary -> onFinished()
            RideEffect.Close -> onClosed()
        }
    }
    val formatter = remember(settings.unitSystem) { UnitFormatter(settings.unitSystem) }
    var interaction by remember { mutableIntStateOf(0) }
    val current = live.value
    RideScreenModeEffect(
        mode = BatteryModePolicy.effectiveScreenMode(settings.screenMode, current.batteryMode),
        dimDelayS = BatteryModePolicy.effectiveAutoDimDelayS(settings.autoDimDelayS, current.batteryMode),
        wakeKey = listOf(
            interaction,
            current.status,
            current.reminder,
            current.lap?.number,
            current.workout?.isEndingSoon,
            current.isIdlePromptVisible,
            // An incident wakes and keeps the screen on (countdown, 12-FEATURE-SPECS §5.3).
            current.incident,
        ),
    )
    RideScreen(
        live = live,
        formatter = formatter,
        onAction = viewModel::onEvent,
        pages = pages,
        onIncident = viewModel::onIncident,
        isSosAvailable = isSosAvailable,
        contactNames = contactNames,
        map = map.copy(
            isBackToStart = isBackToStart,
            backToStart = backToStart,
            // "Back to start" hides the route, so there is nothing to lead back to.
            wayBack = wayBack.takeUnless { isBackToStart },
        ),
        onToggleBackToStart = viewModel::toggleBackToStart,
        trainer = trainer,
        ergPresets = ergPresets,
        onTrainer = viewModel::onTrainer,
        route = route,
        modifier = modifier
            .volumeKeys(settings.isVolumeButtonsEnabled) { key ->
                interaction++
                key.rideAction(live.value.status)?.let(viewModel::onEvent)
            }
            .pointerInput(Unit) {
                // Any touch wakes a dimmed screen; the event is observed, not consumed.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    interaction++
                }
            },
    )
}

@Composable
fun RideScreen(
    live: State<LiveRide>,
    formatter: UnitFormatter,
    onAction: (RideAction) -> Unit,
    modifier: Modifier = Modifier,
    pages: List<DataPage> = DefaultDataPages.ALL,
    onIncident: (IncidentAction) -> Unit = {},
    isSosAvailable: Boolean = false,
    contactNames: ImmutableList<String> = persistentListOf(),
    map: RideMapView = RideMapView(),
    route: RouteView? = null,
    onToggleBackToStart: () -> Unit = {},
    trainer: TrainerState = TrainerState(),
    ergPresets: ErgPresets? = null,
    onTrainer: (TrainerAction) -> Unit = {},
) {
    // Every GPS ride has a map page (D-90); with a route it follows the route (T3.5).
    val hasMapPage = route != null || live.value.isGpsEnabled
    val workout = live.value.workout
    val hasWorkout = workout != null
    val hasGhost = live.value.ghost != null
    val screens = remember(pages, hasMapPage, hasWorkout, hasGhost) {
        ridePages(pages, hasMapPage, hasWorkout, hasGhost)
    }
    // Before every early return: a pause or an incident must not lose the rider's page.
    val pagerState = rememberPagerState { screens.size }
    FirstPageEffect(pagerState, screens)
    // Also before them: an incident is answered through the lock and leaves it on (T10.30).
    var isLocked by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = isLocked) {}
    val incident = live.value.incident
    if (incident is IncidentState.Countdown) {
        IncidentCountdown(incident, live.value.nowMs, contactNames, onIncident, modifier)
        return
    }
    val labels = rememberMetricUnitLabels()
    // Double tap hides only the status strip for more room; PAUSE/LAP always stay (D-101, rider feedback).
    var isStatusBarVisible by rememberSaveable { mutableStateOf(true) }
    val status = live.value.status
    Column(modifier = modifier.fillMaxSize().background(RideCompTheme.colors.bg)) {
        if (isStatusBarVisible || status == RideStatus.PAUSED) {
            RideStatusBar(live.value) { RideLockButton(isLocked, onLock = { isLocked = true }) }
        }
        if (incident is IncidentState.Alerted) IncidentAlertedBanner(incident, onIncident)
        if (status == RideStatus.PAUSED) {
            PauseContent(live.value, formatter, labels, onAction, isLocked, Modifier.weight(1f)) {
                if (isSosAvailable) SosButton(onIncident)
            }
            if (isLocked) UnlockBar(onUnlock = { isLocked = false })
            return@Column
        }
        val isWorkoutRunning = workout?.isFinished == false
        // On every page but its own, the running workout stays in sight as a strip (T23.3b).
        val hasStrip = isWorkoutRunning && isTallWindow()
        val isWorkoutInSight = hasStrip || screens.getOrNull(pagerState.currentPage) == RidePage.Workout
        Column(modifier = Modifier.weight(1f).blockTouches(isLocked)) {
            LiveBanners(live.value, formatter, labels, onAction, isWorkoutInSight, map.wayBack)
            if (trainer.isConnected) TrainerBar(trainer, ergPresets, onTrainer)
            // Back from a pause that came in mid-swipe: straighten the page.
            LaunchedEffect(pagerState) { pagerState.scrollToPage(pagerState.currentPage) }
            HorizontalPager(
                state = pagerState,
                key = screens::pageKey,
                modifier = Modifier.weight(1f).pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { isStatusBarVisible = !isStatusBarVisible })
                },
            ) { index ->
                Column(modifier = Modifier.fillMaxSize()) {
                    val page = screens[index]
                    PageStrips(page, live.value, formatter, hasWorkoutStrip = hasStrip && page != RidePage.Workout)
                    RidePageContent(page, live, formatter, labels, route, isMain = index == mainIndex(screens)) {
                        NavigationPage(route, map, live, formatter, labels, onToggleBackToStart)
                    }
                }
            }
            if (screens.size > 1) {
                PageIndicator(
                    count = screens.size,
                    current = pagerState.currentPage,
                    description = stringResource(
                        R.string.ride_page_indicator,
                        pagerState.currentPage + 1,
                        screens.size,
                    ),
                )
            }
        }
        BottomBar(isLocked, onUnlock = { isLocked = false }) {
            RideControlBar(status, onAction, isSkippingStep = isWorkoutRunning)
        }
    }
}

/** PAUSE and LAP, or what opens the lock (T10.30). */
@Composable
private fun BottomBar(isLocked: Boolean, onUnlock: () -> Unit, controls: @Composable () -> Unit) {
    if (isLocked) UnlockBar(onUnlock) else controls()
}

/** The running workout and the ghost in one line each, on the pages that are not their own. */
@Composable
private fun PageStrips(page: RidePage, live: LiveRide, formatter: UnitFormatter, hasWorkoutStrip: Boolean) {
    if (hasWorkoutStrip) live.workout?.let { WorkoutStrip(it, formatter) }
    live.ghost?.takeIf { page.showsGhostStrip(hasWorkoutStrip, isTallWindow()) }?.let { GhostStrip(it, formatter) }
}

/** Everything that may show up above the pages. */
@Composable
private fun LiveBanners(
    live: LiveRide,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    onAction: (RideAction) -> Unit,
    isWorkoutInSight: Boolean,
    wayBack: WayBack?,
) {
    RideBanners(live, formatter, onAction)
    LapDoneBanner(live, formatter, isWorkoutInSight)
    WorkoutStepBanner(live, formatter, labels)
    GuidanceBanners(live, wayBack, formatter)
    live.target?.let { SessionTargetBar(it, formatter) }
}

@Composable
private fun RidePageContent(
    page: RidePage,
    live: State<LiveRide>,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    route: RouteView?,
    isMain: Boolean,
    navigation: @Composable () -> Unit,
) {
    when (page) {
        RidePage.Workout -> WorkoutPage(live, formatter, labels)
        RidePage.Ghost -> GhostPage(live, formatter, labels)
        RidePage.Navigation -> navigation()
        is RidePage.Data -> DataPageContent(page.page, live, formatter, labels, route, isMain)
    }
}

/**
 * Room for the workout strip above a full page. By the window, not the page: a banner makes the page lower, and
 * the strip must not vanish while a step ends.
 */
@Composable
private fun isTallWindow(): Boolean = with(LocalDensity.current) {
    LocalWindowInfo.current.containerSize.height.toDp() >= RideCompDimens.workoutStripMinWindowHeight
}

/** The first data page: the one a live segment replaces. */
private fun mainIndex(pages: List<RidePage>): Int = pages.indexOfFirst { it is RidePage.Data }

/** A swipeable page of the ride screen. */
private sealed interface RidePage {
    data class Data(val page: DataPage) : RidePage

    data object Navigation : RidePage

    data object Workout : RidePage

    data object Ghost : RidePage
}

/**
 * The map has room for the ghost strip on every screen; a page of fields only on a tall one, and for one strip:
 * there the workout goes first (D-229).
 */
private fun RidePage.showsGhostStrip(hasWorkoutStrip: Boolean, isTall: Boolean): Boolean = when (this) {
    RidePage.Navigation -> true
    is RidePage.Data -> isTall && !hasWorkoutStrip
    RidePage.Ghost, RidePage.Workout -> false
}

/**
 * The ghost is read after the start, so its page arrives in front of the others. The pager's keys keep a rider who
 * has turned to another page there, also in the middle of a swipe; whoever is on the first page gets the new first one.
 */
@Composable
private fun FirstPageEffect(pagerState: PagerState, screens: List<RidePage>) {
    val wasFirst = remember(screens) { Snapshot.withoutReadObservation { pagerState.currentPage == 0 } }
    LaunchedEffect(screens) {
        if (wasFirst) pagerState.scrollToPage(0)
    }
}

/** Data pages count by their place among each other: two of them may have the same fields. */
private fun List<RidePage>.pageKey(index: Int): String = when (this[index]) {
    is RidePage.Data -> DATA_PAGE_KEY + take(index).count { it is RidePage.Data }
    RidePage.Ghost -> "ghost"
    RidePage.Navigation -> "map"
    RidePage.Workout -> "workout"
}

private const val DATA_PAGE_KEY = "data"

/**
 * Page order Utama · Peta · Tanjakan · Lap (13-UI-SCREENS §2 PageIndicator, 02-DESIGN §3.4): the map
 * page comes after the first data page. A workout leads: its page opens first (T23.3b), then the ghost (T29.1b).
 */
private fun ridePages(
    pages: List<DataPage>,
    hasMapPage: Boolean,
    hasWorkout: Boolean,
    hasGhost: Boolean,
): List<RidePage> = buildList {
    addAll(pages.map { RidePage.Data(it) })
    if (hasMapPage) add(MAP_PAGE_INDEX.coerceAtMost(size), RidePage.Navigation)
    if (hasGhost) add(0, RidePage.Ghost)
    if (hasWorkout) add(0, RidePage.Workout)
}

/** Place of the map page among the data pages. */
private const val MAP_PAGE_INDEX = 1

@Composable
private fun DataPageContent(
    page: DataPage,
    live: State<LiveRide>,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    route: RouteView?,
    isMain: Boolean,
) {
    // While riding a segment its page replaces the main page (13-UI-SCREENS #17, 12-FEATURE-SPECS §9.3).
    val segment = live.value.segment?.active.takeIf { isMain }
    if (segment != null) {
        SegmentPage(segment, live.value.sensors.heartRateBpm, live.value.speedMps, formatter)
        return
    }
    // The climb page gets the route elevation profile with the rider's position (T3.9).
    val showsProfile = route?.hasElevation == true && RideMetric.GRADE in page.metrics
    val isLapPage = RideMetric.LAP_TIME in page.metrics
    // On a climb the climb page replaces the grid (13-UI-SCREENS #8, 12-FEATURE-SPECS §6.2).
    val climb = live.value.route?.climb.takeIf { showsProfile }
    if (climb != null) {
        ClimbPage(climb, live.value.elevation.gradePercent, formatter)
        return
    }
    val sensorsInUse = live.value.sensors.snapshot.states.keys
    val metrics = remember(page.metrics, sensorsInUse) { page.metrics.withFallbacks(sensorsInUse) }
    Column(modifier = Modifier.fillMaxSize()) {
        if (isLapPage) LapHeader(live, formatter)
        DataGrid(
            count = metrics.size,
            isFirstFullWidth = page.isFirstFullWidth,
            firstRowWeight = HERO_ROW_WEIGHT,
            minRowHeight = DataFieldDefaults.minHeight,
            modifier = Modifier.weight(1f),
        ) { index, cellModifier ->
            RideField(
                live = live,
                metric = metrics[index],
                formatter = formatter,
                labels = labels,
                isHero = index == 0 && page.isFirstFullWidth,
                modifier = cellModifier,
            )
        }
        if (isLapPage) LapProjection(live, formatter)
        if (showsProfile) ClimbSection(route, live, formatter)
    }
}

/** On a climb: the climb panel replaces the route profile (12-FEATURE-SPECS §6.2). */
@Composable
private fun ClimbSection(route: RouteView, live: State<LiveRide>, formatter: UnitFormatter) {
    val progress = live.value.route
    progress?.nextClimb?.let { NextClimbInfo(it, formatter) }
    RouteProfile(route, live)
}

/**
 * Map page (T3.5/T3.8, D-90): the map while there is one (online or offline file), else the breadcrumb;
 * with a route: the route, distance to go and speed; without: the line ridden so far, distance and speed.
 * "Ke start" (T7.2) shows the way back along that line, the start and the distance and direction to it.
 */
@Composable
private fun NavigationPage(
    route: RouteView?,
    map: RideMapView,
    live: State<LiveRide>,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    onToggleBackToStart: () -> Unit,
) {
    val current = live.value
    // Battery saver turns the tile map into the breadcrumb (13-UI-SCREENS #14, 12-FEATURE-SPECS §3).
    val isTileMap = map.hasMap && current.batteryMode == BatteryMode.NORMAL
    val followsRoute = route != null && !map.isBackToStart
    val racing = current.ghost?.takeIf { followsRoute && it.phase == GhostPhase.RACING }
    val ghost = racing?.ghostAlongM?.let { route?.line?.pointAt(it) }
    Column(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val hasLabelRoom = maxHeight >= RideCompDimens.ghostLabelMinMapHeight
            if (isTileMap) {
                RideMap(route.takeIf { followsRoute }, map, live, ghost, Modifier.fillMaxSize())
            } else {
                BreadcrumbMap(
                    line = if (followsRoute) route.line else map.trail,
                    // Without a route the whole line is drawn as "ahead" (accent) so it stands out.
                    distanceAlongM = if (followsRoute) current.route?.distanceAlongM else 0.0,
                    latDeg = current.latDeg,
                    lonDeg = current.lonDeg,
                    modifier = Modifier.fillMaxSize(),
                    ghost = ghost,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(RideCompDimens.spacingSm),
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
            ) {
                BackToStartButton(isOn = map.isBackToStart, onClick = onToggleBackToStart)
                racing?.takeIf { hasLabelRoom }?.let {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopEnd) {
                        GhostMapLabel(it, formatter)
                    }
                }
            }
        }
        if (map.isBackToStart) {
            BackToStartBar(map.backToStart, formatter)
        } else {
            // Two fixed-height fields side by side, the map takes the rest (13-UI-SCREENS #7); the elevation
            // profile lives on the climb page.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RideCompDimens.navigationFieldHeight)
                    .background(RideCompTheme.colors.divider),
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.dividerThickness),
            ) {
                (if (route != null) NAVIGATION_FIELDS else FREE_RIDE_MAP_FIELDS).forEach { metric ->
                    RideField(
                        live = live,
                        metric = metric,
                        formatter = formatter,
                        labels = labels,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Tile map of the ride (T3.5, D-90; 13-UI-SCREENS #7): route and ridden part, or on a ride without a
 * route the line ridden so far; position, north-up. Panning stops following; "follow" brings it back.
 */
@Composable
private fun RideMap(
    route: RouteView?,
    map: RideMapView,
    live: State<LiveRide>,
    ghost: RoutePoint?,
    modifier: Modifier,
) {
    var isFollowing by rememberSaveable { mutableStateOf(true) }
    // Back to start (T7.2): the ridden line becomes the way back, in accent, with the start marked.
    val line = remember(route, map.isBackToStart, map.trail) {
        if (map.isBackToStart) map.trail.toMapPoints() else route?.line.orEmpty().toMapPoints()
    }
    val along by remember { derivedStateOf { live.value.route?.distanceAlongM } }
    val ridden = remember(route, along, map.trail, map.isBackToStart) {
        when {
            map.isBackToStart -> persistentListOf()
            route != null -> route.line.riddenUntil(along ?: 0.0).toMapPoints()
            else -> map.trail.toMapPoints()
        }
    }
    val wayBack = remember(map.wayBack) {
        map.wayBack?.points.orEmpty().map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList()
    }
    val start = map.backToStart?.start?.let { MapPoint(it.latDeg, it.lonDeg) }
    val lat = live.value.latDeg
    val lon = live.value.lonDeg
    val position = if (lat != null && lon != null) MapPoint(lat, lon) else null
    Box(modifier = modifier) {
        RouteMap(
            isOnline = map.isOnline,
            isCached = map.isCached,
            regionPaths = map.regionPaths,
            route = line,
            ridden = ridden,
            position = position,
            isFollowing = isFollowing,
            onUserMoved = { isFollowing = false },
            marker = start.takeIf { map.isBackToStart },
            ghost = ghost?.let { MapPoint(it.latDeg, it.lonDeg) },
            wayBack = wayBack,
            description = stringResource(R.string.breadcrumb_description),
            modifier = Modifier.fillMaxSize(),
            // Side drags pan the map; the pages still turn with a swipe on the fields below it.
            isDragExclusive = true,
        )
        if (!isFollowing) {
            IconSquareButton(
                iconRes = UiR.drawable.ic_my_location,
                contentDescription = stringResource(R.string.ride_map_follow),
                onClick = { isFollowing = true },
                tint = RideCompTheme.colors.textPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(RideCompDimens.spacingSm),
            )
        }
    }
}

/** "Ke start" / "Tutup" over the map (T7.2). */
@Composable
private fun BackToStartButton(isOn: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall),
        color = if (isOn) colors.accent else colors.surface,
        contentColor = if (isOn) colors.onAccent else colors.textPrimary,
        modifier = modifier.heightIn(min = RideCompDimens.touchTargetMin),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RideCompDimens.spacingSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            Icon(
                painter = painterResource(if (isOn) UiR.drawable.ic_close else UiR.drawable.ic_flag),
                contentDescription = null,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
            Text(
                text = stringResource(if (isOn) R.string.ride_back_close else R.string.ride_back_to_start),
                style = RideCompTheme.typography.bodyStrong,
            )
        }
    }
}

/** Distance back along the ridden line, direction arrow (north-up map) and straight-line distance (T7.2). */
@Composable
private fun BackToStartBar(back: BackToStart?, formatter: UnitFormatter) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RideCompDimens.navigationFieldHeight)
            .background(colors.bg)
            .padding(horizontal = RideCompDimens.spacingM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingM),
    ) {
        when {
            back == null -> Text(
                text = stringResource(R.string.ride_back_waiting),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textSecondary,
            )
            back.isArrived -> Text(
                text = stringResource(R.string.ride_back_arrived),
                style = RideCompTheme.typography.cardTitle,
                color = colors.ok,
            )
            else -> {
                BackDistance(stringResource(R.string.ride_back_along), back.alongTrailM, formatter, Modifier.weight(1f))
                Icon(
                    painter = painterResource(UiR.drawable.ic_navigation),
                    contentDescription = stringResource(R.string.ride_back_direction),
                    tint = colors.accent,
                    modifier = Modifier.size(RideCompDimens.touchTargetMin).rotate(back.bearingDeg.toFloat()),
                )
                BackDistance(
                    stringResource(R.string.ride_back_straight),
                    back.straightM,
                    formatter,
                    Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BackDistance(label: String, distanceM: Double, formatter: UnitFormatter, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = RideCompTheme.colors.textSecondary,
        )
        Text(
            text = stringResource(R.string.ride_back_distance, formatter.distance(distanceM), formatter.distanceUnit),
            style = RideCompTheme.typography.title,
            color = RideCompTheme.colors.textPrimary,
        )
    }
}

private fun List<RoutePoint>.toMapPoints(): ImmutableList<MapPoint> =
    map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList()

@Composable
private fun RouteProfile(route: RouteView, live: State<LiveRide>) {
    LineChart(
        title = stringResource(R.string.metric_remaining_ascent),
        values = route.elevation,
        color = RideCompTheme.colors.track,
        markerX = live.value.route?.distanceAlongM?.div(route.distanceDivisor),
        modifier = Modifier.padding(horizontal = RideCompDimens.spacingS),
    )
}

/**
 * "Lap 1 done · 2:04 · 0.72 km" for the first seconds of the next lap: the LAP button (or an auto lap) gets
 * a visible answer on every page, not only on the lap page (novice test, D-86). A step of a workout that is
 * in sight ([isWorkoutInSight]) needs none; its last step tells that the workout is done.
 */
@Composable
private fun LapDoneBanner(live: LiveRide, formatter: UnitFormatter, isWorkoutInSight: Boolean) {
    val lap = live.lap?.takeIf { it.elapsedMs <= LAP_BANNER_MS } ?: return
    val number = lap.number - 1
    val previousMs = lap.previousLapMs
    val previousM = lap.previousLapDistanceM
    when {
        previousMs == null || previousM == null || (isWorkoutInSight && live.isLapOfWorkout(number)) -> Unit
        live.workout?.stepCount == number ->
            AlertBanner(message = stringResource(R.string.ride_workout_done), severity = AlertSeverity.OK)
        else -> LapDoneMessage(number, previousMs, previousM, formatter)
    }
}

@Composable
private fun LapDoneMessage(number: Int, previousMs: Long, previousM: Double, formatter: UnitFormatter) {
    AlertBanner(
        message = stringResource(
            R.string.ride_lap_done,
            number,
            formatter.duration(previousMs),
            formatter.distance(previousM),
            formatter.distanceUnit,
        ),
        severity = AlertSeverity.OK,
    )
}

private const val LAP_BANNER_MS = 4_000L

/** Off route, turn and climb (route) and live segment banners. */
@Composable
private fun GuidanceBanners(live: LiveRide, wayBack: WayBack?, formatter: UnitFormatter) {
    live.route?.takeIf { it.isOffRoute }?.let { OffRouteBanner(it.distanceFromRouteM, wayBack, formatter) }
    live.route?.let { RouteGuidanceBanners(it, formatter) }
    live.segment?.let { SegmentBanners(it, formatter) }
}

@Composable
private fun OffRouteBanner(distanceM: Double, wayBack: WayBack?, formatter: UnitFormatter) {
    val offRoute = stringResource(R.string.ride_off_route, formatter.distance(distanceM), formatter.distanceUnit)
    val followLine = wayBack?.let {
        stringResource(R.string.ride_way_back, formatter.distance(it.distanceM), formatter.distanceUnit)
    }
    AlertBanner(
        message = followLine ?: offRoute,
        title = offRoute.takeIf { followLine != null },
        severity = AlertSeverity.DANGER,
    )
}

/** Fields under the breadcrumb (02-DESIGN §3.4: "peta + 2 field"). */
private val NAVIGATION_FIELDS = listOf(RideMetric.DISTANCE_REMAINING, RideMetric.SPEED)
private val FREE_RIDE_MAP_FIELDS = listOf(RideMetric.DISTANCE, RideMetric.SPEED)

/** Height of a page's hero row relative to the other rows (13-UI-SCREENS #6). */
private const val HERO_ROW_WEIGHT = 1.5f

/** Lap page header (13-UI-SCREENS #25): "LAP 3" and how laps are cut. */
@Composable
private fun LapHeader(live: State<LiveRide>, formatter: UnitFormatter) {
    val lap = live.value.lap ?: return
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = RideCompDimens.spacingM,
            vertical = RideCompDimens.spacingS,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.ride_lap_title, lap.number),
            style = RideCompTheme.typography.title,
            color = RideCompTheme.colors.accent,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = lapRule(live.value, lap.autoLapM, formatter),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun lapRule(live: LiveRide, autoLapM: Double?, formatter: UnitFormatter): String = when {
    live.workout?.isFinished == false -> stringResource(R.string.ride_lap_workout)
    autoLapM != null -> stringResource(R.string.ride_lap_auto, formatter.distance(autoLapM), formatter.distanceUnit)
    else -> stringResource(R.string.ride_lap_manual)
}

/** Previous lap vs the running lap's projection (13-UI-SCREENS #25); projection for distance auto-laps only. */
@Composable
private fun LapProjection(live: State<LiveRide>, formatter: UnitFormatter) {
    val lap = live.value.lap ?: return
    val previousMs = lap.previousLapMs ?: return
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = RideCompDimens.spacingM,
            vertical = RideCompDimens.spacingS,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    R.string.ride_lap_previous,
                    lap.number - 1,
                    formatter.distance(lap.previousLapDistanceM),
                    formatter.distanceUnit,
                ),
                style = RideCompTheme.typography.dataLabel,
                color = colors.textSecondary,
            )
            Text(
                text = formatter.duration(previousMs),
                style = RideCompTheme.typography.statValue,
                color = colors.textPrimary,
            )
        }
        val projected = lap.projectedLapMs
        if (projected != null) {
            val delta = lap.projectedDeltaMs
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.ride_lap_projection, lap.number),
                    style = RideCompTheme.typography.dataLabel,
                    color = colors.textSecondary,
                )
                Text(
                    text = delta?.let {
                        stringResource(
                            R.string.ride_lap_projection_value,
                            formatter.duration(projected),
                            formatter.signedDuration(it),
                        )
                    } ?: formatter.duration(projected),
                    style = RideCompTheme.typography.statValue,
                    // Faster is green, slower orange; the sign says it too (not color alone).
                    color = when {
                        delta == null -> colors.textPrimary
                        delta <= 0 -> colors.ok
                        else -> colors.accent
                    },
                )
            }
        }
    }
}

/**
 * Pause screen (02-DESIGN §3.5, 13-UI-SCREENS #9): moving time, four summary cards, SOS, LANJUTKAN,
 * SELESAI & SIMPAN and "Buang ride" (2-step, not for a saved ride that goes on). Stop exists only here.
 */
@Composable
private fun PauseContent(
    live: LiveRide,
    formatter: UnitFormatter,
    labels: MetricUnitLabels,
    onAction: (RideAction) -> Unit,
    isLocked: Boolean,
    modifier: Modifier,
    sos: @Composable () -> Unit,
) {
    var isDiscardDialogShown by remember { mutableStateOf(false) }
    val colors = RideCompTheme.colors
    // Buttons sit at the bottom like the design; the whole screen still scrolls on short phones.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
                // Less above, the status strip has air of its own: FINISH has to fit at 320 dp (T13.4).
                .padding(top = RideCompDimens.spacingS, bottom = RideCompDimens.blockGap),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            PauseSummary(live, formatter, labels)
            PauseActions(
                onAction,
                // A saved ride going on would lose its old part too (T37.3).
                onDiscard = { isDiscardDialogShown = true }.takeUnless { live.isReopened },
                isLocked = isLocked,
                sos = sos,
            )
        }
    }
    if (isDiscardDialogShown) {
        ConfirmDialog(
            title = stringResource(R.string.ride_discard_title),
            message = stringResource(R.string.ride_discard_message),
            confirmLabel = stringResource(R.string.ride_discard),
            dismissLabel = stringResource(R.string.ride_cancel),
            onConfirm = {
                isDiscardDialogShown = false
                onAction(RideAction.DISCARD)
            },
            onDismiss = { isDiscardDialogShown = false },
        )
    }
}

@Composable
private fun PauseSummary(live: LiveRide, formatter: UnitFormatter, labels: MetricUnitLabels) {
    val colors = RideCompTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.ride_paused_label),
                style = RideCompTheme.typography.cardTitle,
                color = colors.warnText,
            )
            Text(
                text = formatter.duration(live.movingMs),
                style = RideCompTheme.typography.hugeNumber.copy(fontSize = RideCompTheme.dimens.pauseTimeSize),
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.ride_moving_total, formatter.duration(live.elapsedMs)),
                style = RideCompTheme.typography.body,
                color = colors.textSecondary,
            )
        }
        PAUSE_STATS.withFallbacks(live.sensors.snapshot.states.keys).chunked(PAUSE_STATS_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
                row.forEach { metric ->
                    StatCard(
                        label = stringResource(metric.labelRes),
                        value = metric.value(live, formatter),
                        unit = metric.unit(formatter, labels),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseActions(
    onAction: (RideAction) -> Unit,
    onDiscard: (() -> Unit)?,
    isLocked: Boolean,
    sos: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.padding(top = RideCompDimens.blockGap),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        sos()
        Column(
            modifier = Modifier.blockTouches(isLocked),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            BigButton(
                text = stringResource(R.string.ride_resume),
                onClick = { onAction(RideAction.RESUME) },
                // Below 360 dp the primary height (still ≥ 72 dp, §4.4) keeps FINISH on screen (T13.4).
                size = when (RideCompTheme.widthClass) {
                    WindowWidthClass.COMPACT -> BigButtonSize.PRIMARY
                    WindowWidthClass.REGULAR -> BigButtonSize.HERO
                },
                iconRes = UiR.drawable.ic_play,
            )
            BigButton(
                text = stringResource(R.string.ride_finish_save),
                onClick = { onAction(RideAction.FINISH) },
                style = BigButtonStyle.OUTLINE,
            )
            onDiscard?.let {
                BigButton(
                    text = stringResource(R.string.ride_discard),
                    onClick = it,
                    style = BigButtonStyle.TEXT_DANGER,
                )
            }
        }
        Text(
            text = stringResource(if (onDiscard == null) R.string.ride_reopened_note else R.string.ride_discard_note),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Cards of the pause screen (13-UI-SCREENS #9), two per row. */
private val PAUSE_STATS =
    listOf(RideMetric.DISTANCE, RideMetric.AVG_SPEED, RideMetric.ASCENT, RideMetric.AVG_HEART_RATE)
private const val PAUSE_STATS_COLUMNS = 2
