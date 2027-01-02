package com.ridecomp.feature.ride.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.recording.BatteryStatus
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.update.AppRelease
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.source.Clock
import com.ridecomp.core.usecase.BackupReminder
import com.ridecomp.core.usecase.CheckCitiesUseCase
import com.ridecomp.core.usecase.CheckEventsUseCase
import com.ridecomp.core.usecase.CheckForUpdateUseCase
import com.ridecomp.core.usecase.CheckGpsAvailabilityUseCase
import com.ridecomp.core.usecase.CloseEventNudgeUseCase
import com.ridecomp.core.usecase.CloseStreakNudgeUseCase
import com.ridecomp.core.usecase.DismissMapRegionOfferUseCase
import com.ridecomp.core.usecase.DismissUpdateUseCase
import com.ridecomp.core.usecase.GenerateDailyPlanUseCase
import com.ridecomp.core.usecase.GetRecoverableRideUseCase
import com.ridecomp.core.usecase.GetTrainingDashboardUseCase
import com.ridecomp.core.usecase.GpsAvailability
import com.ridecomp.core.usecase.HandleRecoveredRideUseCase
import com.ridecomp.core.usecase.LoadRoutePreviewUseCase
import com.ridecomp.core.usecase.MapRegionOffer
import com.ridecomp.core.usecase.ObserveAvailableUpdateUseCase
import com.ridecomp.core.usecase.ObserveBackupReminderUseCase
import com.ridecomp.core.usecase.ObserveHistoryPageUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveMapRegionOfferUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveRideNudgesUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.ObserveTrainingGoalUseCase
import com.ridecomp.core.usecase.ReadBatteryUseCase
import com.ridecomp.core.usecase.RecoveryChoice
import com.ridecomp.core.usecase.RideNudges
import com.ridecomp.core.usecase.SetEventsOnUseCase
import com.ridecomp.core.usecase.SnoozeBackupReminderUseCase
import com.ridecomp.core.usecase.TrainingDashboard
import com.ridecomp.core.usecase.isRideInProgress
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What Home asks for, the most urgent first; one at a time, so START RIDE stays on the screen (T36.1). */
enum class HomeNotice { RECOVERY, BACKUP, UPDATE, MAP, STREAK, EVENT }

@Immutable
data class HomeUiState(
    /** A ride interrupted by a crash/kill, offered for resume/save/discard (T1.6). */
    val recoverable: Activity? = null,
    /** Its line, as [lastRidePoints]. */
    val recoverablePoints: ImmutableList<MapPoint>? = null,
    val lastRide: Activity? = null,
    /** The last ride's line; null while it loads, empty without GPS. */
    val lastRidePoints: ImmutableList<MapPoint>? = null,
    val nowMs: Long = 0,
    val isRideInProgress: Boolean = false,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** "Last backup N days ago" card (12-FEATURE-SPECS §12.4); null when not due. */
    val backupReminder: BackupReminder? = null,
    /** Phone battery for the header (13-UI-SCREENS #3). */
    val battery: BatteryStatus? = null,
    /** Saved sensors for the status tiles: last known battery, never a live connection. */
    val sensors: ImmutableList<SavedSensor> = persistentListOf(),
    /** GPS permission and switch only; GPS itself stays off until a ride starts (BAT-01). */
    val gps: GpsAvailability = GpsAvailability.READY,
    /** The active profile's training objective (Fase 16 §2); null = not chosen yet. */
    val trainingGoal: TrainingGoal? = null,
    /** Today's/tomorrow's recommendation (T16.7, Fase 16 §4); null without a goal or plan yet. */
    val trainingDashboard: TrainingDashboard? = null,
    /** A newer RideComp release to download (T10.9); null = none or put off. */
    val update: AppRelease? = null,
    val installedVersion: String = "",
    /** "Download your region's map" (T11.12): the region of the last ride when not installed. */
    val mapOffer: MapRegionOffer? = null,
    /** The streak at the weekend and the event of now (T39.6a). */
    val nudges: RideNudges = RideNudges(),
) {
    val notice: HomeNotice?
        get() = when {
            recoverable != null -> HomeNotice.RECOVERY
            backupReminder != null -> HomeNotice.BACKUP
            update != null -> HomeNotice.UPDATE
            mapOffer != null -> HomeNotice.MAP
            nudges.streak != null -> HomeNotice.STREAK
            nudges.event != null -> HomeNotice.EVENT
            else -> null
        }

    /** An unsaved ride can only be discarded then. */
    val isLocationMissing: Boolean get() = gps == GpsAvailability.NO_PERMISSION
}

sealed interface HomeUiEvent {
    data object StartRide : HomeUiEvent

    data object OpenRide : HomeUiEvent

    data class Recover(val choice: RecoveryChoice) : HomeUiEvent

    data object OpenBackup : HomeUiEvent

    /** Hides the backup card for 7 days. */
    data object SnoozeBackupReminder : HomeUiEvent

    /** Screen resumed: re-read battery and GPS availability. */
    data object Refresh : HomeUiEvent

    /** "Unduh": open the release page in the browser. */
    data object OpenUpdate : HomeUiEvent

    /** "Nanti": hide this version's card. */
    data object DismissUpdate : HomeUiEvent

    /** "Nanti": not offered again for this region and map version. */
    data object DismissMap : HomeUiEvent
}

/** On the streak and event cards (T39.6a). */
sealed interface HomeNudgeUiEvent : HomeUiEvent {
    /** Not shown again before the next week. */
    data object CloseStreak : HomeNudgeUiEvent

    /** Not shown again for this event. */
    data object CloseEvent : HomeNudgeUiEvent

    /** Every event; on again in Settings → App updates. */
    data object TurnEventsOff : HomeNudgeUiEvent
}

sealed interface HomeEffect {
    data object OpenPreRide : HomeEffect

    data object OpenRide : HomeEffect

    data object OpenBackup : HomeEffect

    /** A release page of the project (validated when read, D-103). */
    data class OpenUrl(val url: String) : HomeEffect
}

/** Use cases of the home screen, grouped to keep the constructor short. */
data class HomeUseCases(
    val getRecoverable: GetRecoverableRideUseCase,
    val handleRecovered: HandleRecoveredRideUseCase,
    val lastRide: HomeLastRideUseCases,
    val observeLive: ObserveLiveRideUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
    val observeBackupReminder: ObserveBackupReminderUseCase,
    val snoozeBackupReminder: SnoozeBackupReminderUseCase,
    val device: HomeDeviceUseCases,
    val training: HomeTrainingUseCases,
    val updates: HomeUpdateUseCases,
    val maps: HomeMapUseCases,
    val nudges: HomeNudgeUseCases,
)

/** The last ride and its line. */
data class HomeLastRideUseCases(val observeHistory: ObserveHistoryPageUseCase, val loadPreview: LoadRoutePreviewUseCase)

/** Today's training recommendation on Home (T16.7, Fase 16 §4). */
data class HomeTrainingUseCases(
    val observeProfileChoice: ObserveProfileChoiceUseCase,
    val observeGoal: ObserveTrainingGoalUseCase,
    val getDashboard: GetTrainingDashboardUseCase,
    val generateDailyPlan: GenerateDailyPlanUseCase,
)

/** The region map offer (T11.12). */
data class HomeMapUseCases(val observeOffer: ObserveMapRegionOfferUseCase, val dismiss: DismissMapRegionOfferUseCase)

/** The streak at the weekend and the seasonal events (T39.6a). */
data class HomeNudgeUseCases(
    val observe: ObserveRideNudgesUseCase,
    val closeStreak: CloseStreakNudgeUseCase,
    val closeEvent: CloseEventNudgeUseCase,
    val checkEvents: CheckEventsUseCase,
    val checkCities: CheckCitiesUseCase,
    val setEventsOn: SetEventsOnUseCase,
)

/** The in-app update check (T10.9). */
data class HomeUpdateUseCases(
    val check: CheckForUpdateUseCase,
    val observe: ObserveAvailableUpdateUseCase,
    val dismiss: DismissUpdateUseCase,
)

/** Phone and sensor status shown on the home tiles (13-UI-SCREENS #3). */
data class HomeDeviceUseCases(
    val readBattery: ReadBatteryUseCase,
    val observeSensors: ObserveSavedSensorsUseCase,
    val checkGps: CheckGpsAvailabilityUseCase,
)

class HomeViewModel(private val useCases: HomeUseCases, private val clock: Clock) :
    UdfViewModel<HomeUiState, HomeUiEvent, HomeEffect>(HomeUiState()) {
    /** Bumped when what depends on today may have changed: a ride saved or deleted, the app opened again. */
    private val refreshes = MutableStateFlow(0)

    init {
        refreshDevice()
        viewModelScope.launch {
            useCases.training.observeProfileChoice().collectLatest { choice ->
                val profileId = choice.selected?.id
                updateState { copy(trainingGoal = null, trainingDashboard = null) }
                if (profileId == null) return@collectLatest
                useCases.training.observeGoal(profileId).combine(refreshes) { goal, _ ->
                    goal
                }.collectLatest { goal ->
                    updateState { copy(trainingGoal = goal) }
                    val dashboard = if (goal != null) dashboard(profileId) else null
                    updateState { copy(trainingDashboard = dashboard) }
                }
            }
        }
        // Opening the app checks for a new release at most once a day, when the rider allows it (D-103).
        viewModelScope.launch { useCases.updates.check() }
        updateState { copy(installedVersion = useCases.updates.observe.installedVersion) }
        viewModelScope.launch { useCases.updates.observe().collect { updateState { copy(update = it) } } }
        viewModelScope.launch { useCases.maps.observeOffer().collect { updateState { copy(mapOffer = it) } } }
        observeNudges()
        viewModelScope.launch {
            useCases.observeBackupReminder().collect { updateState { copy(backupReminder = it) } }
        }
        viewModelScope.launch {
            useCases.device.observeSensors().collect { updateState { copy(sensors = it.toImmutableList()) } }
        }
        loadLine({ lastRide }) { copy(lastRidePoints = it) }
        loadLine({ recoverable }) { copy(recoverablePoints = it) }
        viewModelScope.launch {
            val history = useCases.lastRide.observeHistory(page = 0, pageSize = 1)
            combine(useCases.observeLive(), history, useCases.observeSettings()) { live, last, settings ->
                Triple(live.isRideInProgress(), last.firstOrNull(), settings.unitSystem)
            }.collect { (inProgress, last, units) ->
                // The service's own ride is "recording" in the database too: never offer it for recovery.
                if (last != currentState.lastRide) refreshes.update { it + 1 }
                val recoverable = if (inProgress) null else useCases.getRecoverable()
                updateState {
                    copy(recoverable = recoverable, lastRide = last, isRideInProgress = inProgress, unitSystem = units)
                }
            }
        }
    }

    /** Again on every refresh, as the day may be another one. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeNudges() {
        viewModelScope.launch {
            refreshes.flatMapLatest { useCases.nudges.observe() }.collect { updateState { copy(nudges = it) } }
        }
    }

    /** Keeps the line of [ride] in the state: null while it loads. */
    private fun loadLine(
        ride: HomeUiState.() -> Activity?,
        show: HomeUiState.(ImmutableList<MapPoint>?) -> HomeUiState,
    ) {
        viewModelScope.launch {
            uiState.map { it.ride()?.id }.distinctUntilChanged().collectLatest { id ->
                updateState { show(null) }
                if (id == null) return@collectLatest
                val points = useCases.lastRide.loadPreview(id).map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList()
                updateState { show(points) }
            }
        }
    }

    /** Another bike type, or days without a ride: today has no plan yet. */
    private suspend fun dashboard(profileId: Long): TrainingDashboard {
        val found = useCases.training.getDashboard(profileId)
        if (found.todayPlan != null) return found
        useCases.training.generateDailyPlan()
        return useCases.training.getDashboard(profileId)
    }

    override fun onEvent(event: HomeUiEvent) {
        when (event) {
            HomeUiEvent.StartRide -> sendEffect(HomeEffect.OpenPreRide)
            HomeUiEvent.OpenRide -> sendEffect(HomeEffect.OpenRide)
            is HomeUiEvent.Recover -> recover(event.choice)
            HomeUiEvent.OpenBackup -> sendEffect(HomeEffect.OpenBackup)
            HomeUiEvent.SnoozeBackupReminder -> viewModelScope.launch { useCases.snoozeBackupReminder() }
            HomeUiEvent.Refresh -> {
                refreshDevice()
                refreshes.update { it + 1 }
                // One after the other, so that the phone goes online once.
                viewModelScope.launch {
                    useCases.nudges.checkEvents()
                    useCases.nudges.checkCities()
                }
            }
            HomeUiEvent.OpenUpdate -> currentState.update?.let { sendEffect(HomeEffect.OpenUrl(it.pageUrl)) }
            HomeUiEvent.DismissUpdate -> currentState.update?.let { release ->
                viewModelScope.launch { useCases.updates.dismiss(release.version) }
            }
            HomeUiEvent.DismissMap -> currentState.mapOffer?.let { offer ->
                viewModelScope.launch { useCases.maps.dismiss(offer) }
            }
            is HomeNudgeUiEvent -> viewModelScope.launch { onNudge(event) }
        }
    }

    private suspend fun onNudge(event: HomeNudgeUiEvent) {
        val nudges = currentState.nudges
        when (event) {
            HomeNudgeUiEvent.CloseStreak -> nudges.streak?.let { useCases.nudges.closeStreak(it) }
            HomeNudgeUiEvent.CloseEvent -> nudges.event?.let { useCases.nudges.closeEvent(it.progress.event.id) }
            HomeNudgeUiEvent.TurnEventsOff -> useCases.nudges.setEventsOn(false)
        }
    }

    /** Battery, GPS permission/switch and the day can change while away (settings, charging): re-read on resume. */
    private fun refreshDevice() {
        updateState {
            copy(battery = useCases.device.readBattery(), gps = useCases.device.checkGps(), nowMs = clock.nowMs())
        }
    }

    private fun recover(choice: RecoveryChoice) {
        val ride = currentState.recoverable ?: return
        // The recording service, which also saves, crashes without it (T37.3).
        if (choice != RecoveryChoice.DISCARD && currentState.isLocationMissing) return
        updateState { copy(recoverable = null) }
        viewModelScope.launch {
            useCases.handleRecovered(ride.id, choice)
            if (choice == RecoveryChoice.RESUME) sendEffect(HomeEffect.OpenRide)
        }
    }
}
