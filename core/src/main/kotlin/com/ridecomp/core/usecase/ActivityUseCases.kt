package com.ridecomp.core.usecase

import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.PeriodTotals
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.RideEdit
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.RideController
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Finds a ride left unfinished by a crash/kill, to offer resume/save/discard (03-ARCHITECTURE §4.5). */
public class GetRecoverableRideUseCase(private val repository: ActivityRepository) {
    public suspend operator fun invoke(): Activity? = repository.findRecoverable()
}

/** One page of saved rides, newest first (02-DESIGN §3.7). */
public class ObserveHistoryPageUseCase(private val repository: ActivityRepository) {
    public operator fun invoke(page: Int, pageSize: Int = ActivityConfig.HISTORY_PAGE_SIZE): Flow<List<Activity>> =
        repository.observeFinished(limit = pageSize, offset = page * pageSize)
}

/** Totals of the current calendar month in the phone's time zone (13-UI-SCREENS #11). */
public class ObserveMonthTotalsUseCase(
    private val repository: ActivityRepository,
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    public operator fun invoke(): Flow<PeriodTotals> {
        val zoneId = zone()
        val monthStart = Instant.ofEpochMilli(clock.nowMs()).atZone(zoneId).toLocalDate()
            .withDayOfMonth(1)
            .atStartOfDay(zoneId)
        return repository.observeTotalsSince(monthStart.toInstant().toEpochMilli())
    }
}

/** Number of saved rides. */
public class ObserveHistoryCountUseCase(private val repository: ActivityRepository) {
    public operator fun invoke(): Flow<Int> = repository.observeFinishedCount()
}

/**
 * A signal at the start, when the number of saved rides changes, and after every ride: a saved ride that was continued
 * leaves the number as it was. None during a ride (D-389).
 */
public class ObserveSavedRidesUseCase(private val repository: ActivityRepository, private val rides: RideController) {
    @OptIn(ExperimentalCoroutinesApi::class)
    public operator fun invoke(): Flow<Unit> = rides.isRiding().flatMapLatest { isRiding ->
        if (isRiding) emptyFlow() else repository.observeFinishedCount().distinctUntilChanged().map { }
    }
}

/** A single ride, updated live. */
public class ObserveActivityUseCase(private val repository: ActivityRepository) {
    public operator fun invoke(activityId: Long): Flow<Activity?> = repository.observe(activityId)
}

/** Laps of a ride. */
public class GetLapsUseCase(private val repository: ActivityRepository) {
    public suspend operator fun invoke(activityId: Long): List<Lap> = repository.getLaps(activityId)
}

/** Renames a ride; blank names are ignored. */
public class RenameActivityUseCase(private val repository: ActivityRepository) {
    public suspend operator fun invoke(activityId: Long, name: String) {
        val trimmed = name.trim()
        val ride = repository.get(activityId)?.takeIf { trimmed.isNotEmpty() } ?: return
        repository.edit(activityId, RideEdit(trimmed.take(ActivityConfig.MAX_NAME_LENGTH), ride.bikeId, ride.note))
    }
}

/** Saves the title, bike and note of a ride (T10.32); without a title nothing is saved. */
public class EditRideUseCase(private val repository: ActivityRepository, private val badges: BadgeBook) {
    public suspend operator fun invoke(activityId: Long, edit: RideEdit) {
        val name = edit.name.trim().take(ActivityConfig.MAX_NAME_LENGTH)
        val ride = repository.get(activityId)?.takeIf { name.isNotEmpty() } ?: return
        repository.edit(
            activityId,
            edit.copy(name = name, note = edit.note.trim().take(ActivityConfig.MAX_NOTE_LENGTH)),
        )
        // The bike may have gone far enough with this ride. The one it came from keeps its badge, like any other.
        if (edit.bikeId != ride.bikeId) badges.update()
    }
}

/** Deletes a ride, its files (SEC-STO-06) and the badges only it earned. */
public class DeleteActivityUseCase(
    private val repository: ActivityRepository,
    private val recomputeTraining: RecomputeTrainingUseCase,
    private val generateDailyPlan: GenerateDailyPlanUseCase,
    private val badges: BadgeBook,
) {
    public suspend operator fun invoke(activityId: Long) {
        val startedAtMs = repository.get(activityId)?.startedAtMs
        badges.deleteRide(activityId) { repository.delete(activityId) }
        // The fitness trend changes from the deleted ride's day on (12-FEATURE-SPECS §10.2).
        startedAtMs?.let {
            recomputeTraining(it)
            generateDailyPlan()
        }
    }
}
