package com.ridecomp.feature.settings.viewmodel

import androidx.lifecycle.viewModelScope
import com.ridecomp.core.model.RiderLevel
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.usecase.CompleteOnboardingUseCase
import com.ridecomp.core.usecase.GpsStatus
import com.ridecomp.core.usecase.ObserveGpsStatusUseCase
import com.ridecomp.core.usecase.SetOnboardingGoalUseCase
import com.ridecomp.core.usecase.SetRiderLevelUseCase
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Onboarding steps in order (02-DESIGN §3.1, 13-UI-SCREENS #1, #2, #22, D-265): TOUR shows what the app does and picks
 * the language; ABOUT asks experience and weight; BIKE saves the first bike, picked later before each ride (D-89);
 * GOAL sets the daily target for that bike's type. [isSkippable] steps can be left for later (D-105): defaults are
 * used until the rider fills them.
 */
enum class OnboardingStep(val isSkippable: Boolean = false) {
    TOUR,
    PERMISSIONS,
    ABOUT(isSkippable = true),
    BIKE(isSkippable = true),
    GOAL(isSkippable = true),
    READY,
    ;

    /** Setup steps after the tour, one progress bar each. */
    companion object {
        val SETUP: List<OnboardingStep> = entries - TOUR
    }
}

/** Events name the step they come from: a double tap during the change of screen must not skip the next step. */
sealed interface OnboardingUiEvent {
    data class Next(val from: OnboardingStep) : OnboardingUiEvent

    data object Back : OnboardingUiEvent

    /** "Lewati" on a skippable step: nothing is saved, defaults stay (D-105). */
    data class Skip(val from: OnboardingStep) : OnboardingUiEvent

    /** The rider's experience (Phase 4G); the weight beside it is saved by the profile. */
    data class SaveLevel(val level: RiderLevel) : OnboardingUiEvent

    /** Stored with today's plan, then the next step. [eventDateEpochMs] only for an event. */
    data class SaveGoal(val goal: TrainingGoalType, val eventDateEpochMs: Long?) : OnboardingUiEvent

    /** "Mulai pakai RideComp" on the last step. */
    data object Finished : OnboardingUiEvent
}

sealed interface OnboardingEffect {
    data object Done : OnboardingEffect
}

/**
 * Onboarding. The GPS test of the last step runs only while that step is shown and the screen observes
 * [gpsStatus] (`WhileSubscribed`), like the pre-ride check (BAT-01, CO-07).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModel(
    private val completeOnboarding: CompleteOnboardingUseCase,
    observeGps: ObserveGpsStatusUseCase,
    private val setRiderLevel: SetRiderLevelUseCase,
    private val setGoal: SetOnboardingGoalUseCase,
) : UdfViewModel<OnboardingStep, OnboardingUiEvent, OnboardingEffect>(OnboardingStep.TOUR) {
    val gpsStatus: StateFlow<GpsStatus?> = uiState
        .map { it == OnboardingStep.READY }
        .distinctUntilChanged()
        .flatMapLatest { isTesting -> if (isTesting) observeGps() else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    override fun onEvent(event: OnboardingUiEvent) {
        when (event) {
            is OnboardingUiEvent.Next -> advance(event.from)
            OnboardingUiEvent.Back -> updateState { OnboardingStep.entries.getOrElse(ordinal - 1) { this } }
            is OnboardingUiEvent.Skip -> if (event.from.isSkippable) advance(event.from)
            is OnboardingUiEvent.SaveLevel -> viewModelScope.launch { setRiderLevel(event.level) }
            is OnboardingUiEvent.SaveGoal -> viewModelScope.launch {
                setGoal(event.goal, event.eventDateEpochMs)
                advance(OnboardingStep.GOAL)
            }
            OnboardingUiEvent.Finished -> viewModelScope.launch {
                completeOnboarding()
                sendEffect(OnboardingEffect.Done)
            }
        }
    }

    private fun advance(from: OnboardingStep) = updateState {
        if (this == from) OnboardingStep.entries.getOrElse(ordinal + 1) { this } else this
    }

    private companion object {
        /** Keeps GPS across quick configuration changes only (CO-07). */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
