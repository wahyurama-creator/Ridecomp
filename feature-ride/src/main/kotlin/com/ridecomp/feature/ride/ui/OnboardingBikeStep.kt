package com.ridecomp.feature.ride.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.core.model.BuiltInProfiles
import com.ridecomp.core.usecase.BikeLimits
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.model.displayName
import com.ridecomp.feature.ride.model.labelRes
import com.ridecomp.feature.ride.ui.component.BikeArt
import com.ridecomp.feature.ride.viewmodel.BikeEditorEffect
import com.ridecomp.feature.ride.viewmodel.BikeEditorUiEvent
import com.ridecomp.feature.ride.viewmodel.BikeEditorUiState
import com.ridecomp.feature.ride.viewmodel.BikeEditorViewModel
import com.ridecomp.feature.ride.viewmodel.BikeTarget
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceChips
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.component.SetupStep
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** The first bike (D-89), a step of onboarding; the app puts it between the steps of :feature-settings. */
@Composable
fun OnboardingBikeStep(
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BikeEditorViewModel = koinViewModel(key = BikeTarget.First.toString()) {
        parametersOf(BikeTarget.First)
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            BikeEditorEffect.Done -> onSaved()
        }
    }
    BikeStep(state, viewModel::onEvent, modifier)
}

@Composable
private fun BikeStep(state: BikeEditorUiState, onEvent: (BikeEditorUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val kind = state.profiles.firstOrNull { it.id == state.profileId }?.kind ?: ActivityKind.ROAD
    SetupStep(
        title = stringResource(R.string.bike_step_title),
        text = stringResource(R.string.bike_step_text),
        buttonText = stringResource(R.string.bike_step_next),
        onButton = { onEvent(BikeEditorUiEvent.Save) },
        isButtonEnabled = state.isLoaded && !state.isSaving,
        modifier = modifier,
        art = { BikeArt(kind, description = stringResource(kind.labelRes())) },
    ) {
        state.profileId?.let { selected ->
            ChoiceChips(
                label = stringResource(R.string.bike_type),
                choices = state.profiles.map { Choice(it.id, it.displayName()) }.toImmutableList(),
                selected = selected,
                onSelect = { onEvent(BikeEditorUiEvent.TypePicked(it)) },
                horizontalPadding = RideCompDimens.none,
                columns = BIKE_TYPE_COLUMNS,
            )
        }
        RideCompTextField(
            label = stringResource(R.string.bike_name),
            value = state.name,
            onValueChange = { onEvent(BikeEditorUiEvent.NameChanged(it.take(BikeLimits.NAME_MAX_LENGTH))) },
        )
        BikeDetails(state, onEvent)
    }
}

/** "9 kg, 700x25c" folded away; opened by hand, or by itself when a value has to be corrected. */
@Composable
private fun BikeDetails(state: BikeEditorUiState, onEvent: (BikeEditorUiEvent) -> Unit) {
    var isOpenedByHand by rememberSaveable { mutableStateOf(false) }
    val isOpen = isOpenedByHand || state.invalidFields.isNotEmpty()
    val turn by animateFloatAsState(if (isOpen) HALF_TURN_DEG else 0f, label = "bikeDetails")
    val wheelMm = state.wheelCircumferenceMm.trim().toIntOrNull()
    val tyre = ProfileDefaults.COMMON_WHEELS_MM.firstOrNull { (_, mm) -> mm == wheelMm }?.first
        ?: stringResource(R.string.bike_step_wheel_mm, state.wheelCircumferenceMm)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = RideCompDimens.touchTargetMin)
                .clickable(role = Role.Button) { isOpenedByHand = !isOpenedByHand },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.bike_step_details),
                    style = RideCompTheme.typography.bodyStrong,
                    color = RideCompTheme.colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.bike_step_details_value, state.weightKg, tyre),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                )
            }
            Icon(
                painter = painterResource(UiR.drawable.ic_chevron_down),
                contentDescription = null,
                tint = RideCompTheme.colors.textSecondary,
                modifier = Modifier.size(RideCompDimens.iconSize).rotate(turn),
            )
        }
        AnimatedVisibility(visible = isOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) { BikeNumbers(state, onEvent) }
        }
    }
}

private const val HALF_TURN_DEG = 180f
private const val BIKE_TYPE_COLUMNS = 3

@ThemePreviews
@Composable
private fun BikeStepPreview() {
    RideCompPreview {
        BikeStep(
            state = BikeEditorUiState(
                id = 1,
                profileId = 1,
                weightKg = "9",
                wheelCircumferenceMm = "2105",
                profiles = BuiltInProfiles.ALL.mapIndexed { i, p -> p.copy(id = i + 1L) }.toImmutableList(),
                isLoaded = true,
            ),
            onEvent = {},
        )
    }
}
