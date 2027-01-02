package com.ridecomp.core.usecase

import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.StravaUpload
import com.ridecomp.core.repository.ActivityAnalysisRepository
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.StravaUploadRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.LocationSource
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideController
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Whether the rider can go on with a saved ride (T37.3, D-343): the last one, saved at most
 * [RecordingConfig.CONTINUE_WINDOW_MS] ago, while no other ride runs or waits to be saved. A ride on Strava too
 * (D-342): the rider deletes it there and sends it again.
 */
public class ObserveCanContinueRideUseCase(
    private val activities: ActivityRepository,
    private val uploads: StravaUploadRepository,
    private val controller: RideController,
    private val clock: Clock,
) {
    public operator fun invoke(activityId: Long): Flow<Boolean> = combine(
        activities.observeFinished(limit = 1, offset = 0),
        uploads.observe(activityId),
        controller.liveRide.map { it.isRideInProgress() }.distinctUntilChanged(),
    ) { rides, upload, isRiding ->
        val last = rides.firstOrNull()
        !isRiding &&
            last?.id == activityId &&
            last.isSavedRecently() &&
            !upload.isNewVersionOnItsWay() &&
            activities.findRecoverable() == null
    }.distinctUntilChanged()

    /** Also false when the clock was set back to before the end. */
    private fun Activity.isSavedRecently(): Boolean =
        endedAtMs?.let { clock.nowMs() - it in 0..RecordingConfig.CONTINUE_WINDOW_MS } == true

    /** Its answer is taken for the ride as it is then, so the ride must not change meanwhile. */
    private fun StravaUpload?.isNewVersionOnItsWay(): Boolean =
        this != null && state.isActive && stravaActivityId != null
}

public enum class ContinueRideResult {
    CONTINUED,

    /** Not possible (any more); the ride is untouched. */
    NOT_ALLOWED,

    /** Recording needs the location permission; the ride is untouched. */
    NO_LOCATION,

    /** Opened again but not recording: it waits on the home page as an unsaved ride. */
    FAILED,
}

/** Opens a saved ride again and goes on recording it (T37.3). */
public class ContinueSavedRideUseCase(
    private val canContinue: ObserveCanContinueRideUseCase,
    private val location: LocationSource,
    private val analysis: ActivityAnalysisRepository,
    private val continueFinished: ContinueFinishedRideUseCase,
    private val logger: Logger,
) {
    public suspend operator fun invoke(activityId: Long): ContinueRideResult = runCatchingCancellable {
        when {
            !canContinue(activityId).first() -> ContinueRideResult.NOT_ALLOWED
            // Before the ride is opened: the recording service cannot start without it.
            !location.isPermissionGranted() -> ContinueRideResult.NO_LOCATION
            !analysis.reopen(activityId) -> ContinueRideResult.NOT_ALLOWED
            continueFinished(activityId) -> ContinueRideResult.CONTINUED
            else -> ContinueRideResult.FAILED
        }
    }.getOrElse { error ->
        logger.error(TAG, error) { "Ride $activityId not continued" }
        ContinueRideResult.FAILED
    }

    private companion object {
        const val TAG = "ContinueRide"
    }
}
