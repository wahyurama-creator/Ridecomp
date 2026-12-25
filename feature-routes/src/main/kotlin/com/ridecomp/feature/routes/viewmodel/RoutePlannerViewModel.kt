package com.ridecomp.feature.routes.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.elevation.RouteProfile
import com.ridecomp.core.engine.map.OfflineMap
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.map.covering
import com.ridecomp.core.engine.planner.DrawnRoute
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanHistory
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.PlannedRoute
import com.ridecomp.core.engine.planner.PlannerConfig
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.RoutePlanner
import com.ridecomp.core.engine.planner.TapTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.EditableRoute
import com.ridecomp.core.usecase.FindPositionUseCase
import com.ridecomp.core.usecase.GetEditableRouteUseCase
import com.ridecomp.core.usecase.GetPlannerStartUseCase
import com.ridecomp.core.usecase.GetRouteProfileUseCase
import com.ridecomp.core.usecase.GetUsualSpeedUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.PlannerStart
import com.ridecomp.core.usecase.PositionResult
import com.ridecomp.core.usecase.SaveDrawnRouteUseCase
import com.ridecomp.core.usecase.ShareDrawnRouteUseCase
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.MapSource
import com.ridecomp.ui.map.PlannerCamera
import com.ridecomp.ui.map.PlannerLine
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the lower part of the planner shows. */
@Immutable
sealed interface PlannerPanel {
    data object Summary : PlannerPanel

    data class Point(val index: Int) : PlannerPanel

    /** "Insert a point here?"; the new point gets number [index] + 1. */
    data class Insert(val index: Int, val at: MapPoint, val snapM: Double) : PlannerPanel

    data object Points : PlannerPanel
}

/** One line above the map, until the next action. */
@Immutable
sealed interface PlannerNotice {
    data class Removed(val number: Int) : PlannerNotice

    data class Moved(val number: Int) : PlannerNotice

    data object Cleared : PlannerNotice

    data object Full : PlannerNotice

    data object NoPermission : PlannerNotice

    data object GpsOff : PlannerNotice

    data object NoPosition : PlannerNotice
}

/** A part of the route that is a straight line, and why. */
@Immutable
data class StraightLeg(val fromNumber: Int, val toNumber: Int, val kind: LegKind)

@Immutable
data class RoutePlannerUiState(
    val points: ImmutableList<MapPoint> = persistentListOf(),
    /** From each point to the next, on a loop also back to the first. */
    val lines: ImmutableList<PlannerLine> = persistentListOf(),
    /** From the start to each point; null = still searched. */
    val distancesM: ImmutableList<Double?> = persistentListOf(),
    /** The whole route; null = still searched. */
    val distanceM: Double? = 0.0,
    /** Heights of the last whole route; the one before it while a change is worked out ([isMeasuring]). */
    val profile: RouteProfile? = null,
    val isMeasuring: Boolean = false,
    val usualSpeedMps: Double? = null,
    val isLoop: Boolean = false,
    val canUndo: Boolean = false,
    val straight: StraightLeg? = null,
    val isTooLong: Boolean = false,
    val panel: PlannerPanel = PlannerPanel.Summary,
    val notice: PlannerNotice? = null,
    val isLeaving: Boolean = false,
    /** The name of the saved route being edited; null for a new one. */
    val editedName: String? = null,
    /** The page with the name and the save button, over the map. */
    val isSaveOpen: Boolean = false,
    val isStoring: Boolean = false,
    val isStoreFailed: Boolean = false,
    /** The whole line is known and measured. */
    val canStore: Boolean = false,
    /** Null until known; the map waits for it. */
    val camera: PlannerCamera? = null,
    val position: MapPoint? = null,
    val isLocating: Boolean = false,
    val regionPaths: ImmutableList<String> = persistentListOf(),
    /** No downloaded map where the map opens, and the rider has not chosen straight lines. */
    val isMapMissing: Boolean = false,
    /** A ride started from outside, e.g. the tile: no second map beside it (case 38). The points stay. */
    val isRiding: Boolean = false,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
)

sealed interface RoutePlannerUiEvent {
    /** [radiusM] = what a finger covers at this zoom. */
    data class Tap(val at: MapPoint, val radiusM: Double) : RoutePlannerUiEvent

    data class Move(val index: Int, val to: MapPoint, val radiusM: Double) : RoutePlannerUiEvent

    data class Select(val index: Int) : RoutePlannerUiEvent

    data class Remove(val index: Int) : RoutePlannerUiEvent

    data object Insert : RoutePlannerUiEvent

    data object ShowPoints : RoutePlannerUiEvent

    data object ClosePanel : RoutePlannerUiEvent

    data object Reverse : RoutePlannerUiEvent

    data object ToggleLoop : RoutePlannerUiEvent

    data object Clear : RoutePlannerUiEvent

    data object Undo : RoutePlannerUiEvent

    data object UseStraightLines : RoutePlannerUiEvent

    data object Locate : RoutePlannerUiEvent

    data object StopLocating : RoutePlannerUiEvent

    /** Closes what is open, asks when a route would be lost, else leaves. */
    data object Back : RoutePlannerUiEvent

    data object Stay : RoutePlannerUiEvent

    data object Discard : RoutePlannerUiEvent

    data object OpenSave : RoutePlannerUiEvent

    data class Save(val name: String) : RoutePlannerUiEvent

    data class Share(val name: String) : RoutePlannerUiEvent
}

sealed interface RoutePlannerEffect {
    data object Leave : RoutePlannerEffect

    data class Saved(val routeId: Long, val isEdited: Boolean) : RoutePlannerEffect
}

/** Use cases of the planner, grouped to keep the constructor short. */
data class RoutePlannerUseCases(
    val getStart: GetPlannerStartUseCase,
    val findPosition: FindPositionUseCase,
    val observeMaps: ObserveOfflineMapsUseCase,
    val observeMapTiles: ObserveMapTilesUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
    val observeLive: ObserveLiveRideUseCase,
    val getProfile: GetRouteProfileUseCase,
    val getUsualSpeed: GetUsualSpeedUseCase,
    val getEditable: GetEditableRouteUseCase,
    val save: SaveDrawnRouteUseCase,
    val share: ShareDrawnRouteUseCase,
)

/**
 * "Create route" (T31.3): the rider taps points, the line follows the roads. [routeId]: a saved one to edit (T31.5).
 */
class RoutePlannerViewModel(
    private val routeId: Long?,
    private val planner: RoutePlanner,
    private val useCases: RoutePlannerUseCases,
    private val savedState: SavedStateHandle,
) : UdfViewModel<RoutePlannerUiState, RoutePlannerUiEvent, RoutePlannerEffect>(RoutePlannerUiState()) {
    val mapSource: StateFlow<MapSource> = useCases.observeMapTiles()
        .map { MapSource(isOnline = it.isOnline, isCached = it.hasCache) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MapSource())

    private var history = PlanHistory(savedState.readPlan())
    private var route = PlannedRoute(emptyList(), emptyList())
    private var search: Job? = null
    private var locating: Job? = null
    private var isMapsChanged = false

    /** What leaving would not lose. */
    private var savedPlan = RoutePlan()
    private var savedRoute: EditableRoute? = null

    /** What the profile was made for; null when it must be made again. */
    private var measured: RoutePlan? = null

    private val loading: Job = viewModelScope.launch { routeId?.let { openSaved(it) } }

    init {
        updateState { copy(isSaveOpen = savedState.get<Boolean>(KEY_SAVE_OPEN) == true) }
        if (routeId == null) {
            show()
            findRoads()
        }
        viewModelScope.launch {
            useCases.observeSettings().collect { updateState { copy(unitSystem = it.unitSystem) } }
        }
        viewModelScope.launch {
            val speedMps = useCases.getUsualSpeed()
            updateState { copy(usualSpeedMps = speedMps) }
        }
        viewModelScope.launch {
            loading.join()
            useCases.getProfile.observeData().drop(1).collect {
                measured = null
                findRoads()
            }
        }
        viewModelScope.launch {
            useCases.observeLive.activeActivityId().collect { id ->
                if (id != null) stopLocating()
                updateState { copy(isRiding = id != null) }
            }
        }
        viewModelScope.launch {
            loading.join()
            val start = useCases.getStart()
            // After Android closed the app the route is still here: open there.
            val first = history.plan.points.firstOrNull()?.tap
            val opening = when {
                // All of a saved route, to see what to change.
                routeId != null && first != null -> route.line().toCamera()
                first != null -> PlannerCamera.Place(first.toMapPoint())
                else -> start.toCamera()
            }
            // The position button may have been faster.
            updateState { copy(camera = camera ?: opening) }
            observeMaps(first?.let { PlannerStart.Place(it) } ?: start)
        }
    }

    /** The saved lines come first: without its map the route must stay as it was (case 35). */
    private suspend fun openSaved(id: Long) {
        val saved = useCases.getEditable(id)
        if (saved == null) {
            sendEffect(RoutePlannerEffect.Leave)
            return
        }
        planner.restore(saved.plan, saved.legs)
        savedPlan = saved.plan
        savedRoute = saved
        // After Android closed the app the edits are still here.
        if (!savedState.contains(KEY_POINTS)) history = PlanHistory(saved.plan)
        updateState { copy(editedName = saved.name) }
        show()
        findRoads()
    }

    private suspend fun observeMaps(start: PlannerStart?) {
        var known: List<String>? = null
        useCases.observeMaps().collect { maps ->
            val paths = maps.map { it.path }
            updateState { copy(regionPaths = paths.toImmutableList(), isMapMissing = isMapMissing(maps, start)) }
            if (known != null && known != paths) {
                isMapsChanged = true
                findRoads()
                showFirstMap()
            }
            known = paths
        }
    }

    /** A new rider saw the whole country until now. */
    private suspend fun showFirstMap() {
        if (currentState.camera != PlannerCamera.Country || history.plan.points.isNotEmpty()) return
        val area = useCases.getStart().toCamera() as? PlannerCamera.Area ?: return
        updateState { copy(camera = area.copy(request = 1)) }
    }

    private fun isMapMissing(maps: List<OfflineMap>, start: PlannerStart?): Boolean {
        val isCovered = when (start) {
            is PlannerStart.Place -> maps.covering(start.at.latDeg, start.at.lonDeg).isNotEmpty()
            is PlannerStart.Area -> true
            null -> maps.isNotEmpty()
        }
        return !isCovered && savedState.get<Boolean>(KEY_STRAIGHT) != true && history.plan.points.isEmpty()
    }

    override fun onEvent(event: RoutePlannerUiEvent) {
        updateState { copy(notice = null) }
        when (event) {
            is RoutePlannerUiEvent.Tap -> tap(event)
            is RoutePlannerUiEvent.Move -> move(event)
            is RoutePlannerUiEvent.Remove -> remove(event.index)
            RoutePlannerUiEvent.Insert -> insert()
            RoutePlannerUiEvent.Reverse -> edit { it.reversed() }
            RoutePlannerUiEvent.ToggleLoop -> edit { if (it.isLoop) it.opened() else it.closed() }
            RoutePlannerUiEvent.Clear -> edit(PlannerNotice.Cleared) { RoutePlan() }
            RoutePlannerUiEvent.Undo -> {
                val before = history.plan
                history = history.undo()
                changed(before)
            }
            RoutePlannerUiEvent.Locate -> locate()
            RoutePlannerUiEvent.StopLocating -> stopLocating()
            else -> onPanelEvent(event)
        }
    }

    private fun onPanelEvent(event: RoutePlannerUiEvent) {
        when (event) {
            is RoutePlannerUiEvent.Select ->
                if (event.index in history.plan.points.indices) open(PlannerPanel.Point(event.index))
            RoutePlannerUiEvent.ShowPoints -> open(PlannerPanel.Points)
            RoutePlannerUiEvent.ClosePanel -> open(PlannerPanel.Summary)
            RoutePlannerUiEvent.UseStraightLines -> {
                savedState[KEY_STRAIGHT] = true
                updateState { copy(isMapMissing = false) }
            }
            RoutePlannerUiEvent.Back -> back()
            RoutePlannerUiEvent.Stay -> updateState { copy(isLeaving = false) }
            RoutePlannerUiEvent.Discard -> sendEffect(RoutePlannerEffect.Leave)
            else -> onSaveEvent(event)
        }
    }

    private fun onSaveEvent(event: RoutePlannerUiEvent) {
        when (event) {
            RoutePlannerUiEvent.OpenSave -> openSave(true)
            is RoutePlannerUiEvent.Save -> store { drawn ->
                val id = useCases.save(drawn, event.name, routeId)
                if (id != null) sendEffect(RoutePlannerEffect.Saved(id, isEdited = routeId != null))
                id != null
            }
            is RoutePlannerUiEvent.Share -> store { drawn ->
                useCases.share(drawn, event.name).also { updateState { copy(isStoring = false) } }
            }
            else -> Unit
        }
    }

    private fun tap(event: RoutePlannerUiEvent.Tap) {
        val at = event.at.toTrailPoint()
        when (val target = route.targetAt(at, event.radiusM)) {
            is TapTarget.Point -> open(PlannerPanel.Point(target.index))
            is TapTarget.Line -> open(
                PlannerPanel.Insert(target.insertAt, target.at.toMapPoint(), PlannerConfig.MIN_TO_ROAD_M),
            )
            TapTarget.Ground -> when {
                // The first tap beside a chosen point only lets it go.
                currentState.panel != PlannerPanel.Summary -> open(PlannerPanel.Summary)
                history.plan.isFull -> updateState { copy(notice = PlannerNotice.Full) }
                else -> edit { it.add(PlanPoint(at, event.radiusM.toSnapM())) }
            }
        }
    }

    private fun move(event: RoutePlannerUiEvent.Move) {
        val to = PlanPoint(event.to.toTrailPoint(), event.radiusM.toSnapM())
        edit(PlannerNotice.Moved(event.index + 1)) { it.move(event.index, to) }
    }

    private fun remove(index: Int) {
        edit(PlannerNotice.Removed(index + 1)) { it.remove(index) }
        if (currentState.panel != PlannerPanel.Points) open(PlannerPanel.Summary)
    }

    private fun insert() {
        val panel = currentState.panel as? PlannerPanel.Insert ?: return
        val before = history.plan
        edit { it.insert(panel.index, PlanPoint(panel.at.toTrailPoint(), panel.snapM)) }
        when {
            history.plan != before -> open(PlannerPanel.Point(panel.index))
            else -> {
                open(PlannerPanel.Summary)
                if (before.isFull) updateState { copy(notice = PlannerNotice.Full) }
            }
        }
    }

    private fun back() {
        when {
            currentState.isSaveOpen -> if (!currentState.isStoring) openSave(false)
            currentState.panel != PlannerPanel.Summary -> open(PlannerPanel.Summary)
            history.plan != savedPlan -> updateState { copy(isLeaving = true) }
            else -> sendEffect(RoutePlannerEffect.Leave)
        }
    }

    private fun openSave(isOpen: Boolean) {
        savedState[KEY_SAVE_OPEN] = isOpen
        updateState { copy(isSaveOpen = isOpen, isStoreFailed = false) }
    }

    /** Once at a time; after a save it stays busy until the screen is gone, so a double tap saves once. */
    private fun store(action: suspend (DrawnRoute) -> Boolean) {
        val state = currentState
        if (state.isStoring || !state.canStore) return
        updateState { copy(isStoring = true, isStoreFailed = false) }
        viewModelScope.launch {
            val isDone = action(DrawnRoute.of(history.plan, route, state.profile))
            if (!isDone) updateState { copy(isStoring = false, isStoreFailed = true) }
        }
    }

    private fun open(panel: PlannerPanel) = updateState { copy(panel = panel) }

    private fun edit(notice: PlannerNotice? = null, change: (RoutePlan) -> RoutePlan) {
        val next = history.edit(change)
        if (next == history) return
        val before = history.plan
        history = next
        changed(before)
        updateState { copy(notice = notice) }
    }

    private fun changed(before: RoutePlan) {
        savedState.writePlan(history.plan)
        show()
        // After undo or reverse the number may be another point's, or nobody's.
        val panel = currentState.panel
        val isOtherPoint = panel is PlannerPanel.Point && !history.plan.hasSamePoint(before, panel.index)
        if (isOtherPoint || panel is PlannerPanel.Insert || history.plan.points.isEmpty()) open(PlannerPanel.Summary)
        findRoads()
    }

    /** One search at a time, always for the newest plan. */
    private fun findRoads() {
        if (search?.isActive == true) return
        search = viewModelScope.launch {
            do {
                if (isMapsChanged) {
                    isMapsChanged = false
                    planner.retryStraight()
                    measured = null
                }
                val isFound = planner.findNext(history.plan)
                show()
                if (!isFound && !isMapsChanged) measure()
            } while (isFound || isMapsChanged || measured != history.plan)
        }
    }

    /** The heights of the whole route; [findRoads] comes back when it was changed meanwhile. */
    private suspend fun measure() {
        val plan = history.plan
        if (measured == plan) return
        measured = plan
        val found = if (route.distanceM > 0) useCases.getProfile(route.line()) else null
        // The climb data was deleted: an unchanged line keeps the heights it was saved with (T31.6).
        val isLacking = found != null && found.points.any { it.elevationM == null }
        val profile = savedRoute?.takeIf { isLacking && it.legs == route.legs }?.profile ?: found
        updateState { copy(profile = profile, isMeasuring = !isMeasured(), canStore = isMeasured() && route.canSave) }
    }

    private fun show() {
        val plan = history.plan
        val planned = planner.now(plan)
        route = planned
        val distances = planned.legs.runningFold(0.0 as Double?) { sum, leg ->
            if (sum == null || leg == null) null else sum + leg.distanceM
        }
        val straight = planned.legs.indexOfLast { it != null && it.kind != LegKind.ROAD }
        updateState {
            copy(
                points = planned.places.map { it.toMapPoint() }.toImmutableList(),
                lines = planned.legs.map { leg ->
                    PlannerLine(
                        points = leg?.points.orEmpty().map { it.toMapPoint() }.toImmutableList(),
                        isRoad = leg?.kind == LegKind.ROAD,
                    )
                }.toImmutableList(),
                distancesM = distances.take(plan.points.size).toImmutableList(),
                distanceM = distances.last(),
                isLoop = plan.isLoop,
                canUndo = history.canUndo,
                straight = planned.legs.getOrNull(straight)?.let {
                    StraightLeg(straight + 1, (straight + 1) % plan.points.size + 1, it.kind)
                },
                isTooLong = planned.isTooLong,
                isMeasuring = !isMeasured(),
                canStore = isMeasured() && planned.canSave,
            )
        }
    }

    private fun isMeasured() = measured == history.plan

    private fun locate() {
        if (locating?.isActive == true) return
        updateState { copy(isLocating = true) }
        locating = viewModelScope.launch {
            val result = useCases.findPosition()
            updateState {
                when (result) {
                    is PositionResult.Found -> {
                        val at = result.at.toMapPoint()
                        // Also when the position is the same as before: the map may have been moved away.
                        val request = camera?.request ?: 0
                        copy(isLocating = false, position = at, camera = PlannerCamera.Place(at, request + 1))
                    }
                    PositionResult.NoPermission -> copy(isLocating = false, notice = PlannerNotice.NoPermission)
                    PositionResult.GpsOff -> copy(isLocating = false, notice = PlannerNotice.GpsOff)
                    PositionResult.NotFound -> copy(isLocating = false, notice = PlannerNotice.NoPosition)
                }
            }
        }
    }

    private fun stopLocating() {
        locating?.cancel()
        updateState { copy(isLocating = false) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_STRAIGHT = "straight"
        const val KEY_SAVE_OPEN = "saveOpen"
    }
}

/** True when number [index] is still the same point, perhaps moved. */
private fun RoutePlan.hasSamePoint(before: RoutePlan, index: Int): Boolean {
    val now = points.getOrNull(index) ?: return false
    val isOnlyOneMoved = points.size == before.points.size &&
        points.indices.all { it == index || points[it] == before.points[it] }
    return now == before.points.getOrNull(index) || isOnlyOneMoved
}

private fun Double.toSnapM() = coerceIn(PlannerConfig.MIN_TO_ROAD_M, PlannerConfig.MAX_TO_ROAD_M)

private fun TrailPoint.toMapPoint() = MapPoint(latDeg, lonDeg)

private fun MapPoint.toTrailPoint() = TrailPoint(latDeg, lonDeg)

private fun List<TrailPoint>.toCamera() = PlannerCamera.Area(
    MapPoint(minOf { it.latDeg }, minOf { it.lonDeg }),
    MapPoint(maxOf { it.latDeg }, maxOf { it.lonDeg }),
)

private fun PlannerStart?.toCamera(): PlannerCamera = when (this) {
    is PlannerStart.Place -> PlannerCamera.Place(at.toMapPoint())
    is PlannerStart.Area ->
        PlannerCamera.Area(MapPoint(bounds.minLat, bounds.minLon), MapPoint(bounds.maxLat, bounds.maxLon))
    null -> PlannerCamera.Country
}

/** The plan as plain numbers: it survives when Android closes the app (T31.3); the undo steps do not. */
private fun SavedStateHandle.writePlan(plan: RoutePlan) {
    this[KEY_POINTS] = plan.points.flatMap { listOf(it.tap.latDeg, it.tap.lonDeg, it.snapM) }.toDoubleArray()
    this[KEY_LOOP] = plan.isLoop
}

private fun SavedStateHandle.readPlan(): RoutePlan = RoutePlan(
    points = get<DoubleArray>(KEY_POINTS)?.toList().orEmpty().chunked(NUMBERS_PER_POINT) { (lat, lon, snapM) ->
        PlanPoint(TrailPoint(lat, lon), snapM)
    },
    isLoop = get<Boolean>(KEY_LOOP) == true,
)

private const val KEY_POINTS = "points"
private const val KEY_LOOP = "loop"
private const val NUMBERS_PER_POINT = 3
