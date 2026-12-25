package com.ridecomp.feature.settings.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ArtBox
import com.ridecomp.ui.component.RideCompToggle
import com.ridecomp.ui.component.SetupStep
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** URI scheme for the battery-optimisation exemption request and the app's settings page. */
private const val PACKAGE_SCHEME = "package:"

/** #1: location (required), battery exemption, notifications and nearby devices; the button asks for all of them. */
@Composable
internal fun PermissionsStep(onNext: () -> Unit, modifier: Modifier = Modifier) {
    val requests = rememberPermissionRequests(onNext)
    val isLocationGranted = SetupPermission.LOCATION in requests.granted
    val isBlocked = requests.isLocationBlocked && !isLocationGranted
    SetupStep(
        title = stringResource(R.string.onboarding_permissions_title),
        text = stringResource(R.string.onboarding_permissions_text),
        buttonText = stringResource(
            when {
                isLocationGranted -> R.string.onboarding_next
                isBlocked -> R.string.onboarding_open_settings
                else -> R.string.onboarding_allow_all
            },
        ),
        onButton = {
            when {
                isLocationGranted -> onNext()
                isBlocked -> requests.ask(SetupPermission.LOCATION)
                else -> requests.askAll()
            }
        },
        modifier = modifier,
        art = { LockScreenArt() },
    ) {
        PermissionRows(requests.granted, onAsk = requests.ask)
        if (isBlocked) {
            Text(
                text = stringResource(R.string.onboarding_location_blocked),
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.warnText,
            )
        }
        BrandNote()
    }
}

private class PermissionRequests(
    val granted: Set<SetupPermission>,
    /** Android no longer shows the dialog: only the app's settings page can still allow it. */
    val isLocationBlocked: Boolean,
    val ask: (SetupPermission) -> Unit,
    /** One thing after the other, then on to the next step if location is granted. */
    val askAll: () -> Unit,
)

@Composable
private fun rememberPermissionRequests(onNext: () -> Unit): PermissionRequests {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var refresh by remember { mutableIntStateOf(0) }
    var isAskingAll by rememberSaveable { mutableStateOf(false) }
    var isLocationBlocked by rememberSaveable { mutableStateOf(false) }
    val batteryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh++
        if (isAskingAll) onNext()
        isAskingAll = false
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh++
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        refresh++
        val isLocationGranted = SetupPermission.LOCATION.isGranted(context)
        val isLocationDenied = Manifest.permission.ACCESS_FINE_LOCATION in results && !isLocationGranted
        isLocationBlocked = isLocationDenied && activity?.canAskLocation() == false
        if (isAskingAll && isLocationGranted && !context.isBatteryExempt()) {
            batteryLauncher.launch(context.batteryExemptionIntent())
        } else {
            if (isAskingAll && isLocationGranted) onNext()
            isAskingAll = false
        }
    }
    val granted = remember(refresh) { SetupPermission.entries.filter { it.isGranted(context) }.toSet() }
    return PermissionRequests(
        granted = granted,
        isLocationBlocked = isLocationBlocked,
        ask = { permission ->
            when {
                permission == SetupPermission.BATTERY -> batteryLauncher.launch(context.batteryExemptionIntent())
                permission == SetupPermission.LOCATION && isLocationBlocked ->
                    settingsLauncher.launch(context.appSettingsIntent())
                else -> permissionLauncher.launch(permission.names())
            }
        },
        askAll = {
            isAskingAll = true
            val missing = (SetupPermission.entries - granted).flatMap { it.names().toList() }
            permissionLauncher.launch(missing.toTypedArray())
        },
    )
}

@Composable
private fun PermissionRows(granted: Set<SetupPermission>, onAsk: (SetupPermission) -> Unit) {
    Column {
        SetupPermission.entries.forEach { permission ->
            val isGranted = permission in granted
            SetupRow(
                iconRes = permission.iconRes,
                tint = permission.tint(),
                title = stringResource(permission.titleRes),
                text = stringResource(permission.reasonRes),
                // Android offers no way to take a permission back from here, so a granted one is not a control.
                modifier = Modifier.toggleable(value = isGranted, enabled = !isGranted, role = Role.Switch) {
                    onAsk(permission)
                },
            ) { RideCompToggle(isChecked = isGranted) }
        }
    }
}

/** Icon, title and reason with something on the right; rows of the first and last setup step. */
@Composable
internal fun SetupRow(
    @DrawableRes iconRes: Int,
    tint: Color,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .padding(vertical = RideCompDimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Icon(painterResource(iconRes), null, Modifier.size(RideCompDimens.iconSize), tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = RideCompTheme.typography.bodyStrong, color = RideCompTheme.colors.textPrimary)
            Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
        }
        trailing()
    }
}

/** Makers known to kill apps need one more setting by hand (03-ARCHITECTURE §7). */
@Composable
private fun BrandNote() {
    val brand = remember { PhoneBrand.of(Build.MANUFACTURER) }
    if (brand == PhoneBrand.OTHER) return
    Text(
        text = stringResource(R.string.onboarding_battery_detected, Build.MANUFACTURER, stringResource(brand.stepsRes)),
        style = RideCompTheme.typography.caption,
        color = RideCompTheme.colors.textSecondary,
    )
}

/** A locked phone that keeps recording. */
@Composable
private fun LockScreenArt() {
    val colors = RideCompTheme.colors
    ArtBox(RideCompDimens.setupArtHeight, stringResource(R.string.onboarding_permissions_art)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(RideCompDimens.spacingM),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Text(LOCK_TIME, style = RideCompTheme.typography.welcomeSpeed, color = colors.textPrimary)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceRaised, RoundedCornerShape(RideCompDimens.cornerRadiusButton))
                    .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
                ) {
                    Box(Modifier.size(RideCompDimens.recDotSize).background(colors.danger, CircleShape))
                    Text(
                        stringResource(R.string.onboarding_lock_recording),
                        style = RideCompTheme.typography.caption,
                        color = colors.textTertiary,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(R.string.onboarding_lock_distance, R.string.onboarding_lock_speed).forEach {
                        Text(stringResource(it), style = RideCompTheme.typography.title, color = colors.textPrimary)
                    }
                    Text(LOCK_DURATION, style = RideCompTheme.typography.title, color = colors.textPrimary)
                }
            }
            Text(
                stringResource(R.string.onboarding_lock_note),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
    }
}

private const val LOCK_TIME = "06:42"
private const val LOCK_DURATION = "0:42:18"

/** One row of #1. */
private enum class SetupPermission(
    @param:DrawableRes val iconRes: Int,
    @param:StringRes val titleRes: Int,
    @param:StringRes val reasonRes: Int,
) {
    LOCATION(UiR.drawable.ic_location, R.string.onboarding_location_title, R.string.onboarding_location_reason),
    BATTERY(UiR.drawable.ic_battery, R.string.onboarding_battery_title, R.string.onboarding_battery_reason),
    NOTIFICATIONS(
        UiR.drawable.ic_bell,
        R.string.onboarding_notifications_title,
        R.string.onboarding_notifications_reason,
    ),
    NEARBY(UiR.drawable.ic_nav_sensors, R.string.onboarding_nearby_title, R.string.onboarding_nearby_reason),
    ;

    /** Runtime permissions of this row on this Android version; empty = nothing to ask. */
    fun names(): Array<String> = when (this) {
        LOCATION -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        BATTERY -> emptyArray()
        NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyArray()
        }
        // Android 8–11 scan with the location permission (D-29).
        NEARBY -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyArray()
        }
    }

    fun isGranted(context: Context): Boolean = when (this) {
        LOCATION -> context.isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
        BATTERY -> context.isBatteryExempt()
        NOTIFICATIONS, NEARBY -> names().all(context::isGranted)
    }

    @Composable
    fun tint(): Color = when (this) {
        LOCATION -> RideCompTheme.colors.ok
        BATTERY -> RideCompTheme.colors.accent
        NOTIFICATIONS -> RideCompTheme.colors.warnText
        NEARBY -> RideCompTheme.colors.track
    }
}

private fun Context.isGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** False after a denial means Android will not show the dialog again. */
private fun Activity.canAskLocation(): Boolean =
    shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)

private fun Context.isBatteryExempt(): Boolean =
    getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true

// The exemption is required by the spec (03-ARCHITECTURE §7) for aggressive OEMs; sideload distribution.
@SuppressLint("BatteryLife")
private fun Context.batteryExemptionIntent(): Intent =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, (PACKAGE_SCHEME + packageName).toUri())

private fun Context.appSettingsIntent(): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, (PACKAGE_SCHEME + packageName).toUri())

@ThemePreviews
@Composable
private fun PermissionRowsPreview() {
    RideCompPreview {
        Column {
            LockScreenArt()
            PermissionRows(granted = setOf(SetupPermission.LOCATION), onAsk = {})
        }
    }
}
