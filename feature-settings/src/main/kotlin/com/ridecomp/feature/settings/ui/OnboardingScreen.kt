package com.ridecomp.feature.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.model.RiderLevel
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.OnboardingEffect
import com.ridecomp.feature.settings.viewmodel.OnboardingStep
import com.ridecomp.feature.settings.viewmodel.OnboardingUiEvent
import com.ridecomp.feature.settings.viewmodel.OnboardingViewModel
import com.ridecomp.feature.settings.viewmodel.ProfileEffect
import com.ridecomp.feature.settings.viewmodel.ProfileUiEvent
import com.ridecomp.feature.settings.viewmodel.ProfileViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.OnboardingProgress
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import org.koin.androidx.compose.koinViewModel

/** Screens opened from the last step, supplied by the app. */
data class OnboardingLinks(val onOpenMaps: () -> Unit, val onOpenSensors: () -> Unit)

/**
 * First launch (02-DESIGN §3.1, 13-UI-SCREENS #1, #2, #22, D-265): a three-page tour, then five illustrated steps.
 * [bikeStep] comes from :feature-ride through the app, so the features stay independent; it calls `onSaved` once the
 * bike is stored (D-89).
 */
@Composable
fun OnboardingRoute(
    onDone: () -> Unit,
    links: OnboardingLinks,
    bikeStep: @Composable (onSaved: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = koinViewModel(),
    profileViewModel: ProfileViewModel = koinViewModel(),
) {
    val step by viewModel.uiState.collectAsStateWithLifecycle()
    val gps by viewModel.gpsStatus.collectAsStateWithLifecycle()
    val profile by profileViewModel.uiState.collectAsStateWithLifecycle()
    // Kept here, not in the steps: going back must show what was chosen.
    var level by rememberSaveable { mutableStateOf(RiderLevel.BEGINNER) }
    var goal by rememberSaveable { mutableStateOf(TrainingGoalType.ENDURANCE) }
    var eventDateMs by rememberSaveable { mutableStateOf<Long?>(null) }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            OnboardingEffect.Done -> onDone()
        }
    }
    ObserveEffects(profileViewModel.effects) { effect ->
        when (effect) {
            ProfileEffect.Saved -> viewModel.onEvent(OnboardingUiEvent.Next(OnboardingStep.ABOUT))
        }
    }
    BackHandler(enabled = step != OnboardingStep.TOUR) { viewModel.onEvent(OnboardingUiEvent.Back) }
    Column(modifier = modifier.fillMaxSize().background(RideCompTheme.colors.bg)) {
        if (step != OnboardingStep.TOUR) StepBar(step, viewModel::onEvent)
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (fadeIn() + slideInHorizontally { direction * it / SLIDE_FRACTION })
                    .togetherWith(fadeOut() + slideOutHorizontally { -direction * it / SLIDE_FRACTION })
            },
            label = "onboardingStep",
        ) { shown ->
            fun next() = viewModel.onEvent(OnboardingUiEvent.Next(shown))
            when (shown) {
                OnboardingStep.TOUR -> TourStep(onDone = ::next)
                OnboardingStep.PERMISSIONS -> PermissionsStep(onNext = ::next)
                OnboardingStep.ABOUT -> AboutStep(
                    profile = profile,
                    onProfileEvent = profileViewModel::onEvent,
                    level = level,
                    onLevel = { level = it },
                    onNext = {
                        viewModel.onEvent(OnboardingUiEvent.SaveLevel(level))
                        profileViewModel.onEvent(ProfileUiEvent.Save)
                    },
                )
                OnboardingStep.BIKE -> bikeStep(::next)
                OnboardingStep.GOAL -> GoalStep(
                    goal = goal,
                    eventDateMs = eventDateMs,
                    onPick = { picked, date ->
                        goal = picked
                        eventDateMs = date
                    },
                    onNext = { viewModel.onEvent(OnboardingUiEvent.SaveGoal(goal, eventDateMs)) },
                )
                OnboardingStep.READY -> ReadyStep(
                    gps = gps,
                    links = links,
                    onFinish = { viewModel.onEvent(OnboardingUiEvent.Finished) },
                )
            }
        }
    }
}

/** Back, one bar per step and "Lewati" on the steps that can wait (D-105). */
@Composable
private fun StepBar(step: OnboardingStep, onEvent: (OnboardingUiEvent) -> Unit) {
    val number = OnboardingStep.SETUP.indexOf(step) + 1
    val total = OnboardingStep.SETUP.size
    Row(
        modifier = Modifier.padding(
            start = RideCompDimens.spacingXs,
            end = RideCompDimens.screenPaddingHorizontal,
            top = RideCompDimens.spacingS,
            bottom = RideCompDimens.spacingS,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        IconButton(
            onClick = { onEvent(OnboardingUiEvent.Back) },
            modifier = Modifier.size(RideCompDimens.touchTargetMin),
        ) {
            Icon(
                painter = painterResource(UiR.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.onboarding_back_label),
                tint = RideCompTheme.colors.textPrimary,
            )
        }
        OnboardingProgress(
            step = number,
            total = total,
            label = stringResource(R.string.onboarding_step, number, total),
            modifier = Modifier.weight(1f),
        )
        if (step.isSkippable) {
            LinkText(
                text = stringResource(R.string.onboarding_skip),
                onClick = { onEvent(OnboardingUiEvent.Skip(step)) },
            )
        }
    }
}

/** A step slides in from this part of the width. */
private const val SLIDE_FRACTION = 6

/** Label above a group of choices. */
@Composable
internal fun GroupLabel(text: String) {
    Text(text = text, style = RideCompTheme.typography.bodyStrong, color = RideCompTheme.colors.textPrimary)
}

@ThemePreviews
@Composable
private fun StepBarPreview() {
    RideCompPreview { StepBar(OnboardingStep.ABOUT, onEvent = {}) }
}
