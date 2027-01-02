package com.ridecomp.feature.settings.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.update.AppRelease
import com.ridecomp.core.engine.update.ReleaseChange
import com.ridecomp.core.engine.update.ReleaseNotes
import com.ridecomp.core.engine.update.UpdateCheckResult
import com.ridecomp.core.usecase.UpdateSettings
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.AppUpdateEffect
import com.ridecomp.feature.settings.viewmodel.AppUpdateUiEvent
import com.ridecomp.feature.settings.viewmodel.AppUpdateUiState
import com.ridecomp.feature.settings.viewmodel.AppUpdateViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.RideCompMark
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.clockTime
import com.ridecomp.ui.util.rememberLinkOpener
import com.ridecomp.ui.util.rideShortDate
import org.koin.androidx.compose.koinViewModel

/** What the check card shows. */
internal enum class UpdateCheckStatus { CHECKING, FAILED, NEVER, UP_TO_DATE, CHECKED }

internal fun checkStatus(state: AppUpdateUiState, settings: UpdateSettings): UpdateCheckStatus = when {
    state.isChecking -> UpdateCheckStatus.CHECKING
    state.lastResult == UpdateCheckResult.FAILED -> UpdateCheckStatus.FAILED
    settings.lastCheckMs == null -> UpdateCheckStatus.NEVER
    settings.available == null -> UpdateCheckStatus.UP_TO_DATE
    else -> UpdateCheckStatus.CHECKED
}

/** Setelan → Pembaruan aplikasi (T10.9). */
@Composable
fun AppUpdateRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: AppUpdateViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openLink = rememberLinkOpener()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is AppUpdateEffect.OpenUrl -> openLink(effect.url)
        }
    }
    AppUpdateScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack, modifier = modifier)
}

@Composable
fun AppUpdateScreen(
    state: AppUpdateUiState,
    onEvent: (AppUpdateUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.update_title),
        onBack = onBack,
        backLabel = stringResource(R.string.onboarding_back_label),
    ) {
        val settings = state.settings ?: return@ScreenScaffold
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = RideCompDimens.screenPaddingHorizontal,
                    end = RideCompDimens.screenPaddingHorizontal,
                    bottom = RideCompDimens.screenPaddingBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            settings.available?.let { ReleaseChanges(it, settings.installedVersion) }
            CheckCard(state, settings, onCheck = { onEvent(AppUpdateUiEvent.CheckNow) })
            ListCard {
                SwitchRow(
                    label = stringResource(R.string.update_auto),
                    description = stringResource(R.string.update_auto_hint),
                    isChecked = settings.isAutoCheckEnabled,
                    onCheckedChange = { onEvent(AppUpdateUiEvent.SetAutoCheck(it)) },
                )
                HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = RideCompTheme.colors.divider)
                SwitchRow(
                    label = stringResource(R.string.events_on),
                    description = stringResource(R.string.events_on_hint),
                    isChecked = state.areEventsOn,
                    onCheckedChange = { onEvent(AppUpdateUiEvent.SetEventsOn(it)) },
                )
            }
            Text(
                text = stringResource(R.string.update_how),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
        if (settings.available != null) {
            BigButton(
                text = stringResource(R.string.update_download),
                onClick = { onEvent(AppUpdateUiEvent.OpenRelease) },
                iconRes = UiR.drawable.ic_download,
                modifier = Modifier.padding(
                    horizontal = RideCompDimens.screenPaddingHorizontal,
                    vertical = RideCompDimens.spacingSm,
                ),
            )
        }
    }
}

/** The new version with everything it changes; only the version when its text is missing or unreadable. */
@Composable
private fun ReleaseChanges(release: AppRelease, installedVersion: String) {
    val language = LocalConfiguration.current.locales[0].language
    val notes = remember(release, language) { ReleaseNotes.parse(release.notes, language) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        RideCompMark(Modifier.size(RideCompDimens.avatarSizeLarge))
        Column {
            Text(
                text = stringResource(R.string.update_version, release.version),
                style = RideCompTheme.typography.title,
                color = RideCompTheme.colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.update_installed, installedVersion),
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.textSecondary,
            )
        }
    }
    ChangeCard(stringResource(R.string.update_news), notes.news)
    ChangeCard(stringResource(R.string.update_fixes), notes.fixes)
}

@Composable
private fun ChangeCard(title: String, changes: List<ReleaseChange>) {
    if (changes.isEmpty()) return
    val colors = RideCompTheme.colors
    RideCompCard {
        Text(
            text = title.uppercase(),
            style = RideCompTheme.typography.dataLabel,
            color = colors.textSecondary,
            modifier = Modifier.semantics { heading() },
        )
        changes.forEach { change ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_check),
                    contentDescription = null,
                    tint = colors.ok,
                    modifier = Modifier.size(RideCompDimens.statusIconSize),
                )
                Column {
                    Text(
                        text = change.title,
                        style = RideCompTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                    )
                    if (change.detail.isNotEmpty()) {
                        Text(
                            text = change.detail,
                            style = RideCompTheme.typography.body,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckCard(state: AppUpdateUiState, settings: UpdateSettings, onCheck: () -> Unit) {
    val colors = RideCompTheme.colors
    val status = checkStatus(state, settings)
    val checkedAt = settings.lastCheckMs?.let {
        stringResource(R.string.update_checked_at, rideShortDate(it), clockTime(it))
    }.orEmpty()
    val installed = stringResource(R.string.update_installed, settings.installedVersion)
    val look = when (status) {
        UpdateCheckStatus.CHECKING ->
            CheckLook(R.string.update_checking_title, installed, R.string.update_checking, UiR.drawable.ic_search)
        UpdateCheckStatus.FAILED -> CheckLook(
            R.string.update_failed_title,
            stringResource(R.string.update_failed),
            R.string.update_retry,
            UiR.drawable.ic_alert_circle,
        )
        UpdateCheckStatus.NEVER ->
            CheckLook(R.string.update_never_title, installed, R.string.update_check_now, UiR.drawable.ic_search)
        UpdateCheckStatus.UP_TO_DATE -> CheckLook(
            R.string.update_up_to_date,
            stringResource(R.string.update_latest_at, settings.installedVersion, checkedAt),
            R.string.update_check_again,
            UiR.drawable.ic_check,
        )
        UpdateCheckStatus.CHECKED ->
            CheckLook(R.string.update_checked_title, checkedAt, R.string.update_check_again, UiR.drawable.ic_search)
    }
    RideCompCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            IconTile(
                look.iconRes,
                tint = when (status) {
                    UpdateCheckStatus.UP_TO_DATE -> colors.ok
                    UpdateCheckStatus.FAILED -> colors.warnText
                    UpdateCheckStatus.CHECKING, UpdateCheckStatus.NEVER, UpdateCheckStatus.CHECKED ->
                        colors.textSecondary
                },
            )
            Column {
                Text(
                    text = stringResource(look.titleRes),
                    style = RideCompTheme.typography.cardTitle,
                    color = colors.textPrimary,
                )
                Text(text = look.detail, style = RideCompTheme.typography.caption, color = colors.textSecondary)
            }
        }
        BigButton(
            text = stringResource(look.buttonRes),
            onClick = onCheck,
            isEnabled = status != UpdateCheckStatus.CHECKING,
            style = BigButtonStyle.OUTLINE,
            size = BigButtonSize.TERTIARY,
        )
    }
}

private data class CheckLook(
    @StringRes val titleRes: Int,
    val detail: String,
    @StringRes val buttonRes: Int,
    @DrawableRes val iconRes: Int,
)

@ThemePreviews
@Composable
private fun AppUpdateScreenPreview() {
    RideCompPreview {
        AppUpdateScreen(
            state = AppUpdateUiState(
                settings = UpdateSettings(
                    installedVersion = "0.12.0",
                    isAutoCheckEnabled = true,
                    lastCheckMs = 0,
                    available = AppRelease(
                        version = "0.13.0",
                        pageUrl = "https://github.com/wahyurama-creator/Ridecomp/releases/tag/v0.13.0",
                        notes = "## What's new\n- **Automatic backup.** Over Wi-Fi.\n## Fixes\n- **Map opens faster.**",
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}
