package com.ridecomp.feature.settings.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.usecase.GetMapDetailAdviceUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Immutable
data class MapDetailUiState(
    /** What is stored; null until read. */
    val choice: MapDetailChoice? = null,
    /** What this phone can handle; null until read. */
    val advice: MapDetailAdvice? = null,
    /** A level that is heavy for this phone, shown while the rider is asked about it; not stored. */
    val asked: MapDetail? = null,
    /** Theme of the example maps; null follows the app. Never stored. */
    val previewDark: Boolean? = null,
) {
    val isAutomatic: Boolean get() = choice == MapDetailChoice.AUTO

    /** The level the maps use now. */
    val saved: MapDetail? get() = choice?.let { advice?.levelOf(it) }

    /** The level the page shows. */
    val shown: MapDetail? get() = asked ?: saved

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
) : UdfViewModel<MapDetailUiState, MapDetailUiEvent, NoEffect>(MapDetailUiState()) {
    /** Stored one after the other, skipping what a later tap replaced: the last tap is what stays. */
    private val unsaved = Channel<MapDetailChoice>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            val stored = observeSettings().first().mapDetail
            updateState { copy(choice = stored) }
        }
        viewModelScope.launch { for (choice in unsaved) setDetail(choice) }
        refreshAdvice()
    }

    override fun onEvent(event: MapDetailUiEvent) {
        when (event) {
            is MapDetailUiEvent.Automatic -> setAutomatic(event.isOn)
            is MapDetailUiEvent.Pick -> pick(event.detail)
            MapDetailUiEvent.ConfirmPick -> currentState.asked?.let { save(MapDetailChoice.of(it)) }
            MapDetailUiEvent.DismissPick -> updateState { copy(asked = null) }
            is MapDetailUiEvent.PreviewTheme -> updateState { copy(previewDark = event.isDark) }
            MapDetailUiEvent.Resumed -> refreshAdvice()
        }
    }

    /** Off keeps the level in effect. */
    private fun setAutomatic(isOn: Boolean) {
        val choice = if (isOn) MapDetailChoice.AUTO else currentState.saved?.let(MapDetailChoice::of)
        choice?.let(::save)
    }

    private fun pick(detail: MapDetail) {
        val isHeavy = currentState.advice?.isSuited(detail) == false
        if (isHeavy && detail != currentState.saved) {
            updateState { copy(asked = detail) }
        } else {
            save(MapDetailChoice.of(detail))
        }
    }

    private fun save(choice: MapDetailChoice) {
        updateState { copy(choice = choice, asked = null) }
        unsaved.trySend(choice)
    }

    private fun refreshAdvice() {
        viewModelScope.launch {
            val advice = getAdvice()
            updateState { copy(advice = advice) }
        }
    }
}
