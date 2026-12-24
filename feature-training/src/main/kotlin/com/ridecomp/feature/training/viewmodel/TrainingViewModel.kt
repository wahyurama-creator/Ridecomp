package com.ridecomp.feature.training.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.RainAdvice
import com.ridecomp.core.engine.training.TrainingDayReview
import com.ridecomp.core.engine.training.plannedRideS
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.model.TrainingReminderSettings
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ActivePlan
import com.ridecomp.core.usecase.ExtendTrainingToTodayUseCase
import com.ridecomp.core.usecase.GenerateDailyPlanUseCase
import com.ridecomp.core.usecase.GetTrainingDashboardUseCase
import com.ridecomp.core.usecase.GetTrainingRainAdviceUseCase
import com.ridecomp.core.usecase.LoadWeekZonesUseCase
import com.ridecomp.core.usecase.ObserveActivePlanUseCase
import com.ridecomp.core.usecase.ObserveProfileChoiceUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveTrainingGoalUseCase
import com.ridecomp.core.usecase.ObserveTrainingReminderUseCase
import com.ridecomp.core.usecase.ObserveTrainingUseCase
import com.ridecomp.core.usecase.SetTrainingGoalUseCase
import com.ridecomp.core.usecase.SetTrainingReminderUseCase
import com.ridecomp.core.usecase.TrainingOverview
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

@Immutable
data class TrainingUiState(
    val overview: TrainingOverview? = null,
    /** Seconds in heart-rate zones Z1..Z5 this week; empty without HR data or HR max. */
    val zonesS: ImmutableList<Long> = persistentListOf(),
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** The plan being followed (T7.4); null = none. */
    val activePlan: ActivePlan? = null,
    /** The active activity profile's training objective (Fase 16 §2); null = not chosen yet. */
    val goal: TrainingGoal? = null,
    val activeProfileId: Long? = null,
    val todayPlan: DailyPlan? = null,
    val tomorrowPlan: DailyPlan? = null,
    val review: TrainingDayReview? = null,
    val reminder: TrainingReminderSettings = TrainingReminderSettings(),
) {
    val hasLoad: Boolean get() = overview?.methods?.isNotEmpty() == true
}

/** Set or change the active profile's training objective (Fase 16 §5 "pengaturan objektif"). */
sealed interface TrainingUiEvent {
    data class SetGoal(val goal: TrainingGoalType, val eventDateEpochMs: Long?) : TrainingUiEvent

    /** Daily reminder toggle+time (Fase 16 §7). */
    data class SetReminder(val isEnabled: Boolean, val hour: Int, val minute: Int) : TrainingUiEvent
}

/** The coach's use cases (T16.6, Fase 16 §5/§6), grouped to keep [TrainingViewModel]'s constructor short. */
data class TrainingCoachUseCases(
    val observeProfileChoice: ObserveProfileChoiceUseCase,
    val observeGoal: ObserveTrainingGoalUseCase,
    val getDashboard: GetTrainingDashboardUseCase,
    val setGoal: SetTrainingGoalUseCase,
    val generateDailyPlan: GenerateDailyPlanUseCase,
    val observeReminder: ObserveTrainingReminderUseCase,
    val setReminder: SetTrainingReminderUseCase,
    val getRainAdvice: GetTrainingRainAdviceUseCase,
)

/**
 * Training tab (T4.4/T16.6, 13-UI-SCREENS #20): today's/tomorrow's recommendation, review, objective,
 * fitness/fatigue/form, 8-week trend, this week, zones.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModel(
    observeTraining: ObserveTrainingUseCase,
    loadZones: LoadWeekZonesUseCase,
    observeSettings: ObserveRideSettingsUseCase,
    extendToToday: ExtendTrainingToTodayUseCase,
    observeActivePlan: ObserveActivePlanUseCase,
    private val coach: TrainingCoachUseCases,
) : UdfViewModel<TrainingUiState, TrainingUiEvent, NoEffect>(TrainingUiState()) {
    /**
     * Rain advice for today's ride (T26.3), null without one. Runs only while the screen is visible, the forecast is
     * switched on and a ride is still to come; most rounds only move the advice along with the clock.
     */
    val rainAdvice: StateFlow<RainAdvice?> = combine(uiState, observeSettings()) { state, settings ->
        if (settings.isWeatherEnabled) plannedRideS(state.todayPlan, state.review) else null
    }
        .distinctUntilChanged()
        .transformLatest { rideS ->
            emit(null)
            while (rideS != null) {
                emit(coach.getRainAdvice(rideS))
                delay(WeatherConfig.OUTLOOK_REFRESH_MS)
            }
        }
        // Not replayed after a longer absence: old advice must not pass for the present one.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, replayExpirationMillis = 0), null)

    init {
        viewModelScope.launch { observeActivePlan().collect { plan -> updateState { copy(activePlan = plan) } } }
        // Days without rides since the last one: fitness and fatigue decay up to today.
        viewModelScope.launch { extendToToday() }
        viewModelScope.launch {
            observeTraining().collectLatest { overview ->
                updateState { copy(overview = overview) }
                // This week's rides changed: their zone time too.
                val zones = loadZones()
                updateState { copy(zonesS = zones.toImmutableList()) }
                loadDashboard()
            }
        }
        viewModelScope.launch {
            observeSettings().collect { settings -> updateState { copy(unitSystem = settings.unitSystem) } }
        }
        viewModelScope.launch {
            coach.observeReminder().collect { reminder -> updateState { copy(reminder = reminder) } }
        }
        viewModelScope.launch {
            coach.observeProfileChoice().collectLatest { choice ->
                val profileId = choice.selected?.id
                updateState { copy(activeProfileId = profileId, goal = null) }
                if (profileId == null) return@collectLatest
                coach.observeGoal(profileId).collectLatest { goal ->
                    updateState { copy(goal = goal) }
                    // A newly set goal (or one set before this plan existed) needs a plan right away,
                    // not only after the next ride (T16.6 bug fix: GenerateDailyPlanUseCase was only
                    // wired to the ride save/delete trigger).
                    if (goal != null) coach.generateDailyPlan()
                    loadDashboard()
                }
            }
        }
    }

    private suspend fun loadDashboard() {
        val profileId = currentState.activeProfileId ?: return
        val dashboard = coach.getDashboard(profileId)
        updateState {
            copy(todayPlan = dashboard.todayPlan, tomorrowPlan = dashboard.tomorrowPlan, review = dashboard.review)
        }
    }

    override fun onEvent(event: TrainingUiEvent) {
        when (event) {
            is TrainingUiEvent.SetGoal -> viewModelScope.launch {
                val profileId = currentState.activeProfileId ?: return@launch
                coach.setGoal(profileId, event.goal, event.eventDateEpochMs)
                loadDashboard()
            }
            is TrainingUiEvent.SetReminder -> viewModelScope.launch {
                coach.setReminder(event.isEnabled, event.hour, event.minute)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
