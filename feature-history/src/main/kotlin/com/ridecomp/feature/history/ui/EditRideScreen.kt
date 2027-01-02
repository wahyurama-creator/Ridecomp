package com.ridecomp.feature.history.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.model.Bike
import com.ridecomp.core.repository.RideEdit
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.EditRideEffect
import com.ridecomp.feature.history.viewmodel.EditRideUiEvent
import com.ridecomp.feature.history.viewmodel.EditRideUiState
import com.ridecomp.feature.history.viewmodel.EditRideViewModel
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceRow
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** "Ubah ride" (T10.32), from the pencil on the ride's page. */
@Composable
fun EditRideRoute(
    activityId: Long,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditRideViewModel = koinViewModel { parametersOf(activityId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            EditRideEffect.Close -> onClose()
        }
    }
    BackHandler { viewModel.onEvent(EditRideUiEvent.Back) }
    EditRideScreen(state, viewModel::onEvent, modifier)
}

@Composable
fun EditRideScreen(state: EditRideUiState, onEvent: (EditRideUiEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.edit_ride_title),
        subtitle = state.edit?.let { rideStartLabel(state.startedAtMs) },
        onBack = { onEvent(EditRideUiEvent.Back) },
        backLabel = stringResource(R.string.detail_back),
    ) {
        val edit = state.edit ?: return@ScreenScaffold
        BoxWithConstraints(modifier = Modifier.fillMaxSize().imePadding()) {
            // "Simpan" stays at the bottom while there is room, and scrolls along when the keyboard leaves too little.
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
                    .padding(bottom = RideCompDimens.screenPaddingBottom),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.padding(bottom = RideCompDimens.blockGap),
                    verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
                ) {
                    Fields(edit, state, onEvent)
                }
                BigButton(
                    text = stringResource(R.string.edit_ride_save),
                    onClick = { onEvent(EditRideUiEvent.Save) },
                    isEnabled = state.canSave,
                    size = BigButtonSize.SECONDARY,
                )
            }
        }
    }
    if (state.isLeaveAsked) {
        ConfirmDialog(
            title = stringResource(R.string.edit_ride_leave_title),
            message = stringResource(R.string.edit_ride_leave_message),
            confirmLabel = stringResource(R.string.edit_ride_leave),
            dismissLabel = stringResource(R.string.edit_ride_stay),
            onConfirm = { onEvent(EditRideUiEvent.Leave) },
            onDismiss = { onEvent(EditRideUiEvent.Stay) },
        )
    }
}

@Composable
private fun Fields(edit: RideEdit, state: EditRideUiState, onEvent: (EditRideUiEvent) -> Unit) {
    RideCompTextField(
        label = stringResource(R.string.edit_ride_name),
        value = edit.name,
        onValueChange = { onEvent(EditRideUiEvent.TitleChanged(it)) },
        error = stringResource(R.string.edit_ride_name_missing).takeIf { state.isTitleMissing },
    )
    ListCard {
        ChoiceRow(
            title = stringResource(R.string.edit_ride_bike),
            choices = state.bikes.map { Choice<Long?>(it.id, it.displayName()) }.toImmutableList(),
            selected = edit.bikeId,
            onSelect = { bikeId -> bikeId?.let { onEvent(EditRideUiEvent.BikePicked(it)) } },
            hasDivider = false,
            description = stringResource(R.string.edit_ride_bike_text),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        RideCompTextField(
            label = stringResource(R.string.edit_ride_note),
            value = edit.note,
            onValueChange = { onEvent(EditRideUiEvent.NoteChanged(it)) },
            placeholder = stringResource(R.string.edit_ride_note_placeholder),
            minLines = NOTE_LINES,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            val style = RideCompTheme.typography.caption
            val color = RideCompTheme.colors.textSecondary
            Text(stringResource(R.string.edit_ride_note_text), Modifier.weight(1f), color, style = style)
            Text(
                stringResource(R.string.edit_ride_note_length, edit.note.length, ActivityConfig.MAX_NOTE_LENGTH),
                color = color,
                style = style,
            )
        }
    }
}

/** The bike made at the first start has no name of its own. */
@Composable
internal fun Bike.displayName(): String = name.ifBlank { stringResource(R.string.badge_name_my_bike) }

private const val NOTE_LINES = 4

@ThemePreviews
@Composable
private fun EditRidePreview() {
    RideCompPreview {
        EditRideScreen(
            state = EditRideUiState(
                edit = RideEdit("Gombel bareng tim", bikeId = 1, note = "Rem belakang bunyi."),
                bikes = persistentListOf(Bike(id = 1, name = "Strattos", profileId = 1)),
            ),
            onEvent = {},
        )
    }
}
