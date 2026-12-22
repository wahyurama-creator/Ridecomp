package com.ridecomp.core.usecase

import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.model.WorkoutTotals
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

/**
 * The id of [workout] to ride it (T23.3b): saves it first, but a new one that equals a saved workout (a
 * template started twice) uses that one instead of filling the list with copies.
 */
public class PrepareWorkoutUseCase(private val repository: WorkoutRepository, private val save: SaveWorkoutUseCase) {
    public suspend operator fun invoke(workout: Workout): Outcome<Long, Set<WorkoutIssue>> {
        val name = workout.name.trim()
        val same = if (workout.id == 0L) {
            repository.observeAll().first().firstOrNull { it.name == name && it.items == workout.items }
        } else {
            null
        }
        return same?.id?.asSuccess() ?: save(workout)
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

/** A workout as ridden: every [steps] in order with the repeats written out, and its [totals]. */
public data class WorkoutSummary(val workout: Workout, val steps: List<WorkoutStep>, val totals: WorkoutTotals)

public class SummarizeWorkoutUseCase(private val flatten: FlattenWorkoutUseCase = FlattenWorkoutUseCase()) {
    public operator fun invoke(workout: Workout): WorkoutSummary {
        val steps = flatten(workout)
        return WorkoutSummary(workout, steps.map { it.step }, workoutTotals(steps))
    }
}

public data class ZoneTarget(val zone: Int, val target: StepTarget)

/** Ready-made targets per zone; null = the profile lacks HR max or FTP. */
public data class ZoneTargets(val heartRate: List<ZoneTarget>? = null, val power: List<ZoneTarget>? = null)

public class ListZoneTargetsUseCase(private val resolve: ResolveZoneTargetUseCase = ResolveZoneTargetUseCase()) {
    public operator fun invoke(hrMaxBpm: Int?, ftpW: Int?): ZoneTargets = ZoneTargets(
        heartRate = hrMaxBpm?.let { hrMax ->
            (1..WorkoutConfig.MAX_HEART_RATE_ZONE).map { ZoneTarget(it, resolve.heartRate(it, hrMax)) }
        },
        power = ftpW?.let { ftp ->
            (WorkoutConfig.MIN_POWER_TARGET_ZONE..WorkoutConfig.MAX_POWER_TARGET_ZONE)
                .map { ZoneTarget(it, resolve.power(it, ftp)) }
        },
    )
}
