package com.ridecomp.feature.history.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.usecase.ObserveBadgesUseCase
import com.ridecomp.core.usecase.PickMissionUseCase
import com.ridecomp.core.util.runCatchingCancellable
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// RULE-EXCEPTION: no UdfViewModel (D-388). Its state is always on, and the one action here changes no state of its
// own. Nothing may be read while no badge is on screen: Home stays behind the ride screen, and a recording changes the
// rides every few seconds.
/** The collection for the Badge and Passport pages, the row in History and the streak on Home (T39.3). */
class BadgesViewModel(observeBadges: ObserveBadgesUseCase, private val pick: PickMissionUseCase) : ViewModel() {
    /** Null while loading. */
    val overview: StateFlow<BadgeOverview?> =
        observeBadges().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** On a full phone nothing is picked: the card still asks for it. */
    fun pickMission(monday: LocalDate, mission: Mission) {
        viewModelScope.launch { runCatchingCancellable { pick(monday, mission) } }
    }

    private companion object {
        /** Survives a turn of the screen. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
