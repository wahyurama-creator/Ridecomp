package com.ridecomp.feature.history.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.usecase.ObserveBadgesUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

// RULE-EXCEPTION: no UdfViewModel (D-388). Its state is always on, and there are no events here. Nothing may be read
// while no badge is on screen: Home stays behind the ride screen, and a recording changes the rides every few seconds.
/** The collection for the Badge and Passport pages, the row in History and the streak on Home (T39.3). Read only. */
class BadgesViewModel(observeBadges: ObserveBadgesUseCase) : ViewModel() {
    /** Null while loading. */
    val overview: StateFlow<BadgeOverview?> =
        observeBadges().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private companion object {
        /** Survives a turn of the screen. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
