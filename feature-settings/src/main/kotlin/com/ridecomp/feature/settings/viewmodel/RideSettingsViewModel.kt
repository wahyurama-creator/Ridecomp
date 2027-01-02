package com.ridecomp.feature.settings.viewmodel

import androidx.lifecycle.viewModelScope
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.ScreenMode
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SaveRideSettingsUseCase
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.coroutines.launch

/** Every change is saved immediately; the screen always shows the stored value. */
sealed interface RideSettingsUiEvent {
    data class AutoPauseEnabled(val isEnabled: Boolean) : RideSettingsUiEvent

    data class AutoPauseDelay(val seconds: Int) : RideSettingsUiEvent

    data class AutoLap(val meters: Double?) : RideSettingsUiEvent

    data class DrinkInterval(val minutes: Int?) : RideSettingsUiEvent

    /** Distance-based alternative to [DrinkInterval] (T21.1); setting either clears the other. */
    data class DrinkIntervalKm(val km: Double?) : RideSettingsUiEvent

    data class EatInterval(val minutes: Int?) : RideSettingsUiEvent

    /** Distance-based alternative to [EatInterval] (T21.1); setting either clears the other. */
    data class EatIntervalKm(val km: Double?) : RideSettingsUiEvent

    data class Screen(val mode: ScreenMode) : RideSettingsUiEvent

    data class AutoDimDelay(val seconds: Int) : RideSettingsUiEvent

    data class BatterySaver(val isEnabled: Boolean) : RideSettingsUiEvent

    data class VolumeButtons(val isEnabled: Boolean) : RideSettingsUiEvent

    data class WidgetLine(val isEnabled: Boolean) : RideSettingsUiEvent

    data class Units(val system: UnitSystem) : RideSettingsUiEvent

    /** Voice announcements every N km/mi; null = off (T7.1). */
    data class VoiceEvery(val units: Int?) : RideSettingsUiEvent

    data class VoiceLaps(val isEnabled: Boolean) : RideSettingsUiEvent

    /** Light reminder on/off (T21.3). */
    data class LightReminderEnabled(val isEnabled: Boolean) : RideSettingsUiEvent

    data class LightReminderMinutes(val minutes: Int) : RideSettingsUiEvent

    /** Forecast before a ride (T26.1). */
    data class WeatherEnabled(val isEnabled: Boolean) : RideSettingsUiEvent

    /** Planned hours of a long ride (T28.1); null = off. */
    data class LongRide(val hours: Int?) : RideSettingsUiEvent
}

class RideSettingsViewModel(
    private val observeSettings: ObserveRideSettingsUseCase,
    private val saveSettings: SaveRideSettingsUseCase,
) : UdfViewModel<RideSettings, RideSettingsUiEvent, NoEffect>(RideSettings()) {
    init {
        viewModelScope.launch { observeSettings().collect { stored -> updateState { stored } } }
    }

    @Suppress("CyclomaticComplexMethod") // One branch per event, exhaustive so no event is missed.
    override fun onEvent(event: RideSettingsUiEvent) {
        val updated = when (event) {
            is RideSettingsUiEvent.AutoPauseEnabled -> currentState.copy(isAutoPauseEnabled = event.isEnabled)
            is RideSettingsUiEvent.AutoPauseDelay -> currentState.copy(autoPauseDelayS = event.seconds)
            is RideSettingsUiEvent.AutoLap -> currentState.copy(autoLapM = event.meters)
            is RideSettingsUiEvent.DrinkInterval ->
                currentState.copy(drinkIntervalMin = event.minutes, drinkIntervalKm = null)
            is RideSettingsUiEvent.DrinkIntervalKm ->
                currentState.copy(drinkIntervalKm = event.km, drinkIntervalMin = null)
            is RideSettingsUiEvent.EatInterval ->
                currentState.copy(eatIntervalMin = event.minutes, eatIntervalKm = null)
            is RideSettingsUiEvent.EatIntervalKm ->
                currentState.copy(eatIntervalKm = event.km, eatIntervalMin = null)
            is RideSettingsUiEvent.Screen -> currentState.copy(screenMode = event.mode)
            is RideSettingsUiEvent.AutoDimDelay -> currentState.copy(autoDimDelayS = event.seconds)
            is RideSettingsUiEvent.BatterySaver -> currentState.copy(isBatterySaverEnabled = event.isEnabled)
            is RideSettingsUiEvent.VolumeButtons -> currentState.copy(isVolumeButtonsEnabled = event.isEnabled)
            is RideSettingsUiEvent.WidgetLine -> currentState.copy(isWidgetLineEnabled = event.isEnabled)
            is RideSettingsUiEvent.Units -> currentState.copy(unitSystem = event.system)
            is RideSettingsUiEvent.VoiceEvery -> currentState.copy(
                voice = currentState.voice.copy(everyUnits = event.units),
            )
            is RideSettingsUiEvent.VoiceLaps ->
                currentState.copy(voice = currentState.voice.copy(isLapEnabled = event.isEnabled))
            is RideSettingsUiEvent.LightReminderEnabled ->
                currentState.copy(isLightReminderEnabled = event.isEnabled)
            is RideSettingsUiEvent.LightReminderMinutes ->
                currentState.copy(lightReminderMinutesBefore = event.minutes)
            is RideSettingsUiEvent.WeatherEnabled -> currentState.copy(isWeatherEnabled = event.isEnabled)
            is RideSettingsUiEvent.LongRide -> currentState.copy(longRideHours = event.hours)
        }
        updateState { updated }
        viewModelScope.launch { saveSettings(updated) }
    }
}
