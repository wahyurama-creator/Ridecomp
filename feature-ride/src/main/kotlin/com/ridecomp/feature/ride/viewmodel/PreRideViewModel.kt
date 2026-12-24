package com.ridecomp.feature.ride.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.recording.BatteryStatus
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherOutlook
import com.ridecomp.core.model.ActivityProfile
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.ComponentWear
import com.ridecomp.core.model.PlanSession
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.ScreenMode
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.BikeChoice
import com.ridecomp.core.usecase.GetGhostCandidatesUseCase
import com.ridecomp.core.usecase.GetWeatherUseCase
import com.ridecomp.core.usecase.GpsStatus
import com.ridecomp.core.usecase.ObserveActivePlanUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveComponentWearUseCase
import com.ridecomp.core.usecase.ObserveGpsStatusUseCase
import com.ridecomp.core.usecase.ObserveHasProfileUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveRouteUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.ObserveWorkoutsUseCase
import com.ridecomp.core.usecase.ProfileChoice
import com.ridecomp.core.usecase.ReadBatteryUseCase
import com.ridecomp.core.usecase.SaveRideSettingsUseCase
import com.ridecomp.core.usecase.SelectBikeUseCase
import com.ridecomp.core.usecase.StartRideUseCase
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.WorkoutSummary
import com.ridecomp.feature.ride.model.GhostChoice
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Battery and the bike picker of the pre-ride check; GPS status is a separate lifecycle-bound flow. */
@Immutable
data class PreRideUiState(
    val battery: BatteryStatus?,
    /** Saved bikes (D-89); the picked one decides the activity profile. */
    val bikes: ImmutableList<Bike> = persistentListOf(),
    val bike: Bike? = null,
    /** Parts of the picked bike that reached their limit (T7.3). */
    val dueComponents: ImmutableList<ComponentWear> = persistentListOf(),
    val profiles: ImmutableList<ActivityProfile> = persistentListOf(),
    /** The activity profile of the picked bike. */
    val selected: ActivityProfile? = null,
    /** Route to follow (T3.6), chosen from the route detail; null for a free ride. */
    val route: Route? = null,
    /** Saved sensors for the check list (13-UI-SCREENS #5); they connect when the ride starts. */
    val sensors: ImmutableList<SavedSensor> = persistentListOf(),
    val settings: RideSettings = RideSettings(),
    /** Today's session of the followed plan (T7.4b); null = none or a rest day. */
    val session: PlanSession? = null,
    /** Measure this ride against [session]; on by default. */
    val isSessionOn: Boolean = true,
    /** Onboarding's profile step was skipped: offer to fill it in (T10.12). */
    val isProfileMissing: Boolean = false,
    /** Workout that leads the ride (T23.3b); it replaces [session] as the target (D-211). */
    val workout: WorkoutSummary? = null,
    /** Earlier rides on [route] to race (T29.1b). */
    val ghost: GhostChoice = GhostChoice(),
) {
    /** Racing needs a position: an indoor bike has no ghost. */
    val canRaceGhost: Boolean get() = route != null && selected?.isGpsEnabled != false

    /** Screen mode used by the ride: the profile's own choice wins over the general setting (D-32). */
    val screenMode: ScreenMode get() = selected?.screenMode ?: settings.screenMode

    /** The profile sets the screen mode itself: change it in the profile, not here. */
    val isScreenModeFromProfile: Boolean get() = selected?.screenMode != null
}

sealed interface PreRideUiEvent {
    data class SelectBike(val id: Long) : PreRideUiEvent

    /** Ride without the route. */
    data object ClearRoute : PreRideUiEvent

    /** General screen mode setting (13-UI-SCREENS #5). */
    data class SelectScreenMode(val mode: ScreenMode) : PreRideUiEvent

    data class SessionOn(val isOn: Boolean) : PreRideUiEvent

    data class SelectWorkout(val id: Long) : PreRideUiEvent

    /** Ride without the workout. */
    data object ClearWorkout : PreRideUiEvent

    data class GhostOn(val isOn: Boolean) : PreRideUiEvent

    data class SelectGhost(val activityId: Long) : PreRideUiEvent

    data object Start : PreRideUiEvent
}

/** What the check opens with: a route to follow and a workout to ride, or null. */
data class PreRideArgs(val routeId: Long? = null, val workoutId: Long? = null)

sealed interface PreRideEffect {
    data object OpenRide : PreRideEffect
}

/** Use cases of the pre-ride check, grouped to keep the constructor short. */
data class PreRideUseCases(
    val observeGps: ObserveGpsStatusUseCase,
    val readBattery: ReadBatteryUseCase,
    val bikes: PreRideBikeUseCases,
    val observeRoute: ObserveRouteUseCase,
    val startRide: StartRideUseCase,
    val options: PreRideOptionUseCases,
    val workouts: PreRideWorkoutUseCases,
    val getGhosts: GetGhostCandidatesUseCase,
)

/** The chosen workout (T23.3b). */
data class PreRideWorkoutUseCases(val observe: ObserveWorkoutsUseCase, val summarize: SummarizeWorkoutUseCase)

/** The bike picker: saved bikes and their activity profiles (D-89). */
data class PreRideBikeUseCases(
    val observeBikes: ObserveBikeChoiceUseCase,
    val selectBike: SelectBikeUseCase,
    val observeProfiles: ObserveProfileChoiceUseCase,
    val observeWear: ObserveComponentWearUseCase,
)

/** Sensors and the screen mode setting shown on the pre-ride check. */
data class PreRideOptionUseCases(
    val observeSensors: ObserveSavedSensorsUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
    val saveSettings: SaveRideSettingsUseCase,
    val observeActivePlan: ObserveActivePlanUseCase,
    val observeHasProfile: ObserveHasProfileUseCase,
    val getWeather: GetWeatherUseCase,
)

/** The picked bike with its activity profile. */
private data class RideChoice(val bikes: BikeChoice, val profiles: ProfileChoice) {
    /** A bike whose custom profile was deleted rides with the default profile. */
    val profile: ActivityProfile?
        get() = profiles.profiles.firstOrNull { it.id == bikes.selected?.profileId } ?: profiles.selected
}

/**
 * Pre-ride check (02-DESIGN §3.3) with the bike picker (D-89); the bike's type is its activity profile
 * (12-FEATURE-SPECS §4). GPS warms up only while the screen is visible and only for profiles that use GPS:
 * [gpsStatus] is shared with `WhileSubscribed`, so leaving the screen or picking an indoor bike stops
 * location updates (BAT-01, CO-07).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PreRideViewModel(
    args: PreRideArgs,
    private val useCases: PreRideUseCases,
    private val savedState: SavedStateHandle,
    private val dispatchers: DispatcherProvider,
) : UdfViewModel<PreRideUiState, PreRideUiEvent, PreRideEffect>(PreRideUiState(useCases.readBattery())) {
    private val choice = combine(useCases.bikes.observeBikes(), useCases.bikes.observeProfiles(), ::RideChoice)

    /** Where the ride starts: the first good fix, or a later one far from it. */
    private val startArea = MutableStateFlow<WeatherArea?>(null)

    val gpsStatus: StateFlow<GpsStatus> = choice
        .map { it.profile?.isGpsEnabled != false }
        .distinctUntilChanged()
        .flatMapLatest { isGpsUsed -> if (isGpsUsed) useCases.observeGps() else flowOf(GpsStatus.NotUsed) }
        .onEach { gps ->
            val area = (gps as? GpsStatus.Ready)?.area
            if (area != null) startArea.update { known -> known?.takeIf(area::isNear) ?: area }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GpsStatus.Searching())

    /**
     * The next hours (T26.1), null while unknown or switched off. Runs only while the screen is visible, and listens
     * to the area, not to [gpsStatus]: that would keep the GPS on. A fresh forecast is not asked for again, so
     * most rounds only move the outlook along with the clock.
     */
    val weather: StateFlow<WeatherOutlook?> = useCases.options.observeSettings()
        .map { it.isWeatherEnabled }
        .distinctUntilChanged()
        .flatMapLatest { isOn -> if (isOn) startArea.filterNotNull() else flowOf(null) }
        .transformLatest { area ->
            emit(null)
            while (area != null) {
                val outlook = useCases.options.getWeather(area)
                emit(outlook)
                val isMissing = outlook == WeatherOutlook.Unavailable
                delay(if (isMissing) WeatherConfig.RETRY_MS else WeatherConfig.OUTLOOK_REFRESH_MS)
            }
        }
        // Not replayed after a longer absence: an old outlook must not pass for the present one.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0), null)

    /** Saved, also as "none": a check restored after its process was killed keeps the rider's choice. */
    val workoutId: StateFlow<Long?> = savedState.getStateFlow(KEY_WORKOUT, args.workoutId)

    /** Saved like [workoutId]. */
    private val routeId = savedState.getStateFlow(KEY_ROUTE, args.routeId)

    /** Ride to race, null = the fastest; saved like [workoutId]. */
    private val ghostId = savedState.getStateFlow<Long?>(KEY_GHOST, null)
    private val isGhostOn = savedState.getStateFlow(KEY_GHOST_ON, true)

    init {
        viewModelScope.launch { ghostChoice().collect { updateState { copy(ghost = it) } } }
        viewModelScope.launch {
            choice.collect { choice ->
                updateState {
                    copy(
                        bikes = choice.bikes.bikes.toImmutableList(),
                        bike = choice.bikes.selected,
                        profiles = choice.profiles.profiles.toImmutableList(),
                        selected = choice.profile,
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(choice, useCases.bikes.observeWear.due()) { current, due ->
                due.filter { it.component.bikeId == current.bikes.selected?.id }
            }.collect { due -> updateState { copy(dueComponents = due.toImmutableList()) } }
        }
        viewModelScope.launch {
            useCases.options.observeActivePlan().collect { plan ->
                updateState { copy(session = plan?.today?.session) }
            }
        }
        viewModelScope.launch {
            useCases.options.observeSensors().collect { updateState { copy(sensors = it.toImmutableList()) } }
        }
        viewModelScope.launch {
            useCases.options.observeSettings().collect { updateState { copy(settings = it) } }
        }
        viewModelScope.launch {
            useCases.options.observeHasProfile().collect { has -> updateState { copy(isProfileMissing = !has) } }
        }
        viewModelScope.launch {
            // Follows the list: an edited workout shows its new steps, a deleted one is gone
            // (its id may stay in [workoutId]: the ride then starts without it).
            combine(useCases.workouts.observe(), workoutId) { workouts, id -> workouts.firstOrNull { it.id == id } }
                .collect { updateState { copy(workout = it?.let(useCases.workouts.summarize::invoke)) } }
        }
        viewModelScope.launch {
            routeId.flatMapLatest { id -> id?.let(useCases.observeRoute::invoke) ?: flowOf(null) }
                .collect { updateState { copy(route = it) } }
        }
    }

    /** The rides are looked up again for another route; measuring them is CPU work. */
    private fun ghostChoice(): Flow<GhostChoice> {
        val candidates = routeId.transformLatest { id ->
            emit(persistentListOf())
            if (id != null) emit(withContext(dispatchers.default) { useCases.getGhosts(id).toImmutableList() })
        }
        return combine(candidates, ghostId, isGhostOn) { rides, id, isOn ->
            GhostChoice(rides, rides.firstOrNull { it.activity.id == id } ?: rides.firstOrNull(), isOn)
        }
    }

    override fun onEvent(event: PreRideUiEvent) {
        when (event) {
            is PreRideUiEvent.SelectBike -> viewModelScope.launch { useCases.bikes.selectBike(event.id) }
            PreRideUiEvent.ClearRoute -> savedState[KEY_ROUTE] = null
            is PreRideUiEvent.SelectScreenMode -> viewModelScope.launch {
                useCases.options.saveSettings(currentState.settings.copy(screenMode = event.mode))
            }
            is PreRideUiEvent.SessionOn -> updateState { copy(isSessionOn = event.isOn) }
            is PreRideUiEvent.SelectWorkout -> savedState[KEY_WORKOUT] = event.id
            PreRideUiEvent.ClearWorkout -> savedState[KEY_WORKOUT] = null
            is PreRideUiEvent.GhostOn -> savedState[KEY_GHOST_ON] = event.isOn
            is PreRideUiEvent.SelectGhost -> savedState[KEY_GHOST] = event.activityId
            PreRideUiEvent.Start -> start(currentState)
        }
    }

    private fun start(state: PreRideUiState) {
        useCases.startRide(
            state.selected?.id,
            // The rider's choices, not what the state has read so far: the service looks up the rest, also whether
            // there is a session today.
            routeId.value,
            withSession = state.isSessionOn && state.workout == null,
            workoutId = workoutId.value,
            // Only a ghost the rider has seen on this screen.
            ghostActivityId = state.ghost.chosen?.activity?.id?.takeIf { state.canRaceGhost && state.ghost.isOn },
        )
        sendEffect(PreRideEffect.OpenRide)
    }

    private companion object {
        /** Keeps GPS across quick configuration changes only (CO-07). */
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_WORKOUT = "chosenWorkoutId"
        const val KEY_ROUTE = "chosenRouteId"
        const val KEY_GHOST = "chosenGhostId"
        const val KEY_GHOST_ON = "isGhostOn"
    }
}
