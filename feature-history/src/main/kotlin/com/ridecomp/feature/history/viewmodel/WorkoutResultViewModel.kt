package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.LoadWorkoutResultUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.WorkoutResult
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class WorkoutResultUiState(
    val activity: Activity? = null,
    val result: WorkoutResult? = null,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val isLoaded: Boolean = false,
)

/** The workout of a finished ride against its plan (T23.4, mockup 8.5). */
class WorkoutResultViewModel(
    activityId: Long,
    observeActivity: ObserveActivityUseCase,
    loadResult: LoadWorkoutResultUseCase,
    observeSettings: ObserveRideSettingsUseCase,
    dispatchers: DispatcherProvider,
) : UdfViewModel<WorkoutResultUiState, Unit, NoEffect>(WorkoutResultUiState()) {
    init {
        viewModelScope.launch {
            val activity = observeActivity(activityId).first()
            val unitSystem = observeSettings().first().unitSystem
            val result = withContext(dispatchers.default) { loadResult(activityId) }
            updateState { WorkoutResultUiState(activity, result, unitSystem, isLoaded = true) }
        }
    }

    override fun onEvent(event: Unit) = Unit
}
