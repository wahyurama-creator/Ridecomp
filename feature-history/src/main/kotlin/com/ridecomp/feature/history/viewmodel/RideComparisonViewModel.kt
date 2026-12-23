package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.RideComparison
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.ComparableRides
import com.ridecomp.core.usecase.CompareRidesUseCase
import com.ridecomp.core.usecase.GetComparableRidesUseCase
import com.ridecomp.core.usecase.GhostCandidate
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.feature.history.model.ComparisonMetric
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The two rides; [otherId] is null when there is nothing to compare with yet (mockup 9.8). */
data class RideComparisonArgs(val activityId: Long, val otherId: Long?)

@Immutable
data class RideComparisonUiState(
    /** Null for a ride that cannot be compared: deleted, or its route was. */
    val rides: ComparableRides? = null,
    val other: GhostCandidate? = null,
    val comparison: RideComparison? = null,
    val metric: ComparisonMetric = ComparisonMetric.TIME,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val isLoaded: Boolean = false,
) {
    /** The only ride on its route. */
    val isAlone: Boolean get() = isLoaded && rides != null && rides.others.isEmpty()

    val hasHeartRate: Boolean
        get() = comparison?.let { it.own.heartRateBpm != null || it.other.heartRateBpm != null } ?: false
}

sealed interface RideComparisonUiEvent {
    data class ShowMetric(val metric: ComparisonMetric) : RideComparisonUiEvent
}

/** Two rides over the same route next to each other (T29.2, mockups 9.7 and 9.8). */
class RideComparisonViewModel(
    args: RideComparisonArgs,
    getComparable: GetComparableRidesUseCase,
    compare: CompareRidesUseCase,
    observeSettings: ObserveRideSettingsUseCase,
    dispatchers: DispatcherProvider,
) : UdfViewModel<RideComparisonUiState, RideComparisonUiEvent, NoEffect>(RideComparisonUiState()) {
    init {
        viewModelScope.launch {
            val unitSystem = observeSettings().first().unitSystem
            val splitM = if (unitSystem == UnitSystem.METRIC) Units.METERS_PER_KM else Units.METERS_PER_MILE
            val (rides, comparison) = withContext(dispatchers.default) {
                getComparable(args.activityId) to args.otherId?.let { compare(args.activityId, it, splitM) }
            }
            updateState {
                copy(
                    rides = rides,
                    other = rides?.others?.find { it.activity.id == args.otherId },
                    comparison = comparison,
                    unitSystem = unitSystem,
                    isLoaded = true,
                )
            }
        }
    }

    override fun onEvent(event: RideComparisonUiEvent) {
        when (event) {
            is RideComparisonUiEvent.ShowMetric -> updateState { copy(metric = event.metric) }
        }
    }
}
