package com.ridecomp.feature.ride.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.core.model.ActivityProfile
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.ComponentWear
import com.ridecomp.core.model.Tyre
import com.ridecomp.core.model.defaultWheelMm
import com.ridecomp.core.usecase.BikeField
import com.ridecomp.core.usecase.DeleteBikeUseCase
import com.ridecomp.core.usecase.GetBikeUseCase
import com.ridecomp.core.usecase.ObserveActivityProfilesUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.core.usecase.ObserveBikeDistanceUseCase
import com.ridecomp.core.usecase.ObserveComponentWearUseCase
import com.ridecomp.core.usecase.ReplaceComponentUseCase
import com.ridecomp.core.usecase.SaveBikeUseCase
import com.ridecomp.core.usecase.SelectBikeUseCase
import com.ridecomp.core.util.fold
import com.ridecomp.core.util.toDecimalOrNull
import com.ridecomp.core.util.toPlainString
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Immutable
data class BikesUiState(
    val bikes: ImmutableList<Bike> = persistentListOf(),
    /** Parts that reached their limit, of any bike (T7.3). */
    val dueComponents: ImmutableList<ComponentWear> = persistentListOf(),
    /** For the type name of each bike. */
    val profiles: ImmutableList<ActivityProfile> = persistentListOf(),
    /** The bike preselected for the next ride. */
    val selectedId: Long? = null,
    val isLoaded: Boolean = false,
)

sealed interface BikesUiEvent {
    /** "Use for the next ride". */
    data class Select(val id: Long) : BikesUiEvent
}

/** "My bikes" (D-89): saved once, picked before each ride. */
class BikesViewModel(
    observeBikes: ObserveBikeChoiceUseCase,
    observeProfiles: ObserveActivityProfilesUseCase,
    private val selectBike: SelectBikeUseCase,
    observeWear: ObserveComponentWearUseCase,
) : UdfViewModel<BikesUiState, BikesUiEvent, NoEffect>(BikesUiState()) {
    init {
        viewModelScope.launch {
            combine(observeBikes(), observeProfiles(), observeWear.due()) { choice, profiles, due ->
                BikesUiState(
                    bikes = choice.bikes.toImmutableList(),
                    dueComponents = due.toImmutableList(),
                    profiles = profiles.toImmutableList(),
                    selectedId = choice.selected?.id,
                    isLoaded = true,
                )
            }.collect { state -> updateState { state } }
        }
    }

    override fun onEvent(event: BikesUiEvent) {
        when (event) {
            is BikesUiEvent.Select -> viewModelScope.launch { selectBike(event.id) }
        }
    }
}

/** Which bike the editor opens. */
sealed interface BikeTarget {
    data object New : BikeTarget

    data class Existing(val id: Long) : BikeTarget

    /** Onboarding: the bike created with the app, filled in on first launch. */
    data object First : BikeTarget
}

/** Bike form; numbers stay text until saved so the rider can type freely (like the profile form). */
@Immutable
data class BikeEditorUiState(
    val id: Long = 0,
    val name: String = "",
    /** The bike type (an activity profile). */
    val profileId: Long? = null,
    val weightKg: String = "",
    val wheelCircumferenceMm: String = "",
    /** Null = as the bike type says (T38.5). */
    val tyre: Tyre? = null,
    /** Empty when the rider does not know it. */
    val cdaM2: String = "",
    val profiles: ImmutableList<ActivityProfile> = persistentListOf(),
    val invalidFields: Set<BikeField> = emptySet(),
    /** The last bike cannot be deleted: a ride always has one. */
    val canDelete: Boolean = false,
    val isDeleteAsked: Boolean = false,
    val isLoaded: Boolean = false,
    val isSaving: Boolean = false,
    /** Parts of a saved bike with their distance (T7.3). */
    val components: ImmutableList<ComponentWear> = persistentListOf(),
    /** Total of the finished rides on this bike. */
    val bikeDistanceM: Double = 0.0,
    /** Onboarding: the bike made with the app is set up for the first time, like a new one. */
    val isFirstSetup: Boolean = false,
    /** Confirming "Sudah diganti" on a part's own row before it resets its wear (T22.2). */
    val replaceAskedId: Long? = null,
) {
    val isNew: Boolean get() = id == 0L
}

sealed interface BikeEditorUiEvent {
    data class NameChanged(val name: String) : BikeEditorUiEvent

    data class TypePicked(val profileId: Long) : BikeEditorUiEvent

    data class FieldChanged(val field: BikeField, val text: String) : BikeEditorUiEvent

    /** Wheel size picked from the common sizes list. */
    data class WheelPicked(val circumferenceMm: Int) : BikeEditorUiEvent

    data class TyrePicked(val tyre: Tyre?) : BikeEditorUiEvent

    data object Save : BikeEditorUiEvent

    data object AskDelete : BikeEditorUiEvent

    data object ConfirmDelete : BikeEditorUiEvent

    data object DismissDelete : BikeEditorUiEvent

    /** "Sudah diganti" inline on the part's own row (T22.2): asks before it resets the part's wear. */
    data class AskReplaceComponent(val componentId: Long) : BikeEditorUiEvent

    data object ConfirmReplaceComponent : BikeEditorUiEvent

    data object DismissReplaceComponent : BikeEditorUiEvent
}

sealed interface BikeEditorEffect {
    /** Saved or deleted: close the form. */
    data object Done : BikeEditorEffect
}

/** Use cases of the bike form, grouped to keep the constructor short (KT-05). */
data class BikeEditorUseCases(
    val getBike: GetBikeUseCase,
    val observeBikes: ObserveBikeChoiceUseCase,
    val observeProfiles: ObserveActivityProfilesUseCase,
    val save: SaveBikeUseCase,
    val delete: DeleteBikeUseCase,
    val observeWear: ObserveComponentWearUseCase,
    val observeDistance: ObserveBikeDistanceUseCase,
    val replaceComponent: ReplaceComponentUseCase,
)

/** Adds or edits one bike: name, type, weight and wheel size (D-89). */
class BikeEditorViewModel(private val target: BikeTarget, private val useCases: BikeEditorUseCases) :
    UdfViewModel<BikeEditorUiState, BikeEditorUiEvent, BikeEditorEffect>(BikeEditorUiState()) {
    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val profiles = useCases.observeProfiles().first()
        val bikes = useCases.observeBikes().first().bikes
        val bike = when (target) {
            BikeTarget.New -> null
            is BikeTarget.Existing -> useCases.getBike(target.id)
            BikeTarget.First -> bikes.firstOrNull()
        }
        // A new bike, or one whose custom type was deleted, starts as the first type (Road).
        val profileId = bike?.profileId?.takeIf { id -> profiles.any { it.id == id } } ?: profiles.firstOrNull()?.id
        val wheelMm = bike?.wheelCircumferenceMm ?: ProfileDefaults.WHEEL_CIRCUMFERENCE_MM
        updateState {
            BikeEditorUiState(
                id = bike?.id ?: 0,
                name = bike?.name.orEmpty(),
                profileId = profileId,
                weightKg = (bike?.weightKg ?: ProfileDefaults.BIKE_WEIGHT_KG).toPlainString(),
                wheelCircumferenceMm = wheelMm.toString(),
                tyre = bike?.tyre,
                cdaM2 = bike?.cdaM2?.toPlainString().orEmpty(),
                profiles = profiles.toImmutableList(),
                canDelete = bike != null && bikes.size > 1,
                isLoaded = true,
                isFirstSetup = target == BikeTarget.First,
            )
        }
        bike?.let { observeParts(it.id) }
    }

    private fun observeParts(bikeId: Long) {
        viewModelScope.launch {
            useCases.observeWear(bikeId).collect { parts -> updateState { copy(components = parts.toImmutableList()) } }
        }
        viewModelScope.launch {
            useCases.observeDistance(bikeId).collect { distance -> updateState { copy(bikeDistanceM = distance) } }
        }
    }

    override fun onEvent(event: BikeEditorUiEvent) {
        when (event) {
            is BikeEditorUiEvent.NameChanged -> updateState { copy(name = event.name) }
            is BikeEditorUiEvent.TypePicked -> updateState { withType(event.profileId) }
            is BikeEditorUiEvent.FieldChanged -> updateState { withField(event.field, event.text) }
            is BikeEditorUiEvent.WheelPicked ->
                updateState { withField(BikeField.WHEEL_CIRCUMFERENCE, event.circumferenceMm.toString()) }
            is BikeEditorUiEvent.TyrePicked -> updateState { copy(tyre = event.tyre) }
            BikeEditorUiEvent.Save -> save()
            BikeEditorUiEvent.AskDelete -> if (currentState.canDelete) updateState { copy(isDeleteAsked = true) }
            BikeEditorUiEvent.DismissDelete -> updateState { copy(isDeleteAsked = false) }
            BikeEditorUiEvent.ConfirmDelete -> delete()
            is BikeEditorUiEvent.AskReplaceComponent -> updateState { copy(replaceAskedId = event.componentId) }
            BikeEditorUiEvent.DismissReplaceComponent -> updateState { copy(replaceAskedId = null) }
            BikeEditorUiEvent.ConfirmReplaceComponent -> replaceComponent()
        }
    }

    private fun replaceComponent() {
        val id = currentState.replaceAskedId ?: return
        updateState { copy(replaceAskedId = null) }
        viewModelScope.launch { useCases.replaceComponent(id) }
    }

    private fun save() {
        val state = currentState
        if (state.isSaving) return
        val weight = state.weightKg.toDecimalOrNull()
        val wheel = state.wheelCircumferenceMm.trim().toIntOrNull()
        val cda = state.cdaM2.trim().takeIf { it.isNotEmpty() }?.let { it.toDecimalOrNull() ?: Double.NaN }
        val bike = if (weight != null && wheel != null && state.profileId != null) {
            Bike(state.id, state.name, state.profileId, weight, wheel, state.tyre, cda)
        } else {
            null
        }
        if (bike == null) {
            updateState {
                copy(
                    invalidFields = buildSet {
                        if (weight == null) add(BikeField.WEIGHT)
                        if (wheel == null) add(BikeField.WHEEL_CIRCUMFERENCE)
                    },
                )
            }
            return
        }
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            useCases.save(bike).fold(
                onSuccess = {
                    updateState { copy(isSaving = false, invalidFields = emptySet()) }
                    sendEffect(BikeEditorEffect.Done)
                },
                onFailure = { error -> updateState { copy(isSaving = false, invalidFields = error.fields) } },
            )
        }
    }

    private fun delete() {
        updateState { copy(isDeleteAsked = false) }
        viewModelScope.launch {
            if (useCases.delete(currentState.id)) sendEffect(BikeEditorEffect.Done)
        }
    }
}

/**
 * A new bike, or the first bike during onboarding, still on the previous type's default wheel takes the new
 * type's one (a folding bike gets 20", D-102); a wheel the rider typed or picked is kept.
 */
private fun BikeEditorUiState.withType(newProfileId: Long): BikeEditorUiState {
    val previousDefault = (profiles.firstOrNull { it.id == profileId }?.kind ?: ActivityKind.ROAD).defaultWheelMm()
    val newDefault = profiles.firstOrNull { it.id == newProfileId }?.kind?.defaultWheelMm()
    val isUntouched = (isNew || isFirstSetup) && wheelCircumferenceMm.trim().toIntOrNull() == previousDefault
    val wheel = if (isUntouched && newDefault != null) newDefault.toString() else wheelCircumferenceMm
    return copy(profileId = newProfileId, wheelCircumferenceMm = wheel)
}

private fun BikeEditorUiState.withField(field: BikeField, text: String): BikeEditorUiState {
    val cleared = copy(invalidFields = invalidFields - field)
    return when (field) {
        BikeField.WEIGHT -> cleared.copy(weightKg = text)
        BikeField.WHEEL_CIRCUMFERENCE -> cleared.copy(wheelCircumferenceMm = text)
        BikeField.CDA -> cleared.copy(cdaM2 = text)
    }
}
