package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.ShareCardImageUseCase
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.launch

@Immutable
data class BadgeShareUiState(
    val format: ShareFormat = ShareFormat.STORY,
    /** The card is being drawn in its real size (one tap, then Android's share sheet opens). */
    val isSharing: Boolean = false,
    val isFailed: Boolean = false,
)

sealed interface BadgeShareUiEvent {
    data class FormatPicked(val format: ShareFormat) : BadgeShareUiEvent

    data object Share : BadgeShareUiEvent

    data class Captured(val image: ImageBitmap) : BadgeShareUiEvent

    /** E.g. out of memory on a low-end phone. */
    data object CaptureFailed : BadgeShareUiEvent

    data object Closed : BadgeShareUiEvent
}

/** The share card of a badge or stamp (T39.4). */
class BadgeShareViewModel(private val shareCard: ShareCardImageUseCase, private val dispatchers: DispatcherProvider) :
    UdfViewModel<BadgeShareUiState, BadgeShareUiEvent, NoEffect>(BadgeShareUiState()) {
    override fun onEvent(event: BadgeShareUiEvent) {
        when (event) {
            is BadgeShareUiEvent.FormatPicked -> updateState { copy(format = event.format) }
            BadgeShareUiEvent.Share -> updateState { copy(isSharing = true, isFailed = false) }
            is BadgeShareUiEvent.Captured -> share(event.image)
            BadgeShareUiEvent.CaptureFailed -> updateState { copy(isSharing = false, isFailed = true) }
            BadgeShareUiEvent.Closed -> updateState { copy(isSharing = false, isFailed = false) }
        }
    }

    /** A failure (memory, storage, no app to share with) is shown, never a crash. */
    private fun share(image: ImageBitmap) {
        viewModelScope.launch {
            val isDone = runCatchingCancellable { shareCard(image.toPng(dispatchers.default)) }.isSuccess
            updateState { copy(isSharing = false, isFailed = !isDone) }
        }
    }
}
