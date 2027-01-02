package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.usecase.ObserveStreakReminderUseCase
import com.ridecomp.core.usecase.SetStreakReminderUseCase
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.launch

@Immutable
data class StreakReminderUiState(val isOn: Boolean = true)

sealed interface StreakReminderUiEvent {
    data class Switched(val isOn: Boolean) : StreakReminderUiEvent
}

/** The reminder switch in the streak sheet (T39.12). */
class StreakReminderViewModel(observe: ObserveStreakReminderUseCase, private val set: SetStreakReminderUseCase) :
    UdfViewModel<StreakReminderUiState, StreakReminderUiEvent, NoEffect>(StreakReminderUiState()) {
    init {
        viewModelScope.launch { observe().collect { isOn -> updateState { copy(isOn = isOn) } } }
    }

    override fun onEvent(event: StreakReminderUiEvent) {
        when (event) {
            is StreakReminderUiEvent.Switched -> viewModelScope.launch { set(event.isOn) }
        }
    }
}
