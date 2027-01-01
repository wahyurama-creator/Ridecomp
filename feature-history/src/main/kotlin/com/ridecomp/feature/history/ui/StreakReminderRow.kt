package com.ridecomp.feature.history.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.StreakReminderUiEvent
import com.ridecomp.feature.history.viewmodel.StreakReminderViewModel
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.util.rememberNotificationAccess
import org.koin.androidx.compose.koinViewModel

/** The switch of the Saturday reminder (T39.12). Off while Android keeps the app from showing notifications. */
@Composable
internal fun StreakReminderRow(viewModel: StreakReminderViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val access = rememberNotificationAccess()
    ReminderSwitch(
        isOn = state.isOn && access.isAllowed,
        onSwitch = { isOn ->
            viewModel.onEvent(StreakReminderUiEvent.Switched(isOn))
            if (isOn && !access.isAllowed) access.ask()
        },
    )
}

@Composable
private fun ReminderSwitch(isOn: Boolean, onSwitch: (Boolean) -> Unit) {
    val time = BadgeConfig.REMINDER_TIME
    RideCompCard(contentPadding = false) {
        SwitchRow(
            label = stringResource(R.string.streak_reminder),
            description = stringResource(R.string.streak_reminder_description, time.hour, time.minute),
            isChecked = isOn,
            onCheckedChange = onSwitch,
        )
    }
}

@ThemePreviews
@Composable
private fun ReminderSwitchPreview() {
    RideCompPreview { ReminderSwitch(isOn = true, onSwitch = {}) }
}
