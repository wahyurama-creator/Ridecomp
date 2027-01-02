package com.ridecomp.feature.history.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.model.Bike
import com.ridecomp.core.repository.RideEdit
import com.ridecomp.core.usecase.EditRideUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Immutable
data class EditRideUiState(
    /** What the page shows; null while loading. */
    val edit: RideEdit? = null,
    /** What is stored. */
    val saved: RideEdit? = null,
    val startedAtMs: Long = 0,
    val bikes: ImmutableList<Bike> = persistentListOf(),
    val isSaving: Boolean = false,
    val isLeaveAsked: Boolean = false,
) {
    val isTitleMissing: Boolean get() = edit?.name?.isBlank() == true

    val canSave: Boolean get() = edit != null && !isTitleMissing && !isSaving
}

sealed interface EditRideUiEvent {
    data class TitleChanged(val title: String) : EditRideUiEvent

    data class BikePicked(val bikeId: Long) : EditRideUiEvent

    data class NoteChanged(val note: String) : EditRideUiEvent

    data object Save : EditRideUiEvent

    data object Back : EditRideUiEvent

    /** "Lanjut mengubah". */
    data object Stay : EditRideUiEvent

    /** "Buang", confirmed. */
    data object Leave : EditRideUiEvent
}

sealed interface EditRideEffect {
    data object Close : EditRideEffect
}

/** Title, bike and note of a saved ride (T10.32). */
class EditRideViewModel(
    private val activityId: Long,
    observeActivity: ObserveActivityUseCase,
    observeBikes: ObserveBikeChoiceUseCase,
    private val editRide: EditRideUseCase,
) : UdfViewModel<EditRideUiState, EditRideUiEvent, EditRideEffect>(EditRideUiState()) {
    init {
        viewModelScope.launch {
            val ride = observeActivity(activityId).first()
            if (ride == null) {
                sendEffect(EditRideEffect.Close)
                return@launch
            }
            val saved = RideEdit(ride.name, ride.bikeId, ride.note)
            val bikes = observeBikes().first().bikes.toImmutableList()
            updateState { copy(edit = saved, saved = saved, startedAtMs = ride.startedAtMs, bikes = bikes) }
        }
    }

    override fun onEvent(event: EditRideUiEvent) {
        when (event) {
            is EditRideUiEvent.TitleChanged ->
                change { copy(name = event.title.take(ActivityConfig.MAX_NAME_LENGTH)) }
            is EditRideUiEvent.BikePicked -> change { copy(bikeId = event.bikeId) }
            is EditRideUiEvent.NoteChanged -> change { copy(note = event.note.take(ActivityConfig.MAX_NOTE_LENGTH)) }
            EditRideUiEvent.Save -> save()
            EditRideUiEvent.Back -> back()
            EditRideUiEvent.Stay -> updateState { copy(isLeaveAsked = false) }
            EditRideUiEvent.Leave -> sendEffect(EditRideEffect.Close)
        }
    }

    private fun change(change: RideEdit.() -> RideEdit) {
        updateState { copy(edit = edit?.change()) }
    }

    private fun save() {
        val edit = currentState.edit?.takeIf { currentState.canSave } ?: return
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            editRide(activityId, edit)
            sendEffect(EditRideEffect.Close)
        }
    }

    private fun back() {
        when {
            currentState.isSaving -> Unit
            currentState.edit != currentState.saved -> updateState { copy(isLeaveAsked = true) }
            else -> sendEffect(EditRideEffect.Close)
        }
    }
}
