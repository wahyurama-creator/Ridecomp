package com.ridecomp.feature.history.viewmodel

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.YearSummary
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.GetYearSummaryUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ShareCardImageUseCase
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class YearInRideUiState(
    val summary: YearSummary = YearSummary(year = 0),
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val isLoading: Boolean = true,
    /** False on the current year: there is nothing after it. */
    val hasNextYear: Boolean = false,
    /** The share card is being drawn off-screen and captured (one tap, then the share sheet opens). */
    val isSharing: Boolean = false,
    val isShareFailed: Boolean = false,
    val isLoadFailed: Boolean = false,
)

sealed interface YearInRideUiEvent {
    data object PreviousYear : YearInRideUiEvent
    data object NextYear : YearInRideUiEvent

    /** "Bagikan": draws the recap card off-screen, then opens the Android share sheet. */
    data object Share : YearInRideUiEvent

    /** The off-screen card finished drawing (T22.3, same capture pattern as the ride share card). */
    data class Captured(val image: ImageBitmap) : YearInRideUiEvent

    /** The off-screen capture itself failed (e.g. out of memory on a low-end phone). */
    data object ShareFailed : YearInRideUiEvent
}

/** "Year in Ride" recap (T22.3, 13-UI-SCREENS, mockup T22.0): totals, best month, longest ride, PRs of a year. */
class YearInRideViewModel(
    private val getSummary: GetYearSummaryUseCase,
    observeSettings: ObserveRideSettingsUseCase,
    private val shareCard: ShareCardImageUseCase,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : UdfViewModel<YearInRideUiState, YearInRideUiEvent, NoEffect>(
    YearInRideUiState(summary = YearSummary(year = currentYear(clock, zone))),
) {
    /** Cancelled before every new load so a slow earlier query can never overwrite a newer year's result. */
    private var loadJob: Job? = null

    /** The year of the most recently requested load; unlike [YearInRideUiState.summary], it updates the
     * instant a tap is handled, so a fast Previous/Previous moves two years even before the first load lands. */
    private var requestedYear = currentState.summary.year

    init {
        viewModelScope.launch {
            observeSettings().collect { settings -> updateState { copy(unitSystem = settings.unitSystem) } }
        }
        loadYear(requestedYear)
    }

    override fun onEvent(event: YearInRideUiEvent) {
        when (event) {
            YearInRideUiEvent.PreviousYear -> loadYear(requestedYear - 1)
            YearInRideUiEvent.NextYear -> {
                val next = requestedYear + 1
                if (next <= currentYear(clock, zone)) loadYear(next)
            }
            YearInRideUiEvent.Share -> updateState { copy(isSharing = true, isShareFailed = false) }
            is YearInRideUiEvent.Captured -> share(event.image)
            YearInRideUiEvent.ShareFailed -> updateState { copy(isSharing = false, isShareFailed = true) }
        }
    }

    private fun loadYear(year: Int) {
        requestedYear = year
        loadJob?.cancel()
        updateState {
            copy(
                isLoading = true,
                isLoadFailed = false,
                isShareFailed = false,
                hasNextYear = year < currentYear(clock, zone),
            )
        }
        loadJob = viewModelScope.launch {
            val result = runCatchingCancellable { getSummary(year) }
            val summary = result.getOrNull()
            if (summary != null) {
                updateState { copy(summary = summary, isLoading = false) }
            } else {
                updateState { copy(summary = YearSummary(year = year), isLoading = false, isLoadFailed = true) }
            }
        }
    }

    /** A failure (memory, storage, no app to share with) is shown, never a crash. */
    private fun share(image: ImageBitmap) {
        viewModelScope.launch {
            val isDone = runCatchingCancellable { shareCard(encodePng(image)) }.isSuccess
            updateState { copy(isSharing = false, isShareFailed = !isDone) }
        }
    }

    /** PNG of the card on the CPU dispatcher; the software copy is released right after (MEM-06). */
    private suspend fun encodePng(image: ImageBitmap): ByteArray = withContext(dispatchers.default) {
        val software = requireNotNull(image.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)) {
            "Card bitmap copy failed"
        }
        try {
            ByteArrayOutputStream().use { out ->
                software.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
                out.toByteArray()
            }
        } finally {
            software.recycle()
        }
    }

    private companion object {
        const val PNG_QUALITY = 100

        fun currentYear(clock: Clock, zone: () -> ZoneId): Int = Instant.ofEpochMilli(clock.nowMs()).atZone(zone()).year
    }
}
