package com.ridecomp.feature.ride.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.recording.BatteryStatus
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.isBatteryLow
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.TrainingGoal
import com.ridecomp.core.model.TrainingGoalType
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.BackupReminder
import com.ridecomp.core.usecase.GpsAvailability
import com.ridecomp.core.usecase.MapRegionOffer
import com.ridecomp.core.usecase.RecoveryChoice
import com.ridecomp.core.usecase.TrainingDashboard
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.viewmodel.HomeEffect
import com.ridecomp.feature.ride.viewmodel.HomeNotice
import com.ridecomp.feature.ride.viewmodel.HomeUiEvent
import com.ridecomp.feature.ride.viewmodel.HomeUiState
import com.ridecomp.feature.ride.viewmodel.HomeViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.FittingLabels
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.StatusTone
import com.ridecomp.ui.component.TrackSketch
import com.ridecomp.ui.component.relativeDay
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.isNarrow
import com.ridecomp.ui.util.limited
import com.ridecomp.ui.util.rememberLinkOpener
import com.ridecomp.ui.util.thenIf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.koin.androidx.compose.koinViewModel

/** Home (02-DESIGN §3.2): START RIDE, ride in progress, recovery banner, last ride. */
@Composable
fun HomeRoute(
    onOpenPreRide: () -> Unit,
    onOpenRide: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBackup: () -> Unit = {},
    tipContent: (@Composable () -> Unit)? = null,
    /** The sensor tiles open the Sensors tab (novice test, D-86). */
    onOpenSensors: () -> Unit = {},
    /** The training card opens the Training tab (T16.7, Fase 16 §4). */
    onOpenTraining: () -> Unit = {},
    /** The map strip opens Settings → Map (T16.12). */
    onOpenMaps: () -> Unit = {},
    /** The update card opens Settings → App updates, with every change (T33.3). */
    onOpenUpdate: () -> Unit = {},
    onOpenActivity: (Long) -> Unit = {},
    streakContent: (@Composable () -> Unit)? = null,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openLink = rememberLinkOpener()
    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(HomeUiEvent.Refresh)
        onPauseOrDispose {}
    }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            HomeEffect.OpenPreRide -> onOpenPreRide()
            HomeEffect.OpenRide -> onOpenRide()
            HomeEffect.OpenBackup -> onOpenBackup()
            is HomeEffect.OpenUrl -> openLink(effect.url)
        }
    }
    HomeScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        tipContent = tipContent,
        onOpenSensors = onOpenSensors,
        onOpenTraining = onOpenTraining,
        onOpenMaps = onOpenMaps,
        onOpenUpdate = onOpenUpdate,
        onOpenActivity = onOpenActivity,
        streakContent = streakContent,
    )
}

/** From the app: [tipContent], the first-ride tip of the guide (Phase 4G), and [streakContent] (T39.3). */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onEvent: (HomeUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    tipContent: (@Composable () -> Unit)? = null,
    onOpenSensors: () -> Unit = {},
    onOpenTraining: () -> Unit = {},
    onOpenMaps: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
    onOpenActivity: (Long) -> Unit = {},
    streakContent: (@Composable () -> Unit)? = null,
) {
    var isDiscardDialogShown by remember { mutableStateOf(false) }
    val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RideCompTheme.colors.bg)
            .verticalScroll(rememberScrollState())
            .padding(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                top = RideCompDimens.screenPaddingTop,
                bottom = RideCompDimens.screenPaddingBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
    ) {
        HomeHeader(state.battery, streakContent)
        when (state.notice) {
            HomeNotice.RECOVERY -> RecoveryCard(state, format, onEvent, onDiscard = { isDiscardDialogShown = true })
            HomeNotice.BACKUP, HomeNotice.UPDATE, HomeNotice.MAP, HomeNotice.STREAK, HomeNotice.EVENT,
            -> Notice(state, onEvent, onOpenMaps, onOpenUpdate)
            null -> tipContent?.invoke()
        }
        StartCard(state, onEvent, onOpenSensors)
        // With an unsaved ride waiting, its card decides first.
        if (!state.isRideInProgress && state.recoverable == null) {
            TrainingTodayCard(state.trainingGoal, state.trainingDashboard, onOpenTraining)
        }
        state.lastRide?.let { LastRideCard(it, state, format, onClick = { onOpenActivity(it.id) }) }
    }
    if (isDiscardDialogShown) {
        ConfirmDialog(
            title = stringResource(R.string.ride_recovery_discard_title),
            message = stringResource(R.string.ride_recovery_discard_message),
            confirmLabel = stringResource(R.string.ride_recovery_discard),
            dismissLabel = stringResource(R.string.ride_cancel),
            onConfirm = {
                isDiscardDialogShown = false
                onEvent(HomeUiEvent.Recover(RecoveryChoice.DISCARD))
            },
            onDismiss = { isDiscardDialogShown = false },
        )
    }
}

/** Every card of [HomeUiState.notice] but the one of an unsaved ride. */
@Composable
private fun Notice(
    state: HomeUiState,
    onEvent: (HomeUiEvent) -> Unit,
    onOpenMaps: () -> Unit,
    onOpenUpdate: () -> Unit,
) {
    when (state.notice) {
        HomeNotice.BACKUP -> state.backupReminder?.let { BackupNotice(it, onEvent) }
        HomeNotice.UPDATE -> state.update?.let {
            UpdateCard(it, state.installedVersion, onEvent, onOpenDetails = onOpenUpdate)
        }
        HomeNotice.MAP -> state.mapOffer?.let {
            MapNotice(it, onOpenMaps, onDismiss = { onEvent(HomeUiEvent.DismissMap) })
        }
        HomeNotice.STREAK -> state.nudges.streak?.let { StreakNudgeCard(it, onEvent) }
        HomeNotice.EVENT -> state.nudges.event?.let { EventNudgeCard(it, onEvent) }
        HomeNotice.RECOVERY, null -> Unit
    }
}

/** "Ride**Comp**" logo, the phone battery (13-UI-SCREENS #3) and the weekly streak. */
@Composable
private fun HomeHeader(battery: BatteryStatus?, streakContent: (@Composable () -> Unit)?) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Text(
            text = buildAnnotatedString {
                append(stringResource(R.string.home_logo_first))
                withStyle(SpanStyle(color = colors.accent)) { append(stringResource(R.string.home_logo_second)) }
            },
            style = RideCompTheme.typography.title.limited(),
            color = colors.textPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.semantics { heading() },
        )
        BoxWithConstraints(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            // With large text on a small phone there is no room beside the logo and the streak.
            if (battery != null && maxWidth / LocalDensity.current.fontScale >= RideCompDimens.batteryTextMin) {
                Text(
                    text = stringResource(R.string.home_battery, battery.percent),
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                    textAlign = TextAlign.End,
                )
            }
        }
        streakContent?.let { Box(Modifier.overlapVertically(RideCompDimens.streakPillOverlap)) { it() } }
    }
}

/** Takes [overlap] less room above and below: a big touch target in a low row. */
private fun Modifier.overlapVertically(overlap: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (placeable.height - 2 * overlap.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
}

/** Unsaved ride after a crash/kill (T1.6): resume, save or discard (2-step); see [Activity.isReopened]. */
@Composable
private fun RecoveryCard(
    state: HomeUiState,
    format: UnitFormatter,
    onEvent: (HomeUiEvent) -> Unit,
    onDiscard: () -> Unit,
) {
    val ride = state.recoverable ?: return
    val colors = RideCompTheme.colors
    val startedAt = START_FORMAT.withLocale(LocalConfiguration.current.locales[0])
        .format(Instant.ofEpochMilli(ride.startedAtMs).atZone(ZoneId.systemDefault()))
    RideCompCard {
        RideCardTitle(ride.name, state.recoverablePoints, below = startedAt) {
            Text(
                text = stringResource(R.string.ride_recovery_message),
                style = RideCompTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.warnText,
            )
        }
        RideCardStats(ride, format)
        if (state.isLocationMissing) {
            Text(
                text = stringResource(R.string.ride_recovery_no_location),
                style = RideCompTheme.typography.caption,
                color = colors.danger,
            )
        }
        BigButton(
            text = stringResource(R.string.ride_recovery_resume),
            onClick = { onEvent(HomeUiEvent.Recover(RecoveryChoice.RESUME)) },
            isEnabled = !state.isLocationMissing,
            size = BigButtonSize.SECONDARY,
            iconRes = UiR.drawable.ic_play,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            BigButton(
                text = stringResource(R.string.ride_recovery_save),
                onClick = { onEvent(HomeUiEvent.Recover(RecoveryChoice.SAVE)) },
                isEnabled = !state.isLocationMissing,
                style = BigButtonStyle.RAISED,
                modifier = Modifier.weight(1f),
            )
            if (!ride.isReopened) {
                BigButton(
                    text = stringResource(R.string.ride_recovery_discard),
                    onClick = onDiscard,
                    style = BigButtonStyle.TEXT_DANGER,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** What the ride can use and the button that starts it, together (T36.1). */
@Composable
private fun StartCard(state: HomeUiState, onEvent: (HomeUiEvent) -> Unit, onOpenSensors: () -> Unit) {
    RideCompCard {
        StatusTiles(state, onOpenSensors)
        if (state.isRideInProgress) {
            Text(
                text = stringResource(R.string.ride_home_in_progress),
                style = RideCompTheme.typography.cardTitle,
                color = RideCompTheme.colors.ok,
            )
            BigButton(
                text = stringResource(R.string.ride_home_open_ride),
                onClick = { onEvent(HomeUiEvent.OpenRide) },
                size = BigButtonSize.HERO,
                iconRes = UiR.drawable.ic_play,
            )
        } else if (state.recoverable == null) {
            // Not with an unsaved ride waiting: no second ride to start by mistake.
            BigButton(
                text = stringResource(R.string.ride_start_button),
                onClick = { onEvent(HomeUiEvent.StartRide) },
                size = BigButtonSize.HERO,
                iconRes = UiR.drawable.ic_play,
            )
        }
    }
}

/**
 * Four status tiles (13-UI-SCREENS #3): GPS permission, then saved sensors with their last battery. A
 * sensor tile opens the Sensors tab, so "Tambah" leads straight to pairing.
 */
@Composable
private fun StatusTiles(state: HomeUiState, onOpenSensors: () -> Unit) {
    val gpsTile = when (state.gps) {
        GpsAvailability.READY -> TileValue(stringResource(R.string.home_tile_gps_ready), StatusTone.OK)
        GpsAvailability.NO_PERMISSION -> TileValue(
            stringResource(R.string.home_tile_gps_no_permission),
            StatusTone.DANGER,
        )
        GpsAvailability.DISABLED -> TileValue(stringResource(R.string.home_tile_gps_off), StatusTone.DANGER)
    }
    val kinds = SensorKind.entries
    val labels = listOf(stringResource(R.string.home_tile_gps)) + kinds.map { stringResource(it.tileLabel()) }
    val values = listOf(gpsTile) + kinds.map { sensorTileValue(state.sensors, it) }
    val typography = RideCompTheme.typography
    val tileWidth = { width: Dp -> (width - RideCompDimens.spacingXs * kinds.size) / labels.size }
    // On a narrow screen with a large font the words shrink a little; cut off they say nothing.
    FittingLabels(labels, typography.caption.copy(fontWeight = FontWeight.Bold), tileWidth) { labelStyle ->
        FittingLabels(values.map { it.text }, typography.navLabel, tileWidth) { valueStyle ->
            Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
                labels.forEachIndexed { index, label ->
                    val kind = kinds.getOrNull(index - 1)
                    StatusTile(
                        iconRes = kind?.tileIcon() ?: UiR.drawable.ic_location,
                        label = label,
                        value = values[index],
                        styles = labelStyle to valueStyle,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSensors.takeIf { kind != null },
                    )
                }
            }
        }
    }
}

private data class TileValue(val text: String, val tone: StatusTone)

@Composable
private fun sensorTileValue(sensors: List<SavedSensor>, kind: SensorKind): TileValue {
    val sensor = sensors.firstOrNull { kind in it.kinds }
    return when {
        sensor == null && kind == SensorKind.POWER ->
            TileValue(stringResource(R.string.home_tile_power_estimate), StatusTone.INACTIVE)
        sensor == null -> TileValue(stringResource(R.string.home_tile_none), StatusTone.INACTIVE)
        else -> TileValue(
            sensor.lastBatteryPercent?.let { stringResource(R.string.home_battery_percent, it) }
                ?: stringResource(R.string.home_tile_saved),
            if (sensor.isBatteryLow) StatusTone.WARN else StatusTone.OK,
        )
    }
}

@Composable
private fun StatusTile(
    @DrawableRes iconRes: Int,
    label: String,
    value: TileValue,
    styles: Pair<TextStyle, TextStyle>,
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = RideCompTheme.colors
    val tint = when (value.tone) {
        StatusTone.OK -> colors.ok
        StatusTone.WARN -> colors.warnText
        StatusTone.DANGER -> colors.danger
        StatusTone.INACTIVE -> colors.disabled
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
            .thenIf(onClick != null) { clickable(role = Role.Button) { onClick?.invoke() } }
            .padding(vertical = RideCompDimens.spacingS)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint)
        Text(
            text = label,
            style = styles.first,
            color = if (value.tone == StatusTone.INACTIVE) colors.textSecondary else colors.textPrimary,
            maxLines = 1,
        )
        Text(
            text = value.text,
            style = styles.second,
            color = if (value.tone == StatusTone.INACTIVE) colors.textSecondary else tint,
            maxLines = 1,
        )
    }
}

private fun SensorKind.tileIcon(): Int = when (this) {
    SensorKind.HEART_RATE -> UiR.drawable.ic_heart
    SensorKind.SPEED_CADENCE -> UiR.drawable.ic_cadence
    SensorKind.POWER -> UiR.drawable.ic_power
}

@StringRes
private fun SensorKind.tileLabel(): Int = when (this) {
    SensorKind.HEART_RATE -> R.string.home_tile_hr
    SensorKind.SPEED_CADENCE -> R.string.home_tile_cadence
    SensorKind.POWER -> R.string.home_tile_power
}

/** Last ride (13-UI-SCREENS #3): its line, name and day, then distance, moving time, average speed. */
@Composable
private fun LastRideCard(ride: Activity, state: HomeUiState, format: UnitFormatter, onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    RideCompCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            RideCardTitle(ride.name, state.lastRidePoints, modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_last_ride_title, relativeDay(ride.startedAtMs, state.nowMs)),
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
            Icon(
                painter = painterResource(UiR.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
        }
        RideCardStats(ride, format)
    }
}

/** The line of a ride beside its name, with [above] and [below] around the name. */
@Composable
private fun RideCardTitle(
    name: String,
    points: ImmutableList<MapPoint>?,
    modifier: Modifier = Modifier,
    below: String? = null,
    above: @Composable () -> Unit,
) {
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        // An empty box while the line loads; nothing for a ride without GPS.
        if (points == null || points.isNotEmpty()) {
            TrackSketch(
                points = points ?: persistentListOf(),
                description = "",
                modifier = Modifier.size(RideCompDimens.rideSketchSize),
                lineColor = colors.accent,
                contentPadding = RideCompDimens.spacingSm,
                backgroundColor = colors.surfaceRaised,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
        ) {
            above()
            Text(
                text = name,
                style = RideCompTheme.typography.cardTitle,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            below?.let { Text(it, style = RideCompTheme.typography.caption, color = colors.textSecondary) }
        }
    }
}

@Composable
private fun RideCardStats(ride: Activity, format: UnitFormatter) {
    Row {
        RideCardStat(format.distance(ride.totals.distanceM), format.distanceUnit, Modifier.weight(1f))
        RideCardStat(
            format.duration(ride.totals.movingS * Units.MS_PER_SECOND),
            stringResource(R.string.home_last_ride_moving),
            Modifier.weight(1f),
        )
        RideCardStat(
            format.speed(ride.totals.avgSpeedMps),
            stringResource(R.string.home_last_ride_avg, format.speedUnit),
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun RideCardStat(value: String, caption: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(text = value, style = RideCompTheme.typography.statValue, color = RideCompTheme.colors.textPrimary)
        Text(text = caption, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
    }
}

private val START_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm")

/** Shown when opening the app, never by a background job (12-FEATURE-SPECS §12.4, BAT-05). */
@Composable
private fun BackupNotice(reminder: BackupReminder, onEvent: (HomeUiEvent) -> Unit) {
    val (title, body, action) = when (reminder) {
        is BackupReminder.File -> Triple(
            pluralStringResource(R.plurals.home_backup_rides, reminder.newActivities, reminder.newActivities),
            reminder.daysSinceBackup?.toInt()?.let { pluralStringResource(R.plurals.home_backup_days, it, it) }
                ?: stringResource(R.string.home_backup_never),
            stringResource(R.string.home_backup_now),
        )
        is BackupReminder.DriveBehind -> Triple(
            pluralStringResource(R.plurals.home_backup_rides, reminder.rideCount, reminder.rideCount),
            stringResource(R.string.home_backup_behind),
            stringResource(R.string.home_backup_see),
        )
        BackupReminder.DrivePassword -> Triple(
            stringResource(R.string.home_backup_password),
            stringResource(R.string.home_backup_password_body),
            stringResource(R.string.home_backup_check),
        )
    }
    NoticeCard(
        iconRes = UiR.drawable.ic_cloud,
        tint = RideCompTheme.colors.warnText,
        title = title,
        body = body,
        action = action,
        onAction = { onEvent(HomeUiEvent.OpenBackup) },
        onDismiss = { onEvent(HomeUiEvent.SnoozeBackupReminder) },
    )
}

/** Leads to Settings → Map, where the rider picks the province (T16.12); the download and its progress live there. */
@Composable
private fun MapNotice(offer: MapRegionOffer, onOpenMaps: () -> Unit, onDismiss: () -> Unit) {
    val isUpdate = offer.state.status == MapRegionStatus.UPDATE_AVAILABLE
    NoticeCard(
        iconRes = UiR.drawable.ic_map,
        tint = RideCompTheme.colors.accent,
        title = stringResource(if (isUpdate) R.string.home_map_update_title else R.string.home_map_title),
        body = stringResource(if (isUpdate) R.string.home_map_update_body else R.string.home_map_body),
        action = stringResource(R.string.home_map_open),
        onAction = onOpenMaps,
        onDismiss = onDismiss,
    )
}

/** One line of news with one action; ✕ = later. */
@Composable
private fun NoticeCard(
    @DrawableRes iconRes: Int,
    tint: Color,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RideCompTheme.colors
    val isNarrow = isNarrow()
    val actionText: @Composable () -> Unit = {
        Text(text = action, style = RideCompTheme.typography.buttonSmall, color = colors.accent)
    }
    ClosableCard(stringResource(R.string.home_backup_later), onDismiss, onClick = onAction) {
        IconTile(iconRes, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = RideCompTheme.typography.cardTitle, color = colors.textPrimary)
            Text(text = body, style = RideCompTheme.typography.caption, color = colors.textSecondary)
            if (isNarrow) actionText()
        }
        if (!isNarrow) actionText()
    }
}

/** A card of Home with ✕, which is called [closeLabel]. */
@Composable
internal fun ClosableCard(
    closeLabel: String,
    onClose: () -> Unit,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    RideCompCard(contentPadding = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .thenIf(onClick != null) { clickable(role = Role.Button) { onClick?.invoke() } }
                    .padding(start = RideCompTheme.dimens.cardPaddingHorizontal)
                    .padding(vertical = RideCompDimens.spacingSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
                content = content,
            )
            Box(
                modifier = Modifier
                    .size(RideCompDimens.touchTargetMin)
                    .clickable(role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = closeLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_close),
                    contentDescription = null,
                    tint = RideCompTheme.colors.textSecondary,
                    modifier = Modifier.size(RideCompDimens.iconSize),
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun HomeScreenPreview() {
    RideCompPreview {
        HomeScreen(
            state = HomeUiState(
                battery = BatteryStatus(86, isCharging = false),
                update = PreviewRelease,
                installedVersion = "0.12.0",
                mapOffer = MapRegionOffer(
                    MapRegionState(
                        MapRegion("di-yogyakarta", "DI Yogyakarta", MapBounds(109.9, -8.4, 110.8, -7.5), emptyList()),
                        MapRegionStatus.NOT_INSTALLED,
                        download = null,
                        isHere = true,
                    ),
                    "maps-2026-11",
                ),
                sensors = persistentListOf(
                    SavedSensor("A", "HRM", setOf(SensorKind.HEART_RATE), lastBatteryPercent = 82),
                    SavedSensor("B", "CSC", setOf(SensorKind.SPEED_CADENCE), lastBatteryPercent = 12),
                ),
                trainingGoal = TrainingGoal(activityProfileId = 1, goal = TrainingGoalType.ENDURANCE),
                trainingDashboard = TrainingDashboard(
                    todayPlan = DailyPlan(
                        activityProfileId = 1,
                        date = LocalDate.now(),
                        dayType = TrainingDayType.EASY,
                        targetDurationS = 1_800,
                        reason = PlanReason.EASY_LOW_FORM,
                        generatedAtMs = 0,
                    ),
                    tomorrowPlan = null,
                    review = null,
                ),
            ),
            onEvent = {},
        )
    }
}

@ThemePreviews
@Composable
private fun RecoveryCardPreview() {
    val totals = RideTotals(movingS = 3_186, distanceM = 24_410.0, avgSpeedMps = 7.67)
    val ride = Activity(1, "u", "Gowes Pagi", ActivityStatus.PAUSED, 0, null, totals, 0)
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
            listOf(ride, ride.copy(endedAtMs = 1)).forEach {
                RecoveryCard(HomeUiState(recoverable = it), UnitFormatter(UnitSystem.METRIC), {}, {})
            }
        }
    }
}
