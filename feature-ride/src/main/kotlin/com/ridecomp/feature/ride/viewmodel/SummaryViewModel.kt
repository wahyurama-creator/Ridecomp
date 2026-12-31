package com.ridecomp.feature.ride.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.recording.RideStateMachine
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ContinueFinishedRideUseCase
import com.ridecomp.core.usecase.LoadRoutePreviewUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveLiveRideUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.PerformRideActionUseCase
import com.ridecomp.core.usecase.RenameActivityUseCase
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Immutable
data class SummaryUiState(
    val live: LiveRide = LiveRide(),
    val activityId: Long? = null,
    val name: String = "",
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val isWorking: Boolean = false,
    /** The line of the ride: null while it loads, empty without GPS. */
    val points: ImmutableList<MapPoint>? = null,
    /** The ride could not be continued; it is still here to save (T37.2). */
    val hasContinueFailed: Boolean = false,
)

sealed interface SummaryUiEvent {
    data class NameChanged(val name: String) : SummaryUiEvent

    data object Save : SummaryUiEvent

    data object Continue : SummaryUiEvent

    data object Discard : SummaryUiEvent
}

sealed interface SummaryEffect {
    /** Saved: open the activity detail (export FIT there). */
    data class Saved(val activityId: Long) : SummaryEffect

    /** The ride records again: back to the ride page. */
    data object Continued : SummaryEffect

    data object Discarded : SummaryEffect
}

/** What the summary page does with the ride. */
data class SummaryUseCases(
    val rename: RenameActivityUseCase,
    val perform: PerformRideActionUseCase,
    val continueFinished: ContinueFinishedRideUseCase,
)

/** Summary after FINISH (T1.12, 02-DESIGN §3.6): name the ride, then save, continue or discard. */
class SummaryViewModel(
    private val observeLive: ObserveLiveRideUseCase,
    private val observeActivity: ObserveActivityUseCase,
    observeSettings: ObserveRideSettingsUseCase,
    private val loadPreview: LoadRoutePreviewUseCase,
    private val useCases: SummaryUseCases,
) : UdfViewModel<SummaryUiState, SummaryUiEvent, SummaryEffect>(SummaryUiState()) {
    init {
        viewModelScope.launch {
            observeLive().collect { live -> updateState { copy(live = live) } }
        }
        viewModelScope.launch {
            // Not before: while the ride is still finished, the ride page leads straight back here.
            observeLive().first { RideStateMachine.isActive(it.status) }
            sendEffect(SummaryEffect.Continued)
        }
        viewModelScope.launch {
            val id = observeLive.activeActivityId().filterNotNull().first()
            val name = observeActivity(id).filterNotNull().first().name
            updateState { copy(activityId = id, name = name) }
            // FINISH has written the last points before this page opens.
            val points = loadPreview(id).map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList()
            updateState { copy(points = points) }
        }
        viewModelScope.launch {
            observeSettings().collect { settings -> updateState { copy(unitSystem = settings.unitSystem) } }
        }
    }

    override fun onEvent(event: SummaryUiEvent) {
        when (event) {
            is SummaryUiEvent.NameChanged -> updateState { copy(name = event.name) }
            SummaryUiEvent.Save -> save()
            SummaryUiEvent.Continue -> continueRide()
            SummaryUiEvent.Discard -> {
                updateState { copy(isWorking = true) }
                useCases.perform(RideAction.DISCARD)
                sendEffect(SummaryEffect.Discarded)
            }
        }
    }

    private fun continueRide() {
        val id = currentState.activityId ?: return
        updateState { copy(isWorking = true, hasContinueFailed = false) }
        viewModelScope.launch {
            val continued = runCatchingCancellable {
                // The ride page has no name field, so keep what was typed here.
                useCases.rename(id, currentState.name)
                useCases.continueFinished(id)
                withTimeoutOrNull(RecordingConfig.CONTINUE_TIMEOUT_MS) {
                    observeLive().first { RideStateMachine.isActive(it.status) }
                }
            }
            if (continued.getOrNull() == null) updateState { copy(isWorking = false, hasContinueFailed = true) }
        }
    }

    private fun save() {
        val id = currentState.activityId ?: return
        updateState { copy(isWorking = true) }
        viewModelScope.launch {
            // The service saves the ride with the stored name, so rename first.
            useCases.rename(id, currentState.name)
            useCases.perform(RideAction.SAVE)
            sendEffect(SummaryEffect.Saved(id))
        }
    }
}
