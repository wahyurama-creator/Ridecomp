package com.ridecomp.core.usecase

import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.repository.TrainingGoalRepository
import com.ridecomp.core.source.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

public class GetTrainingGoalUseCase(private val repository: TrainingGoalRepository) {
    public suspend operator fun invoke(activityProfileId: Long): TrainingGoal? = repository.get(activityProfileId)
}

public class ObserveTrainingGoalUseCase(private val repository: TrainingGoalRepository) {
    public operator fun invoke(activityProfileId: Long): Flow<TrainingGoal?> = repository.observe(activityProfileId)
}

/** [eventDateEpochMs] is required for [TrainingGoalType.EVENT_PREP] and ignored otherwise. */
public class SetTrainingGoalUseCase(private val repository: TrainingGoalRepository, private val clock: Clock) {
    public suspend operator fun invoke(activityProfileId: Long, goal: TrainingGoalType, eventDateEpochMs: Long?) {
        val resolvedEventDate = if (goal == TrainingGoalType.EVENT_PREP) requireNotNull(eventDateEpochMs) else null
        repository.set(
            TrainingGoal(
                activityProfileId = activityProfileId,
                goal = goal,
                eventDateEpochMs = resolvedEventDate,
                updatedAtMs = clock.nowMs(),
            ),
        )
    }
}

/**
 * The goal picked during onboarding (T10.16). Goals belong to an activity profile, so it goes to the type of the bike
 * just saved, which also becomes the active profile: Home and Training then show it. Today's plan is ready right away.
 */
public class SetOnboardingGoalUseCase(
    private val observeBikes: ObserveBikeChoiceUseCase,
    private val observeProfiles: ObserveProfileChoiceUseCase,
    private val selectProfile: SelectActivityProfileUseCase,
    private val setGoal: SetTrainingGoalUseCase,
    private val generateDailyPlan: GenerateDailyPlanUseCase,
) {
    public suspend operator fun invoke(goal: TrainingGoalType, eventDateEpochMs: Long?) {
        val profiles = observeProfiles().first()
        val bikeProfileId = observeBikes().first().selected?.profileId
        val profile = profiles.profiles.firstOrNull { it.id == bikeProfileId } ?: profiles.selected ?: return
        selectProfile(profile.id)
        setGoal(profile.id, goal, eventDateEpochMs)
        generateDailyPlan()
    }
}
