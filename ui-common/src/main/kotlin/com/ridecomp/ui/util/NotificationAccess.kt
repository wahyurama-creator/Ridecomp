package com.ridecomp.ui.util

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
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether Android lets the app show notifications, and how to ask for it. */
class NotificationAccess(val isAllowed: Boolean, val ask: () -> Unit)

/** Asks with Android's dialog, or opens the phone's settings when that dialog no longer comes. */
@Composable
fun rememberNotificationAccess(): NotificationAccess {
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
