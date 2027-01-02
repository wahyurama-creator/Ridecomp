package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.NextBadge
import com.ridecomp.core.engine.badges.StreakOverview
import com.ridecomp.core.usecase.GetRideRewardsUseCase
import com.ridecomp.core.usecase.MarkRewardsShownUseCase
import com.ridecomp.core.usecase.MissionReward
import com.ridecomp.core.usecase.OpenBadgesUseCase
import com.ridecomp.core.usecase.RideRewards
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.launch

/** One page of what a ride brought. */
@Immutable
sealed interface RewardPage {
    data class Streak(val overview: StreakOverview) : RewardPage

    /** A mission without a badge of its own: each of them is a small win too. */
    data class Mission(val reward: MissionReward) : RewardPage

    /** One badge, or many that are opened together. */
    data class Badges(val slots: ImmutableList<BadgeSlot>) : RewardPage
}

/** [pages] is empty while loading. */
@Immutable
data class RewardsUiState(
    val pages: ImmutableList<RewardPage> = persistentListOf(),
    val index: Int = 0,
    /** The badges of this page are open. */
    val isOpen: Boolean = false,
    /** The mission the ride completed; its badge speaks of it. */
    val mission: MissionReward? = null,
    val almostThere: NextBadge? = null,
    val bikeNames: ImmutableMap<String, String> = persistentMapOf(),
) {
    val page: RewardPage? get() = pages.getOrNull(index)
}

sealed interface RewardsUiEvent {
    data object Open : RewardsUiEvent

    data object Next : RewardsUiEvent
}

sealed interface RewardsEffect {
    data object Done : RewardsEffect
}

/** The streak, the mission and the new badges after [rideId]; without it every badge not opened yet (T39.4). */
class RewardsViewModel(
    rideId: Long?,
    getRewards: GetRideRewardsUseCase,
    private val openBadges: OpenBadgesUseCase,
    markShown: MarkRewardsShownUseCase,
) : UdfViewModel<RewardsUiState, RewardsUiEvent, RewardsEffect>(RewardsUiState()) {
    private var isDone = false

    init {
        viewModelScope.launch {
            // A damaged database must not stop the app here; what is not opened comes back.
            val rewards = runCatchingCancellable { getRewards(rideId) }.getOrNull()
            if (rewards == null || rewards.isEmpty) finish() else show(rewards)
            // Apart: a phone without room can still show them.
            rewards?.let { runCatchingCancellable { markShown(it) } }
        }
    }

    private fun show(rewards: RideRewards) {
        val perPage = if (rewards.badges.size > BadgeConfig.OPENED_ONE_BY_ONE) rewards.badges.size else 1
        val badges = rewards.badges.chunked(perPage) { RewardPage.Badges(it.toImmutableList()) }
        val mission = rewards.mission?.takeIf { rewards.badges.none { it.group == BadgeGroup.MISSION } }
        val first = listOfNotNull(rewards.streak?.let(RewardPage::Streak), mission?.let(RewardPage::Mission))
        updateState {
            copy(
                pages = (first + badges).toImmutableList(),
                mission = rewards.mission,
                almostThere = rewards.almostThere,
                bikeNames = rewards.bikeNames.toImmutableMap(),
            )
        }
    }

    override fun onEvent(event: RewardsUiEvent) {
        when (event) {
            RewardsUiEvent.Open -> open()
            RewardsUiEvent.Next -> if (currentState.index < currentState.pages.lastIndex) {
                updateState { copy(index = index + 1, isOpen = false) }
            } else {
                finish()
            }
        }
    }

    /** Once: a second tap would close the page below too. */
    private fun finish() {
        if (!isDone) sendEffect(RewardsEffect.Done)
        isDone = true
    }

    private fun open() {
        val page = currentState.page as? RewardPage.Badges ?: return
        updateState { copy(isOpen = true) }
        viewModelScope.launch { runCatchingCancellable { openBadges(page.slots) } }
    }
}
