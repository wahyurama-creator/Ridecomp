package com.ridecomp.feature.history.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.StreakReminderUiEvent
import com.ridecomp.feature.history.viewmodel.StreakReminderViewModel
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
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

private class NotificationAccess(val isAllowed: Boolean, val ask: () -> Unit)

/** Asks with Android's dialog, or opens the phone's settings when that dialog no longer comes. */
@Composable
private fun rememberNotificationAccess(): NotificationAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isAllowed by remember { mutableStateOf(context.canNotify()) }
    LifecycleResumeEffect(context) {
        isAllowed = context.canNotify()
        onPauseOrDispose {}
    }
    var wasRefusedOnce by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        isAllowed = context.canNotify()
        // Refused just now: leave it. Refused without a dialog: only the settings can still allow it.
        val isBlocked = !isGranted && !wasRefusedOnce && activity?.wasNotificationRefused() == false
        if (isBlocked) context.openNotificationSettings()
    }
    return NotificationAccess(isAllowed) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            wasRefusedOnce = activity?.wasNotificationRefused() == true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.openNotificationSettings()
        }
    }
}

private fun Context.canNotify(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled()

/** True after the first refusal; false before it and once Android asks no more. */
private fun Activity.wasNotificationRefused(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)

private fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

@ThemePreviews
@Composable
private fun ReminderSwitchPreview() {
    RideCompPreview { ReminderSwitch(isOn = true, onSwitch = {}) }
}
