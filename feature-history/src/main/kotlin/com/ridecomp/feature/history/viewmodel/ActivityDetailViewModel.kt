package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.GuideTip
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.SentRide
import com.ridecomp.core.model.StravaStatus
import com.ridecomp.core.model.StravaUpload
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.ActivityAnalysis
import com.ridecomp.core.usecase.AnalysisSectionKind
import com.ridecomp.core.usecase.AnalysisStatKind
import com.ridecomp.core.usecase.BadgeBook
import com.ridecomp.core.usecase.ChartPoint
import com.ridecomp.core.usecase.ClimbData
import com.ridecomp.core.usecase.ClimbRecalculation
import com.ridecomp.core.usecase.ComparableRides
import com.ridecomp.core.usecase.ContinueRideResult
import com.ridecomp.core.usecase.ContinueSavedRideUseCase
import com.ridecomp.core.usecase.DeleteActivityUseCase
import com.ridecomp.core.usecase.DismissTipUseCase
import com.ridecomp.core.usecase.ExportFormat
import com.ridecomp.core.usecase.FtpEstimate
import com.ridecomp.core.usecase.GetComparableRidesUseCase
import com.ridecomp.core.usecase.GetLapsUseCase
import com.ridecomp.core.usecase.GetRideRewardsUseCase
import com.ridecomp.core.usecase.HasBarometerUseCase
import com.ridecomp.core.usecase.HrMaxSource
import com.ridecomp.core.usecase.LoadActivityAnalysisUseCase
import com.ridecomp.core.usecase.LoadWorkoutResultUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveCanContinueRideUseCase
import com.ridecomp.core.usecase.ObserveClimbDataUseCase
import com.ridecomp.core.usecase.ObserveGuideUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveProfileUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveStravaStatusUseCase
import com.ridecomp.core.usecase.ObserveStravaUploadUseCase
import com.ridecomp.core.usecase.QueueStravaUploadUseCase
import com.ridecomp.core.usecase.RecalculateRideClimbUseCase
import com.ridecomp.core.usecase.RideLoss
import com.ridecomp.core.usecase.SaveActivityFileUseCase
import com.ridecomp.core.usecase.SaveRideAsRouteUseCase
import com.ridecomp.core.usecase.ShareActivityFileUseCase
import com.ridecomp.core.usecase.SuggestExportFileNameUseCase
import com.ridecomp.core.usecase.WorkoutResult
import com.ridecomp.core.usecase.ZoneTimeSlice
import com.ridecomp.core.usecase.isDuration
import com.ridecomp.core.usecase.routeGaps
import com.ridecomp.core.usecase.valueOf
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.component.ChartValue
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.map.MapSource
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Outcome message of the last action, shown once. */
enum class FileMessage { EXPORT_FAILED, SAVED, ROUTE_SAVED, ROUTE_FAILED, CONTINUE_NOT_ALLOWED, CONTINUE_NO_LOCATION }

@Immutable
data class ActivityDetailUiState(
    val activity: Activity? = null,
    val isMissing: Boolean = false,
    /** The bike ridden (T10.32); null when it is not known or deleted since. */
    val bike: Bike? = null,
    val laps: ImmutableList<Lap> = persistentListOf(),
    /** Sections in page order, charts vs distance (km/mi) in display units, ≤ 300 points; only those with data. */
    val sections: ImmutableList<DetailSection> = persistentListOf(),
    /** The ride's line for the route sketch (same downsampling as the charts); empty without GPS. */
    val route: ImmutableList<MapPoint> = persistentListOf(),
    /** Segments of [route] drawn without GPS (index i = the line from point i to i + 1), shown dashed (D-149). */
    val routeGaps: ImmutableList<Int> = persistentListOf(),
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** The phone has no barometer: climbing comes from GPS and is an estimate (D-148). */
    val isAscentEstimated: Boolean = false,
    val isWorking: Boolean = false,
    val message: FileMessage? = null,
    /** Null while loading; the upload row needs a connected account (T5.3). */
    val stravaStatus: StravaStatus? = null,
    val stravaUpload: StravaUpload? = null,
    /** Time in heart-rate zones (T11.5); null without heart rate or without a known HR max. */
    val heartRateZones: DetailHeartRateZones? = null,
    /** Time in power zones (T11.6): power meter, else estimated power; null without either. */
    val powerZones: DetailPowerZones? = null,
    /** Speed by kilometer or mile in display units (T27.5); null when nothing moved. */
    val speedSplits: DetailSpeedSplits? = null,
    /** Time in each cadence range; empty without a cadence sensor. */
    val cadence: ImmutableList<ZoneTimeSlice> = persistentListOf(),
    /** True once the sections are loaded, so a missing heart rate is not mistaken for "still loading". */
    val isAnalysisLoaded: Boolean = false,
    /** The rider closed the "Pasang sensor detak jantung" card for good (T11.5); hidden until known. */
    val isHeartRateTipDismissed: Boolean = true,
    /** The ridden workout against its plan (T23.4); null for a ride without one. */
    val workoutResult: WorkoutResult? = null,
    /** The rides on the same route (T29.2); null for a ride that cannot be compared. */
    val comparable: ComparableRides? = null,
    /** Climb data where the ride started (T27.3c); null without GPS, outside the provinces or not needed. */
    val climbData: ClimbData? = null,
    val isClimbCalculating: Boolean = false,
    /** How the last recalculation ended; null before it and once other climb data is stored. */
    val climbResult: ClimbRecalculation? = null,
    /** The ride ended just now and can still go on (T37.3). */
    val canContinue: Boolean = false,
    /** What goes with the ride when it is deleted; null until [ActivityDetailUiEvent.DeleteAsked] found it. */
    val loss: RideLoss? = null,
) {
    val hasHeartRate: Boolean get() = sections.any { it.kind == AnalysisSectionKind.HEART_RATE }

    /** The ride has heart rate but neither HR max nor birth year is known: ask to fill the profile. */
    val isHrMaxMissing: Boolean get() = isAnalysisLoaded && hasHeartRate && heartRateZones == null

    /** False while loading, and in a build without Strava (D-82). */
    val hasStrava: Boolean get() = stravaStatus != null && stravaStatus != StravaStatus.Unavailable

    /** Going on with the ride leaves this version of it on Strava (T37.4). */
    val isOnStrava: Boolean
        get() = stravaUpload?.let { it.stravaActivityId != null || it.state == StravaUploadState.PROCESSING } == true

    /** What Strava still has of a ride gone on with since; null when it is up to date or not there. */
    val outdatedOnStrava: SentRide?
        get() = stravaUpload?.takeIf { hasStrava && activity != null && it.isOutdated(activity.totals) }?.sent

    /** A ride without heart rate invites to pair a sensor, until the card is closed (T11.5). */
    val isHeartRateTipShown: Boolean get() = isAnalysisLoaded && !hasHeartRate && !isHeartRateTipDismissed
}

/** Average speed of each [step] km or mi in display units; null = no movement; [fastest] = index to highlight. */
@Immutable
data class DetailSpeedSplits(val step: Double, val speeds: ImmutableList<Double?>, val fastest: Int?)

/**
 * Time in power zones Z1..Z7 for the page: [ftp] with where it comes from, [isEstimatedPower] when the ride
 * has no power meter (the card then says "Perkiraan").
 */
@Immutable
data class DetailPowerZones(
    val ftp: FtpEstimate,
    val isEstimatedPower: Boolean,
    val zones: ImmutableList<ZoneTimeSlice>,
    val totalSeconds: Long,
)

/** Time in zones Z1..Z5 for the page; [isEstimated] when HR max is 220 − age, not from the profile. */
@Immutable
data class DetailHeartRateZones(
    val hrMaxBpm: Int,
    val isEstimated: Boolean,
    val zones: ImmutableList<ZoneTimeSlice>,
    val totalSeconds: Long,
)

sealed interface ActivityDetailUiEvent {
    /** The screen is shown (again): a ride on the same route may have been deleted meanwhile. */
    data object Shown : ActivityDetailUiEvent

    data class Share(val format: ExportFormat) : ActivityDetailUiEvent

    /** "Save to Downloads": the document was picked via SAF. */
    data class SaveTo(val format: ExportFormat, val destinationUri: String) : ActivityDetailUiEvent

    /** "Delete" was tapped; the sheet that asks for sure opens once [ActivityDetailUiState.loss] is known. */
    data object DeleteAsked : ActivityDetailUiEvent

    /** The page opened by saving the ride (T39.4): [ActivityDetailEffect.Rewarded] follows if it brought something. */
    data object SavedJustNow : ActivityDetailUiEvent

    data object Delete : ActivityDetailUiEvent

    /** Queue (or retry) the upload to Strava. */
    data object UploadToStrava : ActivityDetailUiEvent

    /** "Jadikan rute" (T22.1): saves the ride's track as a new route, replacing one made earlier from it. */
    data object SaveAsRoute : ActivityDetailUiEvent

    /** "Jangan tampilkan lagi" on the heart-rate sensor card (T11.5). */
    data object DismissHeartRateTip : ActivityDetailUiEvent

    /** "Hitung ulang tanjakan" from the downloaded climb data (T27.3c). */
    data object RecalculateClimb : ActivityDetailUiEvent

    /** "Lanjutkan ride ini", confirmed (T37.3). */
    data object ContinueRide : ActivityDetailUiEvent

    data object MessageShown : ActivityDetailUiEvent
}

sealed interface ActivityDetailEffect {
    data object Deleted : ActivityDetailEffect

    /** The ride records again: to the ride page. */
    data object Continued : ActivityDetailEffect

    /** The ride saved just now brought a streak or badges to show. */
    data object Rewarded : ActivityDetailEffect

    /** Opened again but not recording: to the home page, where it can be continued or saved. */
    data object ContinueFailed : ActivityDetailEffect
}

/** Use cases of the detail screen, grouped to keep the constructor short (KT-05). */
data class ActivityDetailUseCases(
    val observeActivity: ObserveActivityUseCase,
    val getLaps: GetLapsUseCase,
    val loadAnalysis: LoadActivityAnalysisUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
    val observeProfile: ObserveProfileUseCase,
    val share: ShareActivityFileUseCase,
    val save: SaveActivityFileUseCase,
    val suggestName: SuggestExportFileNameUseCase,
    val delete: DeleteActivityUseCase,
    val observeMapTiles: ObserveMapTilesUseCase,
    val observeGuide: ObserveGuideUseCase,
    val dismissTip: DismissTipUseCase,
    val hasBarometer: HasBarometerUseCase,
    val saveAsRoute: SaveRideAsRouteUseCase,
    val loadWorkoutResult: LoadWorkoutResultUseCase,
    val getComparable: GetComparableRidesUseCase,
    val observeClimbData: ObserveClimbDataUseCase,
    val recalculateClimb: RecalculateRideClimbUseCase,
    val observeCanContinue: ObserveCanContinueRideUseCase,
    val continueSaved: ContinueSavedRideUseCase,
    val badges: BadgeBook,
    val getRewards: GetRideRewardsUseCase,
    val observeBikes: ObserveBikeChoiceUseCase,
)

/** Activity detail (T1.13): totals, charts, laps; export/share FIT & GPX (T1.14); delete. */
/** Strava upload of the ride (T5.3). */
data class ActivityStravaUseCases(
    val observeStatus: ObserveStravaStatusUseCase,
    val observeUpload: ObserveStravaUploadUseCase,
    val queueUpload: QueueStravaUploadUseCase,
)

class ActivityDetailViewModel(
    private val activityId: Long,
    useCases: ActivityDetailUseCases,
    private val strava: ActivityStravaUseCases,
    private val dispatchers: DispatcherProvider,
) : UdfViewModel<ActivityDetailUiState, ActivityDetailUiEvent, ActivityDetailEffect>(
    ActivityDetailUiState(isAscentEstimated = !useCases.hasBarometer()),
) {
    /**
     * The track on the online map while there is internet or from the tile cache offline (D-90, T11.11), else
     * the sketch; watched only while shown.
     */
    val mapSource: StateFlow<MapSource> = useCases.observeMapTiles()
        .map { MapSource(isOnline = it.isOnline, isCached = it.hasCache) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(MAP_STOP_TIMEOUT_MS), MapSource())

    private val observeActivity = useCases.observeActivity
    private val getLaps = useCases.getLaps
    private val loadAnalysis = useCases.loadAnalysis
    private val share = useCases.share
    private val save = useCases.save
    private val suggestName = useCases.suggestName
    private val delete = useCases.delete
    private val lostWith = useCases.badges::lostWith
    private val getRewards = useCases.getRewards
    private val dismissTip = useCases.dismissTip
    private val saveAsRoute = useCases.saveAsRoute
    private val getComparable = useCases.getComparable
    private val recalculateClimb = useCases.recalculateClimb
    private val continueSaved = useCases.continueSaved
    private var comparableJob: Job? = null
    private var rewardsJob: Job? = null

    init {
        viewModelScope.launch {
            observeActivity(activityId).collect { activity ->
                updateState { copy(activity = activity, isMissing = activity == null) }
            }
        }
        viewModelScope.launch {
            val bikeId = observeActivity(activityId).map { it?.bikeId }.distinctUntilChanged()
            combine(bikeId, useCases.observeBikes()) { id, choice -> choice.bikes.firstOrNull { it.id == id } }
                .collect { bike -> updateState { copy(bike = bike) } }
        }
        viewModelScope.launch {
            val result = withContext(dispatchers.default) { useCases.loadWorkoutResult(activityId) }
            updateState { copy(workoutResult = result) }
        }
        viewModelScope.launch {
            useCases.observeGuide().collect { guide ->
                updateState { copy(isHeartRateTipDismissed = GuideTip.HEART_RATE_ZONES in guide.dismissed) }
            }
        }
        viewModelScope.launch {
            useCases.observeCanContinue(activityId).collect { updateState { copy(canContinue = it) } }
        }
        viewModelScope.launch {
            strava.observeStatus().collect { status -> updateState { copy(stravaStatus = status) } }
        }
        viewModelScope.launch {
            strava.observeUpload(activityId).collect { upload -> updateState { copy(stravaUpload = upload) } }
        }
        viewModelScope.launch {
            // The totals change when the climb is worked out again, also right after the ride is saved; the
            // profile when the rider fills in the HR max this page asks for.
            combine(
                useCases.observeSettings().map { it.unitSystem }.distinctUntilChanged(),
                observeActivity(activityId).mapNotNull { it?.totals }.distinctUntilChanged(),
                useCases.observeProfile().distinctUntilChanged(),
            ) { unitSystem, totals, _ -> unitSystem to totals }.collect { (unitSystem, totals) ->
                updateState { copy(unitSystem = unitSystem) }
                loadDetails(unitSystem, totals)
            }
        }
        if (!useCases.hasBarometer()) {
            viewModelScope.launch {
                val start = uiState.mapNotNull { it.route.firstOrNull() }.first()
                useCases.observeClimbData(start.latDeg, start.lonDeg).collect { data ->
                    updateState { copy(climbData = data, climbResult = null) }
                }
            }
        }
    }

    /** File name to propose in the SAF dialog. */
    suspend fun suggestedFileName(format: ExportFormat): String? = suggestName(activityId, format)

    override fun onEvent(event: ActivityDetailUiEvent) {
        when (event) {
            ActivityDetailUiEvent.Shown -> loadComparable()
            is ActivityDetailUiEvent.Share -> runFileAction(successMessage = null) { share(activityId, event.format) }
            is ActivityDetailUiEvent.SaveTo -> runFileAction(FileMessage.SAVED) {
                save(activityId, event.format, event.destinationUri)
            }
            ActivityDetailUiEvent.DeleteAsked -> viewModelScope.launch {
                updateState { copy(loss = null) }
                // A damaged database must not stand in the way of the question.
                val loss = runCatchingCancellable { lostWith(activityId) }.getOrDefault(RideLoss())
                updateState { copy(loss = loss) }
            }
            ActivityDetailUiEvent.SavedJustNow -> awaitRewards()
            ActivityDetailUiEvent.Delete -> unlessWorking {
                delete(activityId)
                sendEffect(ActivityDetailEffect.Deleted)
            }
            ActivityDetailUiEvent.MessageShown -> updateState { copy(message = null) }
            ActivityDetailUiEvent.RecalculateClimb -> recalculate()
            ActivityDetailUiEvent.ContinueRide -> continueRide()
            ActivityDetailUiEvent.UploadToStrava -> unlessWorking { strava.queueUpload(activityId) }
            ActivityDetailUiEvent.DismissHeartRateTip -> viewModelScope.launch { dismissTip(GuideTip.HEART_RATE_ZONES) }
            ActivityDetailUiEvent.SaveAsRoute -> runFileAction(FileMessage.ROUTE_SAVED, FileMessage.ROUTE_FAILED) {
                if (saveAsRoute(activityId) != null) Outcome.Success(Unit) else Outcome.Failure(Unit)
            }
        }
    }

    /** Once: the page comes back after what it opened. */
    private fun awaitRewards() {
        if (rewardsJob != null) return
        rewardsJob = viewModelScope.launch {
            val isRewarded = runCatchingCancellable { !getRewards(activityId).isEmpty }.getOrDefault(false)
            if (isRewarded) sendEffect(ActivityDetailEffect.Rewarded)
        }
    }

    /** A ride being opened again must not be deleted or sent half done (T37.3). */
    private fun unlessWorking(action: suspend () -> Unit) {
        if (!uiState.value.isWorking) viewModelScope.launch { action() }
    }

    private fun continueRide() = unlessWorking {
        updateState { copy(isWorking = true) }
        when (continueSaved(activityId)) {
            // The page closes: it stays working, so nothing else happens to the ride from here.
            ContinueRideResult.CONTINUED -> sendEffect(ActivityDetailEffect.Continued)
            ContinueRideResult.FAILED -> sendEffect(ActivityDetailEffect.ContinueFailed)
            ContinueRideResult.NOT_ALLOWED -> showContinueRefused(FileMessage.CONTINUE_NOT_ALLOWED)
            ContinueRideResult.NO_LOCATION -> showContinueRefused(FileMessage.CONTINUE_NO_LOCATION)
        }
    }

    private fun showContinueRefused(message: FileMessage) = updateState { copy(isWorking = false, message = message) }

    private fun loadComparable() {
        comparableJob?.cancel()
        comparableJob = viewModelScope.launch {
            val comparable = withContext(dispatchers.default) { getComparable(activityId) }
            updateState { copy(comparable = comparable) }
        }
    }

    private fun recalculate() {
        if (uiState.value.isClimbCalculating) return
        updateState { copy(isClimbCalculating = true) }
        viewModelScope.launch {
            val result = recalculateClimb(activityId)
            updateState { copy(isClimbCalculating = false, climbResult = result) }
        }
    }

    private suspend fun loadDetails(unitSystem: UnitSystem, totals: RideTotals) {
        val laps = getLaps(activityId).toImmutableList()
        // Downsampling, section numbers and conversion are CPU work: off the main thread (02-DESIGN §6).
        // The ride's own totals (moving average, max) feed the sections, so both show the same numbers.
        val (analysis, sections, route) = withContext(dispatchers.default) {
            val analysis = loadAnalysis(activityId, totals, unitSystem.distanceUnitM)
            Triple(analysis, analysis.toSections(unitSystem), analysis.points.toRoute())
        }
        val gaps = analysis.points.routeGaps().toImmutableList()
        val zones = analysis.heartRateZones?.let {
            DetailHeartRateZones(it.hrMaxBpm, it.source == HrMaxSource.AGE, it.zones.toImmutableList(), it.totalSeconds)
        }
        val power = analysis.powerZones?.let {
            DetailPowerZones(it.ftp, it.isEstimatedPower, it.zones.toImmutableList(), it.totalSeconds)
        }
        updateState {
            copy(
                laps = laps,
                sections = sections,
                route = route,
                routeGaps = gaps,
                heartRateZones = zones,
                powerZones = power,
                speedSplits = analysis.speedSplits?.let { splits ->
                    val speeds = splits.speedsMps.map { it?.times(unitSystem.speedFactor) }
                    DetailSpeedSplits(splits.step, speeds.toImmutableList(), splits.fastest)
                },
                cadence = analysis.cadence.toImmutableList(),
                isAnalysisLoaded = true,
            )
        }
    }

    private fun runFileAction(
        successMessage: FileMessage?,
        failureMessage: FileMessage = FileMessage.EXPORT_FAILED,
        action: suspend () -> Outcome<*, *>,
    ) {
        updateState { copy(isWorking = true) }
        viewModelScope.launch {
            val message = when (action()) {
                is Outcome.Success -> successMessage
                is Outcome.Failure -> failureMessage
            }
            updateState { copy(isWorking = false, message = message) }
        }
    }
}

/** A number of a section, in display units (times stay in seconds). */
@Immutable
data class SectionStat(val kind: AnalysisStatKind, val value: Double)

/** A section of the detail page (T11.2): its chart and its numbers, in display units. */
@Immutable
data class DetailSection(
    val kind: AnalysisSectionKind,
    val values: ImmutableList<ChartValue>,
    val stats: ImmutableList<SectionStat> = persistentListOf(),
)

private val UnitSystem.distanceUnitM: Double
    get() = if (this == UnitSystem.METRIC) Units.METERS_PER_KM else Units.METERS_PER_MILE

private val UnitSystem.speedFactor: Double
    get() = if (this == UnitSystem.METRIC) Units.KMH_PER_MPS else Units.MPH_PER_MPS

/** Converts the analysis to display units: km or mi along, km/h or mph, m or ft. */
internal fun ActivityAnalysis.toSections(unitSystem: UnitSystem): ImmutableList<DetailSection> {
    val isMetric = unitSystem == UnitSystem.METRIC
    val altitudeFactor = if (isMetric) 1.0 else 1.0 / Units.METERS_PER_FOOT
    return sections.map { section ->
        val factor = when (section.kind) {
            AnalysisSectionKind.SPEED -> unitSystem.speedFactor
            AnalysisSectionKind.ELEVATION -> altitudeFactor
            AnalysisSectionKind.HEART_RATE, AnalysisSectionKind.POWER, AnalysisSectionKind.CADENCE -> 1.0
        }
        DetailSection(
            kind = section.kind,
            values = points.map { point ->
                ChartValue(point.distanceM / unitSystem.distanceUnitM, section.kind.valueOf(point)?.times(factor))
            }.toImmutableList(),
            stats = section.stats.map {
                SectionStat(it.kind, if (it.kind.isDuration) it.value else it.value * factor)
            }.toImmutableList(),
        )
    }.toImmutableList()
}

/** Points with a GPS fix, for the route sketch. */
internal fun List<ChartPoint>.toRoute(): ImmutableList<MapPoint> = mapNotNull { point ->
    val lat = point.latDeg
    val lon = point.lonDeg
    if (lat != null && lon != null) MapPoint(lat, lon) else null
}.toImmutableList()

/** Keeps the network watch across quick configuration changes only (CO-07). */
private const val MAP_STOP_TIMEOUT_MS = 5_000L
