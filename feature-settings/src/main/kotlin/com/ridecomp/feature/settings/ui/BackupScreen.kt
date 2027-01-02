package com.ridecomp.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.usecase.BackupFileNames
import com.ridecomp.core.usecase.SafetyCopy
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.BackupMessage
import com.ridecomp.feature.settings.viewmodel.BackupUiEvent
import com.ridecomp.feature.settings.viewmodel.BackupUiState
import com.ridecomp.feature.settings.viewmodel.BackupViewModel
import com.ridecomp.feature.settings.viewmodel.RestoreStep
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.BannerAction
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.CardTone
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.text.DateFormat
import java.util.Date
import org.koin.androidx.compose.koinViewModel

/** MIME type for the SAF pickers: the archive is a (possibly encrypted) ZIP of our own. */
private const val BACKUP_MIME = "application/octet-stream"

/**
 * Backup to a file and restore (T2.17): SAF launchers only, the work happens in the ViewModel. [driveUri] is a
 * backup already brought from Google Drive (Phase 30): its restore starts at once.
 */
@Composable
fun BackupRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    driveUri: String? = null,
    viewModel: BackupViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) { uri ->
        uri?.let { viewModel.onEvent(BackupUiEvent.CreateTo(it.toString())) }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onEvent(BackupUiEvent.OpenFrom(it.toString())) }
    }
    // Once: turning the phone must not start again.
    var isDriveOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(driveUri) {
        if (driveUri != null && !isDriveOpened) viewModel.onEvent(BackupUiEvent.OpenFrom(driveUri))
        isDriveOpened = true
    }
    BackupScreen(
        state = state,
        onEvent = { event ->
            viewModel.onEvent(event)
            if (driveUri != null && event == BackupUiEvent.CancelRestore) onBack()
        },
        onCreate = { createLauncher.launch(viewModel.suggestedFileName) },
        onOpen = { openLauncher.launch(arrayOf(BACKUP_MIME, ZIP_MIME)) },
        onBack = onBack,
        modifier = modifier,
        isFromDrive = driveUri != null,
    )
}

private const val ZIP_MIME = "application/zip"

@Composable
fun BackupScreen(
    state: BackupUiState,
    onEvent: (BackupUiEvent) -> Unit,
    onCreate: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    isFromDrive: Boolean = false,
) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(if (isFromDrive) R.string.drive_restore else R.string.drive_file_header),
        onBack = onBack,
        backLabel = stringResource(R.string.onboarding_back_label),
        banner = { state.message?.let { BackupBanner(it, onEvent) } },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    start = RideCompDimens.screenPaddingHorizontal,
                    end = RideCompDimens.screenPaddingHorizontal,
                    bottom = RideCompDimens.screenPaddingBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            when (val restore = state.restore) {
                null -> if (isFromDrive) {
                    if (!state.isWorking) CancelButton(onEvent)
                } else {
                    LastBackupCard(state.lastBackupAtMs)
                    ContentsCard()
                    CreateSection(state, onEvent, onCreate)
                    BigButton(
                        text = stringResource(R.string.backup_restore_choose),
                        onClick = onOpen,
                        style = BigButtonStyle.SECONDARY,
                        size = BigButtonSize.TERTIARY,
                        isEnabled = !state.isWorking,
                    )
                    Hint(stringResource(R.string.backup_restore_hint), isCentered = true)
                    state.safetyCopy?.let { SafetyCopyRow(it, onEvent) }
                }
                is RestoreStep.NeedsPassword -> UnlockSection(state, onEvent)
                is RestoreStep.Summary -> SummarySection(restore, state.isWorking, onEvent)
                RestoreStep.Done -> DoneSection(onEvent)
            }
            // A backup says so in the banner.
            if (state.isWorking && state.message == null) Hint(stringResource(R.string.backup_working))
        }
    }
}

/** Way back after a restore that was a mistake. */
@Composable
private fun SafetyCopyRow(copy: SafetyCopy, onEvent: (BackupUiEvent) -> Unit) {
    val date = remember(copy.atMs) { DateFormat.getDateTimeInstance().format(Date(copy.atMs)) }
    ListCard {
        ListCardRow(
            title = stringResource(R.string.backup_undo_restore),
            subtitle = stringResource(R.string.backup_undo_restore_text, date),
            onClick = { onEvent(BackupUiEvent.OpenFrom(copy.uri)) },
            hasDivider = false,
        )
    }
}

/** Last backup, as a warning when there has never been one (13-UI-SCREENS #27). */
@Composable
private fun LastBackupCard(lastBackupAtMs: Long?) {
    val colors = RideCompTheme.colors
    RideCompCard(tone = if (lastBackupAtMs == null) CardTone.WARNING else CardTone.NORMAL) {
        Text(
            text =
            lastBackupAtMs?.let {
                stringResource(R.string.backup_last, DateFormat.getDateTimeInstance().format(Date(it)))
            }
                ?: stringResource(R.string.backup_never),
            style = RideCompTheme.typography.cardTitle,
            color = if (lastBackupAtMs == null) colors.warnText else colors.textPrimary,
        )
    }
}

/** What the file holds and what it leaves out (12-FEATURE-SPECS §12.1). */
@Composable
private fun ContentsCard() {
    val colors = RideCompTheme.colors
    RideCompCard {
        Text(
            text = stringResource(R.string.backup_included_title),
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(R.string.backup_included),
            style = RideCompTheme.typography.body,
            color = colors.textPrimary,
        )
        Text(
            text = stringResource(R.string.backup_excluded_title),
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(R.string.backup_excluded),
            style = RideCompTheme.typography.body,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun CreateSection(state: BackupUiState, onEvent: (BackupUiEvent) -> Unit, onCreate: () -> Unit) {
    ListCard {
        SwitchRow(
            label = stringResource(R.string.backup_password_enabled),
            description = stringResource(R.string.backup_password_recommended),
            isChecked = state.isPasswordEnabled,
            onCheckedChange = { onEvent(BackupUiEvent.PasswordEnabled(it)) },
        )
        if (state.isPasswordEnabled) {
            Column(
                modifier = Modifier.padding(
                    start = RideCompDimens.cardPaddingHorizontal,
                    end = RideCompDimens.cardPaddingHorizontal,
                    bottom = RideCompDimens.cardPaddingVertical,
                ),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
            ) {
                PasswordField(state.password, R.string.backup_password) { onEvent(BackupUiEvent.Password(it)) }
                PasswordField(state.passwordConfirm, R.string.backup_password_confirm) {
                    onEvent(BackupUiEvent.PasswordConfirm(it))
                }
                Text(
                    text = pluralStringResource(
                        R.plurals.backup_password_rule,
                        BackupFileNames.MIN_PASSWORD_LENGTH,
                        BackupFileNames.MIN_PASSWORD_LENGTH,
                    ),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                )
                Text(
                    text = stringResource(R.string.backup_password_warning),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.warnText,
                )
            }
        }
    }
    BigButton(
        text = stringResource(R.string.backup_create),
        onClick = onCreate,
        isEnabled = state.canCreate,
        size = BigButtonSize.SECONDARY,
        iconRes = UiR.drawable.ic_upload,
    )
    Hint(stringResource(R.string.backup_create_hint), isCentered = true)
}

@Composable
private fun UnlockSection(state: BackupUiState, onEvent: (BackupUiEvent) -> Unit) {
    Hint(stringResource(R.string.backup_encrypted_hint))
    PasswordField(state.restorePassword, R.string.backup_password) { onEvent(BackupUiEvent.RestorePassword(it)) }
    BigButton(
        text = stringResource(R.string.backup_unlock),
        onClick = { onEvent(BackupUiEvent.Unlock) },
        isEnabled = state.restorePassword.isNotEmpty() && !state.isWorking,
        modifier = Modifier.fillMaxWidth(),
    )
    CancelButton(onEvent)
}

@Composable
private fun SummarySection(step: RestoreStep.Summary, isWorking: Boolean, onEvent: (BackupUiEvent) -> Unit) {
    val manifest = step.summary.manifest
    Hint(
        pluralStringResource(
            R.plurals.backup_summary,
            manifest.activityCount,
            DateFormat.getDateTimeInstance().format(Date(manifest.createdAtMs)),
            manifest.activityCount,
            manifest.appVersion,
        ),
    )
    val inBackup = manifest.activityCount
    Hint(
        stringResource(
            R.string.backup_compare,
            pluralStringResource(R.plurals.drive_rides, step.ridesOnPhone, step.ridesOnPhone),
            pluralStringResource(R.plurals.drive_rides, inBackup, inBackup),
        ),
    )
    val missing = step.ridesOnPhone - inBackup
    if (missing > 0) {
        AlertBanner(
            message = pluralStringResource(R.plurals.backup_compare_loss, missing, missing),
            severity = AlertSeverity.WARN,
        )
    }
    Text(
        text = stringResource(
            if (step.isFinalConfirm) R.string.backup_restore_final else R.string.backup_restore_warning,
        ),
        style = RideCompTheme.typography.body,
        color = RideCompTheme.colors.danger,
    )
    BigButton(
        text = stringResource(
            if (step.isFinalConfirm) R.string.backup_restore_confirm_final else R.string.backup_restore_confirm,
        ),
        onClick = { onEvent(BackupUiEvent.ConfirmRestore) },
        style = BigButtonStyle.DANGER,
        isEnabled = !isWorking,
        modifier = Modifier.fillMaxWidth(),
    )
    CancelButton(onEvent)
}

@Composable
private fun DoneSection(onEvent: (BackupUiEvent) -> Unit) {
    Hint(stringResource(R.string.backup_restored))
    BigButton(
        text = stringResource(R.string.backup_restart),
        onClick = { onEvent(BackupUiEvent.Restart) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CancelButton(onEvent: (BackupUiEvent) -> Unit) {
    BigButton(
        text = stringResource(R.string.backup_cancel),
        onClick = { onEvent(BackupUiEvent.CancelRestore) },
        style = BigButtonStyle.SECONDARY,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordField(value: String, @StringRes label: Int, onChange: (String) -> Unit) {
    RideCompTextField(
        label = stringResource(label),
        value = value,
        onValueChange = onChange,
        keyboardType = KeyboardType.Password,
        isPassword = true,
    )
}

@Composable
private fun Hint(text: String, isCentered: Boolean = false) {
    Text(
        text = text,
        style = if (isCentered) RideCompTheme.typography.caption else RideCompTheme.typography.body,
        color = RideCompTheme.colors.textSecondary,
        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun BackupBanner(message: BackupMessage, onEvent: (BackupUiEvent) -> Unit) {
    val text = when (message) {
        BackupMessage.Creating -> stringResource(R.string.backup_working)
        is BackupMessage.Created ->
            pluralStringResource(R.plurals.backup_created, message.activityCount, message.activityCount)
        is BackupMessage.Failed -> stringResource(message.error.messageRes())
    }
    AlertBanner(
        message = text,
        severity = when (message) {
            BackupMessage.Creating -> AlertSeverity.INFO
            is BackupMessage.Created -> AlertSeverity.OK
            is BackupMessage.Failed -> AlertSeverity.WARN
        },
        actions = if (message == BackupMessage.Creating) {
            emptyList()
        } else {
            listOf(BannerAction(stringResource(R.string.safety_ok)) { onEvent(BackupUiEvent.MessageShown) })
        },
    )
}

@StringRes
private fun BackupError.messageRes(): Int = when (this) {
    BackupError.WRONG_PASSWORD_OR_DAMAGED -> R.string.backup_error_password
    BackupError.NOT_A_BACKUP, BackupError.UNSAFE_ENTRY, BackupError.MISSING_ENTRY,
    BackupError.CHECKSUM_MISMATCH, BackupError.INVALID_DATABASE,
    -> R.string.backup_error_invalid
    BackupError.TOO_LARGE -> R.string.backup_error_too_large
    BackupError.NEWER_SCHEMA -> R.string.backup_error_newer
    BackupError.RIDE_IN_PROGRESS -> R.string.backup_error_ride
    BackupError.WRITE_FAILED -> R.string.backup_error_write
    BackupError.PHONE_FULL -> R.string.drive_error_phone_full
    BackupError.BROKEN_FILE_LEFT -> R.string.backup_error_broken_file
}

@ThemePreviews
@Composable
private fun BackupScreenPreview() {
    RideCompPreview {
        BackupScreen(
            state = BackupUiState(lastBackupAtMs = 1_700_000_000_000L),
            onEvent = {},
            onCreate = {},
            onOpen = {},
        )
    }
}
