package com.ridecomp.feature.training.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.BuiltInWorkouts
import com.ridecomp.core.usecase.ObserveProfileUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveWorkoutsUseCase
import com.ridecomp.core.usecase.PrepareWorkoutUseCase
import com.ridecomp.core.usecase.SuggestWorkoutUseCase
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.WorkoutSuggestion
import com.ridecomp.core.usecase.WorkoutSummary
import com.ridecomp.core.util.fold
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** What the zones of a target are relative to; null = not filled in the profile. */
@Immutable
data class ZoneReference(val hrMaxBpm: Int? = null, val ftpW: Int? = null) {
    companion object {
        fun of(profile: RiderProfile) = ZoneReference(profile.hrMaxBpm, profile.ftpW)
    }
}

@Immutable
data class WorkoutTemplate(val template: BuiltInWorkout, val summary: WorkoutSummary)

@Immutable
data class WorkoutsUiState(
    val workouts: ImmutableList<WorkoutSummary> = persistentListOf(),
    val templates: ImmutableList<WorkoutTemplate> = persistentListOf(),
    /** Set on an interval day of the daily coach (D-193). */
    val suggestion: WorkoutSuggestion? = null,
    val zones: ZoneReference = ZoneReference(),
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val isLoaded: Boolean = false,
)

sealed interface WorkoutsUiEvent {
    /** The screen is shown (again): the coach's day may have changed since. */
    data object Refresh : WorkoutsUiEvent

    /** Ride the template, saved under [name] in the rider's own workouts (T23.3b). */
    data class RideTemplate(val template: BuiltInWorkout, val name: String) : WorkoutsUiEvent
}

sealed interface WorkoutsEffect {
    data class Ride(val workoutId: Long) : WorkoutsEffect
}

/** Workout list (T23.2b, mockup 8.1): the coach's suggestion, the rider's own workouts and the templates. */
class WorkoutsViewModel(
    observeWorkouts: ObserveWorkoutsUseCase,
    observeProfile: ObserveProfileUseCase,
    observeSettings: ObserveRideSettingsUseCase,
    private val suggestWorkout: SuggestWorkoutUseCase,
    summarize: SummarizeWorkoutUseCase,
    private val prepare: PrepareWorkoutUseCase,
) : UdfViewModel<WorkoutsUiState, WorkoutsUiEvent, WorkoutsEffect>(WorkoutsUiState()) {
    /** From the tap until the screen is shown again: a double tap must not start twice. */
    private var isStarting = false

    init {
        viewModelScope.launch {
            combine(observeWorkouts(), observeProfile(), observeSettings()) { workouts, profile, settings ->
                val templates = BuiltInWorkout.entries.map {
                    WorkoutTemplate(it, summarize(BuiltInWorkouts.workout(it, profile.hrMaxBpm, profile.ftpW)))
                }
                Triple(workouts.map { summarize(it) }, templates, ZoneReference.of(profile) to settings.unitSystem)
            }.collect { (workouts, templates, shown) ->
                updateState {
                    copy(
                        workouts = workouts.toImmutableList(),
                        templates = templates.toImmutableList(),
                        zones = shown.first,
                        unitSystem = shown.second,
                        isLoaded = true,
                    )
                }
            }
        }
    }

    override fun onEvent(event: WorkoutsUiEvent) = when (event) {
        WorkoutsUiEvent.Refresh -> {
            isStarting = false
            loadSuggestion()
        }
        is WorkoutsUiEvent.RideTemplate -> rideTemplate(event)
    }

    private fun rideTemplate(event: WorkoutsUiEvent.RideTemplate) {
        if (isStarting) return
        isStarting = true
        viewModelScope.launch {
            val zones = currentState.zones
            val workout = BuiltInWorkouts.workout(event.template, zones.hrMaxBpm, zones.ftpW).copy(name = event.name)
            prepare(workout).fold(
                onSuccess = { sendEffect(WorkoutsEffect.Ride(it)) },
                onFailure = { isStarting = false },
            )
        }
    }

    private fun loadSuggestion() {
        viewModelScope.launch {
            val suggestion = suggestWorkout()
            updateState { copy(suggestion = suggestion) }
        }
    }
}
