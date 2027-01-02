package com.ridecomp.feature.routes.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.planner.LegChoice
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlannerConfig
import com.ridecomp.feature.routes.R
import com.ridecomp.feature.routes.viewmodel.PlannerNotice
import com.ridecomp.feature.routes.viewmodel.PlannerPanel
import com.ridecomp.feature.routes.viewmodel.RoutePlannerEffect
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUiState
import com.ridecomp.feature.routes.viewmodel.RoutePlannerViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.FittingLabels
import com.ridecomp.ui.map.LocalMapMotionWatch
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.MapSource
import com.ridecomp.ui.map.PlannerDrawing
import com.ridecomp.ui.map.PlannerMapActions
import com.ridecomp.ui.map.PlannerWay
import com.ridecomp.ui.map.RoutePlannerMap
import com.ridecomp.ui.map.above
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.isLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** The rider draws a route (T31.3). GPS runs only after a tap on the position button, and stops with the screen. */
@Composable
fun RoutePlannerRoute(
    onBack: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    /** The route is stored; true = in the place of the one that was edited. */
    onSaved: (routeId: Long, isEdited: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    routeId: Long? = null,
    /** A spot of a city: the way there is drawn to begin with (T39.10b). */
    spotId: String? = null,
    viewModel: RoutePlannerViewModel = koinViewModel { parametersOf(routeId, spotId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mapSource by viewModel.mapSource.collectAsStateWithLifecycle()
    // Granted before: Android answers at once, without a question.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.onEvent(RoutePlannerUiEvent.Locate)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onEvent(RoutePlannerUiEvent.StopLocating) }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            RoutePlannerEffect.Leave -> onBack()
            is RoutePlannerEffect.Saved -> onSaved(effect.routeId, effect.isEdited)
        }
    }
    BackHandler { viewModel.onEvent(RoutePlannerUiEvent.Back) }
    // One map at a time; the planner's view and the typed name are still there when the rider switches.
    val pages = rememberSaveableStateHolder()
    val isSaving = state.isSaveOpen && !state.isRiding
    // No card about a stuttering map over the planner's own question, nor over the page where the name is typed.
    val watch = LocalMapMotionWatch.current.takeUnless { isSaving || state.isMapMissing }
    CompositionLocalProvider(LocalMapMotionWatch provides watch) {
        if (isSaving) {
            pages.SaveableStateProvider(PAGE_SAVE) {
                SaveRoutePage(state, mapSource, viewModel::onEvent, onOpenOfflineMaps, modifier)
            }
        } else {
            pages.SaveableStateProvider(PAGE_MAP) {
                RoutePlannerScreen(
                    state = state,
                    mapSource = mapSource,
                    onEvent = viewModel::onEvent,
                    onLocate = {
                        permission.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                    onOpenOfflineMaps = onOpenOfflineMaps,
                    modifier = modifier,
                )
            }
        }
    }
}

private const val PAGE_SAVE = "save"
private const val PAGE_MAP = "map"

@Composable
fun RoutePlannerScreen(
    state: RoutePlannerUiState,
    mapSource: MapSource,
    onEvent: (RoutePlannerUiEvent) -> Unit,
    onLocate: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var touchedM by remember { mutableStateOf<Double?>(null) }
    val touch = ChartTouch(touchedM) { touchedM = it }
    // As the rider left it: a panel about one point opens it, and leaves it small again.
    var isShrunk by rememberSaveable { mutableStateOf(false) }
    val canShrink = !state.isRiding && !state.isMapMissing
    val isSmall = isShrunk && canShrink && state.panel == PlannerPanel.Summary
    val pull = remember { SheetPull(isSmall) }
    val isLandscape = isLandscape()
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val maxPanelHeight = windowHeight * PANEL_MAX_PART
    val map: @Composable (Modifier) -> Unit = {
        PlannerMapArea(
            state = state,
            mapSource = mapSource,
            touchedM = touchedM,
            onEvent = onEvent,
            onLocate = onLocate,
            coveredPx = { if (isLandscape) 0 else pull.heightPx },
            modifier = it,
        )
    }
    val panel: @Composable (Modifier) -> Unit = { panelModifier ->
        if (state.isRiding) {
            Spacer(panelModifier)
        } else if (state.isMapMissing) {
            NoMapPanel(
                // Without any map to see, straight lines could not be placed.
                canUseStraight = mapSource.hasTiles || state.regionPaths.isNotEmpty(),
                onDownload = onOpenOfflineMaps,
                onUseStraight = { onEvent(RoutePlannerUiEvent.UseStraightLines) },
                modifier = panelModifier,
            )
        } else {
            PlannerPanelContent(state, touch, onEvent, onOpenOfflineMaps, isSmall, panelModifier)
        }
    }
    Box(modifier = modifier.fillMaxSize().background(RideCompTheme.colors.bg)) {
        // One place for the map in both: turning the phone keeps what it shows.
        map(Modifier.align(Alignment.TopStart).fillMaxWidth(if (isLandscape) HALF else 1f).fillMaxHeight())
        if (isLandscape) {
            panel(Modifier.align(Alignment.TopEnd).fillMaxWidth(HALF).fillMaxHeight())
        } else {
            PlannerSheet(
                isSmall = isSmall,
                pull = pull,
                onSmall = { small ->
                    isShrunk = small
                    if (small && state.panel != PlannerPanel.Summary) onEvent(RoutePlannerUiEvent.ClosePanel)
                },
                small = { SmallSummary(state) { isShrunk = false } },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                canShrink = canShrink,
            ) {
                // The same height for most panels: the buttons on the map must not jump under the finger.
                val minHeight = minOf(PANEL_MIN_HEIGHT, maxPanelHeight)
                panel(Modifier.fillMaxWidth().heightIn(min = minHeight, max = maxPanelHeight))
            }
        }
    }
    if (state.isLeaving) LeaveDialog(isEdit = state.editedName != null, onEvent)
}

@Composable
private fun LeaveDialog(isEdit: Boolean, onEvent: (RoutePlannerUiEvent) -> Unit) {
    ConfirmDialog(
        title = stringResource(if (isEdit) R.string.planner_leave_edit_title else R.string.planner_leave_title),
        message = stringResource(if (isEdit) R.string.planner_leave_edit_text else R.string.planner_leave_text),
        confirmLabel = stringResource(R.string.planner_discard),
        dismissLabel = stringResource(R.string.planner_stay),
        onConfirm = { onEvent(RoutePlannerUiEvent.Discard) },
        onDismiss = { onEvent(RoutePlannerUiEvent.Stay) },
        iconRes = UiR.drawable.ic_warning,
    )
}

@Composable
private fun PlannerMapArea(
    state: RoutePlannerUiState,
    mapSource: MapSource,
    touchedM: Double?,
    onEvent: (RoutePlannerUiEvent) -> Unit,
    onLocate: () -> Unit,
    coveredPx: () -> Int,
    modifier: Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        state.camera?.takeIf { !state.isRiding }?.let { camera ->
            RoutePlannerMap(
                drawing = PlannerDrawing(
                    points = state.points,
                    lines = state.lines,
                    selected = (state.panel as? PlannerPanel.Point)?.index,
                    candidate = (state.panel as? PlannerPanel.Insert)?.at,
                    position = state.position,
                    others = state.waysNotTaken(),
                ),
                camera = camera,
                mapSource = mapSource,
                regionPaths = state.regionPaths,
                description = stringResource(R.string.planner_map),
                actions = PlannerMapActions(
                    onTap = { at, radiusM -> onEvent(RoutePlannerUiEvent.Tap(at, radiusM)) },
                    onMove = { index, to, radiusM -> onEvent(RoutePlannerUiEvent.Move(index, to, radiusM)) },
                    onDragging = { isDragging = it },
                    onLocate = onLocate,
                    onWay = { index ->
                        state.choices.filter { it.style != state.style }.getOrNull(index)
                            ?.let { onEvent(RoutePlannerUiEvent.ChooseStyle(it.style)) }
                    },
                ),
                modifier = Modifier.matchParentSize(),
                isLocating = state.isLocating,
                touched = touchedM?.let { state.profile?.at(it) }?.let { MapPoint(it.latDeg, it.lonDeg) },
                coveredPx = coveredPx,
            )
        }
        val isAsking = state.isMapMissing && !state.isRiding
        if (isAsking) MapCover(Modifier.matchParentSize())
        val tip = when {
            state.isRiding -> stringResource(R.string.routes_create_riding)
            state.isMapMissing -> null
            touchedM != null -> stringResource(R.string.planner_tip_chart)
            isDragging -> stringResource(R.string.planner_tip_drop)
            else -> state.tip()
        }
        // Only the question needs to know where the panel is; the rest hangs at the top.
        val overlay = if (isAsking) Modifier.above(coveredPx) else Modifier
        MapOverlay(state, tip, isAsking, onEvent, Modifier.matchParentSize().then(overlay))
    }
}

/** The other routes to choose from, or for one leg the open roads or the straighter way. */
@Composable
private fun RoutePlannerUiState.waysNotTaken(): ImmutableList<PlannerWay> {
    val names = choices.map { stringResource(it.style.nameRes) }
    return remember(choices, style, options, panel, names) {
        when (panel) {
            PlannerPanel.Summary -> choices.zip(names)
                .filter { (choice, _) -> choice.style != style }
                .map { (choice, name) -> PlannerWay(choice.points, name, choice.nameAt) }
            is PlannerPanel.Leg -> {
                val way = if (options?.chosen == LegChoice.ROADS) options.direct else options?.roads
                listOf(PlannerWay(way?.points.orEmpty().map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList()))
            }
            else -> emptyList()
        }.toImmutableList()
    }
}

/** The header with a tip below it, or the question about the missing map. */
@Composable
private fun MapOverlay(
    state: RoutePlannerUiState,
    tip: String?,
    isAsking: Boolean,
    onEvent: (RoutePlannerUiEvent) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.padding(RideCompDimens.spacingSm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isAsking) BelowHeader else Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        PlannerHeader(state, onEvent)
        if (isAsking) NoMapCard(Modifier.weight(1f, fill = false))
        if (tip != null) MapTip(tip)
    }
}

@Composable
private fun PlannerHeader(state: RoutePlannerUiState, onEvent: (RoutePlannerUiEvent) -> Unit) {
    val back = stringResource(R.string.planner_back)
    val showPoints = stringResource(R.string.planner_show_points)
    val title = stringResource(if (state.editedName == null) R.string.planner_title else R.string.planner_edit_title)
    val points = pluralStringResource(R.plurals.planner_points, state.points.size, state.points.size)
        .takeIf { state.points.isNotEmpty() && !state.isRiding }
    val chips = if (points == null) 1 else 2
    // Both on one line: at 320 dp with a large font they shrink together (T27.7).
    FittingLabels(
        labels = listOf(title + points.orEmpty()),
        style = RideCompTheme.typography.cardTitle,
        labelWidth = { it - CHIP_EXTRA_WIDTH * chips - RideCompDimens.spacingS * (chips - 1) },
    ) { style ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            HeaderChip(
                onClick = { onEvent(RoutePlannerUiEvent.Back) },
                label = back,
                icon = com.ridecomp.ui.R.drawable.ic_arrow_back,
            ) {
                HeaderText(title, style, Modifier.semantics { heading() })
            }
            if (points != null) {
                HeaderChip(
                    onClick = { onEvent(RoutePlannerUiEvent.ShowPoints) },
                    label = showPoints,
                    icon = com.ridecomp.ui.R.drawable.ic_list,
                ) {
                    HeaderText(points, style)
                }
            }
        }
    }
}

@Composable
private fun HeaderText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(text = text, style = style, color = RideCompTheme.colors.textPrimary, maxLines = 1, modifier = modifier)
}

/** What a [HeaderChip] is wider than its text. */
private val CHIP_EXTRA_WIDTH = RideCompDimens.spacingM * 2 + RideCompDimens.iconSize + RideCompDimens.spacingSm

@Composable
private fun HeaderChip(onClick: () -> Unit, label: String, icon: Int, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .background(RideCompTheme.colors.surface)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            tint = RideCompTheme.colors.textPrimary,
            modifier = Modifier.size(RideCompDimens.iconSize),
        )
        content()
    }
}

@Composable
private fun MapTip(text: String) {
    Text(
        text = text,
        style = RideCompTheme.typography.bodyStrong,
        color = RideCompTheme.colors.bg,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
            .background(RideCompTheme.colors.textPrimary)
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingS)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** What just happened first, then what the rider should know, then what can be done. */
@Composable
private fun RoutePlannerUiState.tip(): String? {
    val straight = straight
    val panel = panel
    return when {
        notice != null -> notice.text()
        isTooLong -> stringResource(R.string.planner_too_long)
        isStartMissing -> stringResource(R.string.planner_tip_start)
        panel is PlannerPanel.Point -> stringResource(R.string.planner_tip_move, panel.index + 1)
        panel is PlannerPanel.Insert -> stringResource(R.string.planner_tip_line)
        panel == PlannerPanel.Points || panel is PlannerPanel.Leg -> null
        straight != null -> stringResource(straight.kind.straightRes(), straight.fromNumber, straight.toNumber)
        // At 320 dp the map needs the room; by then the rider knows.
        points.size > 1 && RideCompTheme.widthClass == WindowWidthClass.COMPACT -> null
        else -> stringResource(R.string.planner_tip_add)
    }
}

@Composable
private fun PlannerNotice.text(): String = when (this) {
    is PlannerNotice.Removed -> stringResource(R.string.planner_removed, number)
    is PlannerNotice.Moved -> stringResource(R.string.planner_moved, number)
    PlannerNotice.Cleared -> stringResource(R.string.planner_cleared)
    PlannerNotice.Full -> stringResource(R.string.planner_full, PlannerConfig.MAX_POINTS)
    PlannerNotice.NoPermission -> stringResource(R.string.planner_no_permission)
    PlannerNotice.GpsOff -> stringResource(R.string.planner_gps_off)
    PlannerNotice.NoPosition -> stringResource(R.string.planner_no_position)
}

@StringRes
private fun LegKind.straightRes(): Int = when (this) {
    LegKind.ROAD, LegKind.DIRECT, LegKind.CHOSEN, LegKind.NO_MAP -> R.string.planner_straight_no_map
    LegKind.OFF_ROAD -> R.string.planner_straight_off_road
    LegKind.NO_WAY -> R.string.planner_straight_no_way
    LegKind.TOO_FAR -> R.string.planner_straight_too_far
}

/** Covers the map: it takes the taps, so no point is placed by accident. */
@Composable
private fun MapCover(modifier: Modifier) {
    Box(
        modifier = modifier
            .background(RideCompTheme.colors.bg.copy(alpha = COVER_ALPHA))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    )
}

/** Scrolls where a small map and a large font leave too little room. */
@Composable
private fun NoMapCard(modifier: Modifier) {
    Column(
        modifier = modifier
            .padding(horizontal = RideCompDimens.spacingM - RideCompDimens.spacingSm)
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .background(RideCompTheme.colors.surface)
            .verticalScroll(rememberScrollState())
            .padding(RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        Text(
            text = stringResource(R.string.planner_no_map_title),
            style = RideCompTheme.typography.title,
            color = RideCompTheme.colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.planner_no_map_text),
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textSecondary,
        )
    }
}

/** The header at the top, a card in the middle of the map, or right under the header when it is too tall for that. */
internal object BelowHeader : Arrangement.Vertical {
    override val spacing = RideCompDimens.spacingSm

    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        var top = 0
        sizes.forEachIndexed { index, size ->
            outPositions[index] = if (index == 0) 0 else maxOf(top, (totalSize - size) / 2)
            top = outPositions[index] + size + spacing.roundToPx()
        }
    }
}

private const val COVER_ALPHA = 0.8f

/** Numbers, chart, legend and buttons: the summary, which the others match. */
private val PANEL_MIN_HEIGHT = RideCompDimens.chartHeight + RideCompDimens.touchTargetMin * 3 + RideCompDimens.spacingSm

/** On a low screen the panel scrolls, the map stays usable. */
private const val PANEL_MAX_PART = 0.5f

/** Beside each other in landscape. */
private const val HALF = 0.5f

@ThemePreviews
@Composable
private fun RoutePlannerPreview() {
    RideCompPreview {
        RoutePlannerScreen(
            state = RoutePlannerUiState(
                points = persistentListOf(MapPoint(0.0, 0.0), MapPoint(0.01, 0.0)),
                distancesM = persistentListOf(0.0, 1_200.0),
                distanceM = 1_200.0,
                canUndo = true,
            ),
            mapSource = MapSource(),
            onEvent = {},
            onLocate = {},
            onOpenOfflineMaps = {},
        )
    }
}
