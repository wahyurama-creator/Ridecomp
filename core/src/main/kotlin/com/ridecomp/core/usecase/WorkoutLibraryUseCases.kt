package com.ridecomp.core.usecase

import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.repository.DailyPlanRepository
import com.ridecomp.core.repository.WorkoutRepository
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.asSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The rider's saved workouts (T23.2b). */
public class ObserveWorkoutsUseCase(private val repository: WorkoutRepository) {
    public operator fun invoke(): Flow<List<Workout>> = repository.observeAll()
}

public class GetWorkoutUseCase(private val repository: WorkoutRepository) {
    public suspend operator fun invoke(id: Long): Workout? = repository.get(id)
}

/** Saves a valid workout and returns its id (which may differ from [Workout.id], see the repository). */
public class SaveWorkoutUseCase(
    private val repository: WorkoutRepository,
    private val validate: ValidateWorkoutUseCase = ValidateWorkoutUseCase(),
) {
    public suspend operator fun invoke(workout: Workout): Outcome<Long, Set<WorkoutIssue>> {
        val trimmed = workout.copy(name = workout.name.trim())
        val issues = validate(trimmed)
        return if (issues.isEmpty()) repository.save(trimmed).asSuccess() else issues.asFailure()
    }
}

public class DeleteWorkoutUseCase(private val repository: WorkoutRepository) {
    public suspend operator fun invoke(id: Long) {
        repository.delete(id)
    }
}

/** The template that fits today's coach recommendation; [targetDurationS] is the coach's own target. */
public data class WorkoutSuggestion(val template: BuiltInWorkout, val targetDurationS: Int)

/** On an interval day of the daily coach, suggests the VO2max template (D-193); null on any other day. */
public class SuggestWorkoutUseCase(
    private val observeProfileChoice: ObserveProfileChoiceUseCase,
    private val dailyPlans: DailyPlanRepository,
    private val calendar: TrainingCalendar,
) {
    public suspend operator fun invoke(): WorkoutSuggestion? {
        val profileId = observeProfileChoice().first().selected?.id ?: return null
        return dailyPlans.get(profileId, calendar.today())
            ?.takeIf { it.dayType == TrainingDayType.INTERVAL }
            ?.let { WorkoutSuggestion(BuiltInWorkout.VO2_4X4, it.targetDurationS) }
    }
}
