package com.ridecomp.feature.history.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.usecase.MarkBadgeSummaryShownUseCase
import com.ridecomp.core.usecase.ObserveBadgeSummaryDueUseCase
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Whether Home opens the badges counted from the rides before the update, once (T39.4). */
class BadgeSummaryViewModel(
    observeDue: ObserveBadgeSummaryDueUseCase,
    private val markShown: MarkBadgeSummaryShownUseCase,
) : ViewModel() {
    /** Also when it could not be stored: Home must not open it again and again. */
    private val isShown = MutableStateFlow(false)

    // RULE-EXCEPTION: no UdfViewModel (D-388). Nothing is read while Home is behind the ride screen, and back on Home
    // the last answer is forgotten: it was "due".
    val isDue: StateFlow<Boolean> = combine(observeDue(), isShown) { isDue, isShown -> isDue && !isShown }
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), initialValue = false)

    fun onShown() {
        isShown.value = true
        viewModelScope.launch { runCatchingCancellable { markShown() } }
    }
}
