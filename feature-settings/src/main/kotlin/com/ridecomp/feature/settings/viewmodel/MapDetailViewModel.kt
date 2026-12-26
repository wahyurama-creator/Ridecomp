package com.ridecomp.feature.settings.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.source.Logger
import com.ridecomp.core.usecase.GetMapDetailAdviceUseCase
import com.ridecomp.core.usecase.ObserveMapStutterUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the page says about a level on this phone. */
enum class MapDetailSign { SUITED, HEAVY, STUTTERED }

@Immutable
data class MapDetailUiState(
    /** What is stored; null until read. */
    val choice: MapDetailChoice? = null,
    /** What this phone can handle; null until read. */
    val advice: MapDetailAdvice? = null,
    /** A level that is heavy for this phone or stuttered on it, shown while the rider is asked about it; not stored. */
    val asked: MapDetail? = null,
    /** Theme of the example maps; null follows the app. Never stored. */
    val previewDark: Boolean? = null,
    /** Which levels stuttered on this phone. */
    val stutter: MapStutter = MapStutter(),
) {
    val isAutomatic: Boolean get() = choice == MapDetailChoice.AUTO

    /** The level the maps use now. */
    val saved: MapDetail? get() = choice?.let { advice?.levelOf(it) }

    /** The level the page shows. */
    val shown: MapDetail? get() = asked ?: saved

    /** What was seen on this phone beats what its memory suggests; null when neither is known. */
    fun signOf(detail: MapDetail): MapDetailSign? = when {
        detail in stutter.seen -> MapDetailSign.STUTTERED
        else -> advice?.isSuited(detail)?.let { if (it) MapDetailSign.SUITED else MapDetailSign.HEAVY }
    }

    /** Whether to ask before [detail] is stored. */
    fun isWorthAsking(detail: MapDetail): Boolean = advice?.isSuited(detail) == false || stutter.isWorthAsking(detail)

    fun isPreviewDark(isAppDark: Boolean): Boolean = previewDark ?: isAppDark
}

sealed interface MapDetailUiEvent {
    data class Automatic(val isOn: Boolean) : MapDetailUiEvent

    data class Pick(val detail: MapDetail) : MapDetailUiEvent

    data object ConfirmPick : MapDetailUiEvent

    data object DismissPick : MapDetailUiEvent

    data class PreviewTheme(val isDark: Boolean) : MapDetailUiEvent

    /** The page is in front again: battery saver may have changed. */
    data object Resumed : MapDetailUiEvent
}

/** Settings → Map → Map detail (T27.7): how much the maps name, with an example of each level. */
class MapDetailViewModel(
    observeSettings: ObserveRideSettingsUseCase,
    private val getAdvice: GetMapDetailAdviceUseCase,
    private val setDetail: SetMapDetailUseCase,
    observeStutter: ObserveMapStutterUseCase,
    private val logger: Logger,
) : UdfViewModel<MapDetailUiState, MapDetailUiEvent, NoEffect>(MapDetailUiState()) {
    /** The last tap, waiting for the save before it; a newer tap replaces it. Main thread only, as [isSaving]. */
    private var waiting: (suspend () -> MapDetailChoice)? = null
    private var isSaving = false

    /** What the database holds. */
    private var stored = MapDetailChoice.DEFAULT

    init {
        viewModelScope.launch {
            stored = observeSettings().first().mapDetail
            updateState { copy(choice = stored) }
        }
        viewModelScope.launch { refreshAdvice() }
        viewModelScope.launch { observeStutter().collect { updateState { copy(stutter = it) } } }
    }

    override fun onEvent(event: MapDetailUiEvent) {
        when (event) {
            is MapDetailUiEvent.Automatic -> setAutomatic(event.isOn)
            is MapDetailUiEvent.Pick -> pick(event.detail)
            MapDetailUiEvent.ConfirmPick -> currentState.asked?.let { save(MapDetailChoice.of(it)) }
            MapDetailUiEvent.DismissPick -> updateState { copy(asked = null) }
            is MapDetailUiEvent.PreviewTheme -> updateState { copy(previewDark = event.isDark) }
            MapDetailUiEvent.Resumed -> viewModelScope.launch { refreshAdvice() }
        }
    }

    /** Off keeps the level in effect, asked again because battery saver may have changed since the page opened. */
    private fun setAutomatic(isOn: Boolean) {
        if (isOn) return save(MapDetailChoice.AUTO)
        val saved = currentState.saved
        if (saved != null && currentState.isAutomatic) {
            save(MapDetailChoice.of(saved)) { MapDetailChoice.of(refreshAdvice().levelOf(MapDetailChoice.AUTO)) }
        }
    }

    private fun pick(detail: MapDetail) {
        if (currentState.isWorthAsking(detail) && detail != currentState.saved) {
            updateState { copy(asked = detail) }
        } else {
            save(MapDetailChoice.of(detail))
        }
    }

    /** Shows [shown] at once and stores what [choose] gives. */
    private fun save(shown: MapDetailChoice, choose: suspend () -> MapDetailChoice = { shown }) {
        updateState { copy(choice = shown, asked = null) }
        waiting = choose
        // Undispatched and not cancellable: an accepted tap is stored, also when the page closes right after it.
        if (!isSaving) {
            viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                withContext(NonCancellable) { storeWaiting() }
            }
        }
    }

    /** One after the other, so the last tap is what stays. The page then shows what is stored, unless a tap waits. */
    private suspend fun storeWaiting() {
        isSaving = true
        try {
            while (true) {
                val choose = waiting ?: break
                waiting = null
                runCatchingCancellable {
                    choose().also { setDetail(it, currentState.advice?.levelOf(it) ?: it.detail) }
                }
                    .onSuccess { stored = it }
                    .onFailure { logger.error(TAG, it) { "Map detail not saved" } }
                if (waiting == null) updateState { copy(choice = stored) }
            }
        } finally {
            isSaving = false
        }
    }

    /** A failed reading keeps the last one: the memory of a phone does not change. */
    private suspend fun refreshAdvice(): MapDetailAdvice {
        val read = getAdvice()
        val advice = currentState.advice.takeIf { read.ramGb == null } ?: read
        updateState { copy(advice = advice) }
        return advice
    }

    private companion object {
        const val TAG = "MapDetail"
    }
}
