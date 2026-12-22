package com.ridecomp.feature.training.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.config.WorkoutDefaults
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutIssue
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.model.WorkoutTotals
import com.ridecomp.core.usecase.BuiltInWorkouts
import com.ridecomp.core.usecase.DeleteWorkoutUseCase
import com.ridecomp.core.usecase.GetWorkoutUseCase
import com.ridecomp.core.usecase.ListZoneTargetsUseCase
import com.ridecomp.core.usecase.ObserveProfileUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.PrepareWorkoutUseCase
import com.ridecomp.core.usecase.SaveWorkoutUseCase
import com.ridecomp.core.usecase.StepRef
import com.ridecomp.core.usecase.SummarizeWorkoutUseCase
import com.ridecomp.core.usecase.WorkoutEditing
import com.ridecomp.core.usecase.ZoneTargets
import com.ridecomp.core.usecase.moved
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.fold
import com.ridecomp.feature.training.model.StepDraft
import com.ridecomp.feature.training.model.findErrors
import com.ridecomp.feature.training.model.toStep
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** What the editor opens: a saved workout, a copy of a template (named [templateName]), or a new one. */
data class WorkoutEditorArgs(
    val workoutId: Long? = null,
    val template: BuiltInWorkout? = null,
    val templateName: String = "",
)

/** The step sheet: [ref] null = a step being added. */
@Immutable
data class StepEditing(val ref: StepRef?, val draft: StepDraft, val canJoinBlock: Boolean = false)

enum class WorkoutDialog { DISCARD, DELETE }

@Immutable
data class WorkoutEditorUiState(
    val id: Long = 0,
    val name: String = "",
    val items: ImmutableList<WorkoutItem> = persistentListOf(),
    val editing: StepEditing? = null,
    val issues: Set<WorkoutIssue> = emptySet(),
    val dialog: WorkoutDialog? = null,
    val totals: WorkoutTotals = WorkoutTotals(durationS = 0, distanceM = 0.0, stepCount = 0),
    val zones: ZoneReference = ZoneReference(),
    val zoneTargets: ZoneTargets = ZoneTargets(),
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** Differs from what was opened: leaving asks first. */
    val isChanged: Boolean = false,
    /** Saving or deleting: nothing may change until the editor closes. */
    val isBusy: Boolean = false,
    val isLoaded: Boolean = false,
) {
    val isSaved: Boolean get() = id != 0L
}

sealed interface WorkoutEditorUiEvent {
    data class NameChanged(val name: String) : WorkoutEditorUiEvent

    data object AddStep : WorkoutEditorUiEvent

    data class EditStep(val ref: StepRef) : WorkoutEditorUiEvent

    data object Save : WorkoutEditorUiEvent

    /** Ride this workout; what changed is saved first (T23.3b). */
    data object Ride : WorkoutEditorUiEvent

    data object AskDelete : WorkoutEditorUiEvent

    data object Back : WorkoutEditorUiEvent

    data object ConfirmDialog : WorkoutEditorUiEvent

    data object DismissDialog : WorkoutEditorUiEvent
}

/** Events that rearrange the list itself. */
sealed interface WorkoutListUiEvent : WorkoutEditorUiEvent {
    data class MoveItem(val from: Int, val to: Int) : WorkoutListUiEvent

    data class MoveStepInBlock(val item: Int, val from: Int, val to: Int) : WorkoutListUiEvent

    data class ChangeRepeat(val item: Int, val delta: Int) : WorkoutListUiEvent

    data object AddBlock : WorkoutListUiEvent
}

/** Events of the step sheet. */
sealed interface StepSheetUiEvent : WorkoutEditorUiEvent {
    data class DraftChanged(val draft: StepDraft) : StepSheetUiEvent

    data object SaveStep : StepSheetUiEvent

    data object DeleteStep : StepSheetUiEvent

    data object JoinBlock : StepSheetUiEvent

    data object LeaveBlock : StepSheetUiEvent

    data object Dismiss : StepSheetUiEvent
}

sealed interface WorkoutEditorEffect {
    data object Close : WorkoutEditorEffect

    data class Ride(val workoutId: Long) : WorkoutEditorEffect
}

/** Use cases of the editor, grouped to keep the constructor short (KT-05). */
data class WorkoutEditorUseCases(
    val get: GetWorkoutUseCase,
    val save: SaveWorkoutUseCase,
    val prepare: PrepareWorkoutUseCase,
    val delete: DeleteWorkoutUseCase,
    val observeProfile: ObserveProfileUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
)

/** Use cases that turn the workout into what the editor shows. */
data class WorkoutDisplayUseCases(val summarize: SummarizeWorkoutUseCase, val listZoneTargets: ListZoneTargetsUseCase)

/** Workout editor (T23.2b, mockups 8.2 and 8.3): name, steps and repeat blocks in order, one step at a time. */
class WorkoutEditorViewModel(
    private val args: WorkoutEditorArgs,
    private val useCases: WorkoutEditorUseCases,
    private val display: WorkoutDisplayUseCases,
) : UdfViewModel<WorkoutEditorUiState, WorkoutEditorUiEvent, WorkoutEditorEffect>(WorkoutEditorUiState()) {
    private var opened = Workout(name = "", items = emptyList())
    private var isClosed = false

    init {
        viewModelScope.launch {
            // Kept up to date: the sheet sends the rider to the profile to fill in FTP or HR max.
            combine(useCases.observeProfile(), useCases.observeSettings()) { profile, settings ->
                ZoneReference.of(profile) to settings.unitSystem
            }.collect { (zones, units) ->
                val targets = display.listZoneTargets(zones.hrMaxBpm, zones.ftpW)
                updateState { copy(zones = zones, zoneTargets = targets, unitSystem = units) }
                if (!currentState.isLoaded) load(zones)
            }
        }
    }

    private suspend fun load(zones: ZoneReference) {
        val workout = open(zones)
        if (workout == null) {
            close()
            return
        }
        opened = workout
        updateState {
            copy(
                id = workout.id,
                name = workout.name,
                items = workout.items.toImmutableList(),
                totals = display.summarize(workout).totals,
                isLoaded = true,
            )
        }
    }

    /** Null when the workout to edit no longer exists. */
    private suspend fun open(zones: ZoneReference): Workout? = when {
        args.workoutId != null -> useCases.get(args.workoutId)
        args.template != null ->
            BuiltInWorkouts.workout(args.template, zones.hrMaxBpm, zones.ftpW).copy(name = args.templateName)
        else -> opened
    }

    /** Nothing while saving, deleting or after closing; while loading only leaving. */
    private fun canHandle(event: WorkoutEditorUiEvent): Boolean =
        !isClosed && !currentState.isBusy && (currentState.isLoaded || event == WorkoutEditorUiEvent.Back)

    override fun onEvent(event: WorkoutEditorUiEvent) {
        if (!canHandle(event)) return
        when (event) {
            is StepSheetUiEvent -> onSheetEvent(event)
            is WorkoutEditorUiEvent.NameChanged ->
                change { copy(name = event.name.take(WorkoutConfig.MAX_NAME_LENGTH)) }
            is WorkoutListUiEvent -> changeItems { rearrange(it, event) }
            WorkoutEditorUiEvent.AddStep -> updateState { copy(editing = StepEditing(null, StepDraft.NEW)) }
            is WorkoutEditorUiEvent.EditStep -> editStep(event.ref)
            WorkoutEditorUiEvent.Save -> store({ useCases.save(it) }) { close() }
            WorkoutEditorUiEvent.Ride -> ride()
            WorkoutEditorUiEvent.AskDelete ->
                if (currentState.isSaved) updateState { copy(dialog = WorkoutDialog.DELETE) }
            WorkoutEditorUiEvent.Back -> back()
            WorkoutEditorUiEvent.ConfirmDialog -> confirmDialog()
            WorkoutEditorUiEvent.DismissDialog -> updateState { copy(dialog = null) }
        }
    }

    private fun rearrange(items: List<WorkoutItem>, event: WorkoutListUiEvent): List<WorkoutItem> = when (event) {
        is WorkoutListUiEvent.MoveItem -> items.moved(event.from, event.to)
        is WorkoutListUiEvent.MoveStepInBlock ->
            WorkoutEditing.moveStepInBlock(items, event.item, event.from, event.to)
        is WorkoutListUiEvent.ChangeRepeat -> WorkoutEditing.changeRepeat(items, event.item, event.delta)
        WorkoutListUiEvent.AddBlock -> items + NEW_BLOCK
    }

    private fun onSheetEvent(event: StepSheetUiEvent) {
        val editing = currentState.editing ?: return
        val ref = editing.ref
        when (event) {
            is StepSheetUiEvent.DraftChanged ->
                updateState { copy(editing = editing.copy(draft = event.draft.copy(errors = emptySet()))) }
            StepSheetUiEvent.SaveStep -> saveStep(editing)
            StepSheetUiEvent.DeleteStep -> closeSheet { if (ref == null) it else WorkoutEditing.removeStep(it, ref) }
            StepSheetUiEvent.JoinBlock -> moveEditedStep(editing, WorkoutEditing::joinBlock)
            StepSheetUiEvent.LeaveBlock -> moveEditedStep(editing, WorkoutEditing::leaveBlock)
            StepSheetUiEvent.Dismiss -> updateState { copy(editing = null) }
        }
    }

    private fun editStep(ref: StepRef) {
        val items = currentState.items
        val step = WorkoutEditing.stepAt(items, ref) ?: return
        updateState {
            copy(editing = StepEditing(ref, StepDraft.of(step, unitSystem), WorkoutEditing.canJoinBlock(items, ref)))
        }
    }

    private fun saveStep(editing: StepEditing) {
        val step = validStep(editing) ?: return
        closeSheet { items ->
            editing.ref?.let { WorkoutEditing.replaceStep(items, it, step) } ?: (items + WorkoutItem.Single(step))
        }
    }

    /** Joining or leaving a block also keeps what was typed in the sheet. */
    private fun moveEditedStep(editing: StepEditing, move: (List<WorkoutItem>, StepRef) -> List<WorkoutItem>) {
        val ref = editing.ref ?: return
        val step = validStep(editing) ?: return
        closeSheet { move(WorkoutEditing.replaceStep(it, ref, step), ref) }
    }

    /** The typed step, or null after showing what is wrong with it. */
    private fun validStep(editing: StepEditing): WorkoutStep? {
        val units = currentState.unitSystem
        val step = editing.draft.toStep(units)
        if (step == null) {
            updateState {
                copy(editing = editing.copy(draft = editing.draft.copy(errors = editing.draft.findErrors(units))))
            }
        }
        return step
    }

    private fun closeSheet(transform: (List<WorkoutItem>) -> List<WorkoutItem>) {
        updateState { copy(editing = null) }
        changeItems(transform)
    }

    private fun changeItems(transform: (List<WorkoutItem>) -> List<WorkoutItem>) = change {
        val changed = transform(items)
        copy(items = changed.toImmutableList(), totals = display.summarize(Workout(id, name, changed)).totals)
    }

    private fun change(reducer: WorkoutEditorUiState.() -> WorkoutEditorUiState) = updateState {
        val next = reducer()
        next.copy(isChanged = next.name != opened.name || next.items != opened.items, issues = emptySet())
    }

    private fun ride() {
        val leave = { id: Long -> close(WorkoutEditorEffect.Ride(id)) }
        if (currentState.isSaved && !currentState.isChanged) {
            leave(currentState.id)
        } else {
            store({ useCases.prepare(it) }, leave)
        }
    }

    /** Writes the workout with [write], then goes on with its id, or shows what is wrong with it. */
    private fun store(write: suspend (Workout) -> Outcome<Long, Set<WorkoutIssue>>, onStored: (Long) -> Unit) {
        val workout = with(currentState) { Workout(id, name, items) }
        updateState { copy(isBusy = true) }
        viewModelScope.launch {
            write(workout).fold(
                onSuccess = onStored,
                onFailure = { issues -> updateState { copy(issues = issues, isBusy = false) } },
            )
        }
    }

    private fun back() {
        if (currentState.isChanged) {
            updateState { copy(dialog = WorkoutDialog.DISCARD) }
        } else {
            close()
        }
    }

    /** Once only: a second quick tap must not also leave the workout list behind the editor. */
    private fun close(effect: WorkoutEditorEffect = WorkoutEditorEffect.Close) {
        if (isClosed) return
        isClosed = true
        sendEffect(effect)
    }

    private fun confirmDialog() {
        val dialog = currentState.dialog ?: return
        updateState { copy(dialog = null, isBusy = true) }
        viewModelScope.launch {
            if (dialog == WorkoutDialog.DELETE) useCases.delete(currentState.id)
            close()
        }
    }

    private companion object {
        val NEW_BLOCK = WorkoutItem.Repeat(
            WorkoutDefaults.REPEAT_COUNT,
            listOf(
                WorkoutStep(StepKind.WORK, StepEnd.Time(WorkoutDefaults.STEP_DURATION_S), StepTarget.None),
                WorkoutStep(StepKind.RECOVERY, StepEnd.Time(WorkoutDefaults.RECOVERY_DURATION_S), StepTarget.None),
            ),
        )
    }
}
