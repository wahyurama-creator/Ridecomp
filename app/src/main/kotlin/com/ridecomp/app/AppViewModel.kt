package com.ridecomp.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.usecase.AnalysisRequests
import com.ridecomp.core.usecase.CheckStravaConnectionUseCase
import com.ridecomp.core.usecase.ClearShareCardsUseCase
import com.ridecomp.core.usecase.DownloadDriveBackupUseCase
import com.ridecomp.core.usecase.DriveBackupRequests
import com.ridecomp.core.usecase.DriveTrigger
import com.ridecomp.core.usecase.ObserveHistoryCountUseCase
import com.ridecomp.core.usecase.ObserveOnboardingDoneUseCase
import com.ridecomp.core.usecase.ProcessSavedRidesUseCase
import com.ridecomp.core.usecase.ProcessStravaUploadsUseCase
import com.ridecomp.core.usecase.QueueNewRidesForStravaUseCase
import com.ridecomp.core.usecase.RunDriveBackupUseCase
import com.ridecomp.core.usecase.StravaUploadRequests
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Strava upload queue as the app runs it (T5.3), grouped to keep the constructor short (KT-05). */
data class StravaQueue(
    val requests: StravaUploadRequests,
    val queueNewRides: QueueNewRidesForStravaUseCase,
    val process: ProcessStravaUploadsUseCase,
    val checkConnection: CheckStravaConnectionUseCase,
)

/** Backup to Google Drive as the app runs it (Phase 30). */
data class DriveBackupQueue(
    val requests: DriveBackupRequests,
    val run: RunDriveBackupUseCase,
    val download: DownloadDriveBackupUseCase,
)

/** What the app sends while it is open, grouped to keep the constructor short (KT-05). */
data class UploadQueues(val strava: StravaQueue, val drive: DriveBackupQueue)

/**
 * Where the app starts: null while loading, then onboarding (first launch) or home. While the app is open it
 * also analyzes saved rides (records and segments, D-67) and gives their badges (T39.2): at start, then whenever a
 * ride is saved or a new segment asks for old rides to be matched. Nothing runs once the app is closed
 * (BAT-05); an interrupted analysis resumes at the next start.
 */
class AppViewModel(
    observeOnboardingDone: ObserveOnboardingDoneUseCase,
    observeRideCount: ObserveHistoryCountUseCase,
    analysisRequests: AnalysisRequests,
    processSavedRides: ProcessSavedRidesUseCase,
    clearShareCards: ClearShareCardsUseCase,
    private val queues: UploadQueues,
) : ViewModel() {
    val isOnboardingDone: StateFlow<Boolean?> = observeOnboardingDone()
        .map<Boolean, Boolean?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        // Share card images of earlier sessions (12-FEATURE-SPECS §11).
        viewModelScope.launch { clearShareCards() }
        viewModelScope.launch {
            merge(observeRideCount().distinctUntilChanged(), analysisRequests.flow).collectLatest {
                processSavedRides()
            }
        }
        // Strava uploads (T5.3): at start, after each saved ride (auto-upload) and when a ride is queued.
        // One run at a time, never cancelled mid-upload.
        viewModelScope.launch {
            merge(observeRideCount().distinctUntilChanged().map { }, queues.strava.requests.flow).collect {
                // First, so Strava gets the climb the app shows (T27.3c) and the backup below has the badges.
                processSavedRides()
                queues.strava.queueNewRides()
                queues.strava.process()
                // Last, so the backup also knows which rides are on Strava.
                queues.drive.requests.request(DriveTrigger.AUTOMATIC)
            }
        }
        // Drive backup: apart from the queue above, a long upload must not hold up Strava.
        viewModelScope.launch {
            queues.drive.download.clear()
            queues.drive.requests.flow.collect { queues.drive.run(it) }
        }
        // Catches up on a Strava revoke sooner than the next natural refresh (T15.2). Once per app
        // session: this use case runs only from here, in this one-shot init block.
        viewModelScope.launch { queues.strava.checkConnection() }
    }

    /** Each time the app comes to the front: a backup that waited for Wi-Fi or internet gets its next try. */
    fun onAppShown() {
        queues.drive.requests.request(DriveTrigger.AUTOMATIC)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
