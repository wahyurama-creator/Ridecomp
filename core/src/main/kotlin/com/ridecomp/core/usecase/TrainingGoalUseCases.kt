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
 * just saved. Today's plan is ready right away.
 */
public class SetOnboardingGoalUseCase(
    private val observeProfiles: ObserveProfileChoiceUseCase,
    private val setGoal: SetTrainingGoalUseCase,
    private val generateDailyPlan: GenerateDailyPlanUseCase,
) {
    public suspend operator fun invoke(goal: TrainingGoalType, eventDateEpochMs: Long?) {
        val profile = observeProfiles().first().selected ?: return
        setGoal(profile.id, goal, eventDateEpochMs)
        generateDailyPlan()
    }
}
