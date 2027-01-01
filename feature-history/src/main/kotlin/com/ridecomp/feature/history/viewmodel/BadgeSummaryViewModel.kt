package com.ridecomp.feature.history.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.usecase.MarkBadgeSummaryShownUseCase
import com.ridecomp.core.usecase.ObserveBadgeSummaryDueUseCase
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Whether Home opens the badges counted from the rides before the update, once (T39.4). */
class BadgeSummaryViewModel(
    observeDue: ObserveBadgeSummaryDueUseCase,
    private val markShown: MarkBadgeSummaryShownUseCase,
) : ViewModel() {
    // RULE-EXCEPTION: no UdfViewModel (D-388). Nothing is read while Home is behind the ride screen.
    val isDue: StateFlow<Boolean> = observeDue()
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = false)

    fun onShown() {
        viewModelScope.launch { runCatchingCancellable { markShown() } }
    }
}
