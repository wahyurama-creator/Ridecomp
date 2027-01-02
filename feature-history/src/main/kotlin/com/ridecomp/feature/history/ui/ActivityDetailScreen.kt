package com.ridecomp.feature.history.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.StravaConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.StravaStatus
import com.ridecomp.core.model.StravaUploadError
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.usecase.ExportFormat
import com.ridecomp.core.usecase.RideLoss
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.ActivityDetailEffect
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiEvent
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiState
import com.ridecomp.feature.history.viewmodel.ActivityDetailViewModel
import com.ridecomp.feature.history.viewmodel.FileMessage
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.Badge
import com.ridecomp.ui.component.BadgeTone
import com.ridecomp.ui.component.BannerAction
import com.ridecomp.ui.component.CardTone
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.ErrorState
import com.ridecomp.ui.component.FoldIcon
import com.ridecomp.ui.component.IconSquareButton
import com.ridecomp.ui.component.IconTile
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.MenuAction
import com.ridecomp.ui.component.OverflowMenu
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.RideCompDialog
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.Step
import com.ridecomp.ui.component.StepList
import com.ridecomp.ui.component.TipCard
import com.ridecomp.ui.component.TrackSketch
import com.ridecomp.ui.component.ValueTone
import com.ridecomp.ui.map.MapSource
import com.ridecomp.ui.map.RouteMap
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Ride detail (T1.13, 13-UI-SCREENS #23) with export/share (T1.14) and the Strava guide link (T1.15). */
@Composable
fun ActivityDetailRoute(
    activityId: Long,
    onDeleted: () -> Unit,
    onOpenStravaHelp: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCreateSegment: (() -> Unit)? = null,
    onShareCard: (() -> Unit)? = null,
    tipContent: (@Composable () -> Unit)? = null,
    onOpenStravaSettings: () -> Unit = {},
    /** Heart-rate analysis (T11.5): pair a sensor, set HR max. */
    onOpenSensors: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    /** The "Results" card (T11.7), from the app: shown below the totals. */
    resultsContent: (@Composable () -> Unit)? = null,
    /** "Sedikit lagi" (T39.4): the nearest badge, below the totals of the newest ride. */
    almostThereContent: (@Composable () -> Unit)? = null,
    /** The workout against its plan (T23.4). */
    onOpenWorkoutResult: () -> Unit = {},
    /** Comparison with another ride on the route (T29.2); null when this is the only one. */
    onCompare: (otherId: Long?) -> Unit = {},
    /** Climb data is downloaded on the Maps screen (T27.3c). */
    onOpenMaps: () -> Unit = {},
    /** Title, bike and note (T10.32). */
    onEdit: () -> Unit = {},
    /** The ride records again (T37.3): to the ride page. */
    onContinued: () -> Unit = {},
    /** Opened again but not recording: to the home page. */
    onContinueFailed: () -> Unit = {},
    /** The ride was saved just now: [onRewarded] follows if it brought a streak or badges (T39.4). */
    isSavedJustNow: Boolean = false,
    onRewarded: () -> Unit = {},
    viewModel: ActivityDetailViewModel = koinViewModel { parametersOf(activityId) },
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mapSource by viewModel.mapSource.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(ActivityDetailUiEvent.Shown)
        if (isSavedJustNow) viewModel.onEvent(ActivityDetailUiEvent.SavedJustNow)
        onPauseOrDispose {}
    }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            ActivityDetailEffect.Deleted -> onDeleted()
            ActivityDetailEffect.Continued -> onContinued()
            ActivityDetailEffect.ContinueFailed -> onContinueFailed()
            ActivityDetailEffect.Rewarded -> onRewarded()
        }
    }
    val scope = rememberCoroutineScope()
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.FIT.mimeType),
    ) { uri -> uri?.let { viewModel.onEvent(ActivityDetailUiEvent.SaveTo(ExportFormat.FIT, it.toString())) } }
    ActivityDetailScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onSaveFit = {
            scope.launch { viewModel.suggestedFileName(ExportFormat.FIT)?.let(saveLauncher::launch) }
        },
        onOpenStravaHelp = onOpenStravaHelp,
        onBack = onBack,
        onCreateSegment = onCreateSegment,
        onShareCard = onShareCard,
        tipContent = tipContent,
        onOpenStravaSettings = onOpenStravaSettings,
        mapSource = mapSource,
        onOpenSensors = onOpenSensors,
        onOpenProfile = onOpenProfile,
        resultsContent = resultsContent,
        almostThereContent = almostThereContent,
        onOpenWorkoutResult = onOpenWorkoutResult,
        onCompare = onCompare,
        onOpenMaps = onOpenMaps,
        onEdit = onEdit,
        onOpenStravaActivity = { stravaId ->
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, "${StravaConfig.ACTIVITY_URL_PREFIX}$stravaId".toUri()),
                )
            } catch (_: ActivityNotFoundException) {
                // No browser: the row keeps saying the ride is on Strava.
            }
        },
        modifier = modifier,
    )
}

@Composable
fun ActivityDetailScreen(
    state: ActivityDetailUiState,
    onEvent: (ActivityDetailUiEvent) -> Unit,
    onSaveFit: () -> Unit,
    onOpenStravaHelp: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    /** Opens the segment editor (T4.2); null hides the action. */
    onCreateSegment: (() -> Unit)? = null,
    /** Opens the share card editor (T4.5); null hides the action. */
    onShareCard: (() -> Unit)? = null,
    /** The export tip of the guide (Phase 4G), from the app. */
    tipContent: (@Composable () -> Unit)? = null,
    /** Strava (T5.3): connect first, or open the uploaded activity. */
    onOpenStravaSettings: () -> Unit = {},
    onOpenStravaActivity: (Long) -> Unit = {},
    /** Draws the track on the online map instead of the sketch (D-90). */
    mapSource: MapSource = MapSource(),
    /** Heart-rate analysis (T11.5): pair a sensor, set HR max. */
    onOpenSensors: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    /** The "Results" card (T11.7), from the app: shown below the totals. */
    resultsContent: (@Composable () -> Unit)? = null,
    /** "Sedikit lagi" (T39.4): the nearest badge, below the totals of the newest ride. */
    almostThereContent: (@Composable () -> Unit)? = null,
    /** The workout against its plan (T23.4). */
    onOpenWorkoutResult: () -> Unit = {},
    /** Comparison with another ride on the route (T29.2); null when this is the only one. */
    onCompare: (otherId: Long?) -> Unit = {},
    /** Climb data is downloaded on the Maps screen (T27.3c). */
    onOpenMaps: () -> Unit = {},
    /** Title, bike and note (T10.32). */
    onEdit: () -> Unit = {},
) {
    val activity = state.activity
    ScreenScaffold(
        modifier = modifier,
        title = activity?.name ?: stringResource(R.string.detail_title),
        subtitle = activity?.let { rideStartLabel(it.startedAtMs) },
        onBack = onBack,
        backLabel = stringResource(R.string.detail_back),
        banner = state.message?.let { message ->
            { MessageBanner(message, onShown = { onEvent(ActivityDetailUiEvent.MessageShown) }) }
        },
        action = { HeaderActions(state, onEvent, onEdit) },
    ) {
        when {
            state.isMissing -> ErrorState(message = stringResource(R.string.detail_not_found))
            activity != null -> {
                val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
                // Lazy (T11.2): sections below the screen are composed only when they scroll in, and the map
                // is released while scrolled away. Empty items would still get a gap, so they are left out.
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = RideCompDimens.screenPaddingHorizontal,
                        end = RideCompDimens.screenPaddingHorizontal,
                        bottom = RideCompDimens.screenPaddingBottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
                ) {
                    // One item: the route arrives after the totals, and a separate item inserted above the
                    // first visible one would open the page scrolled past the map. The results may stay empty:
                    // inside the column they leave no gap.
                    item(key = ITEM_HEADER) {
                        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
                            StravaOutdatedCard(
                                state,
                                activity.totals,
                                format,
                                onEvent,
                                onOpenStravaSettings,
                                onOpenStravaActivity,
                            )
                            if (state.route.size >= MIN_LINE_POINTS) RouteSketch(state, mapSource)
                            RideHeadline(activity.totals, format)
                            RideNoteCard(state.bike, activity.note)
                            almostThereContent?.invoke()
                            state.workoutResult?.let { WorkoutResultCard(it, onOpenWorkoutResult) }
                            state.comparable?.let { RideComparisonEntry(it, format, onCompare) }
                            resultsContent?.invoke()
                        }
                    }
                    onShareCard?.let { item(key = ITEM_SHARE) { ShareCardEntry(it) } }
                    items(state.sections, key = { it.kind }) { section ->
                        SectionCard(state, section, format, onEvent, onOpenProfile, onOpenMaps)
                    }
                    state.powerZones?.takeIf { it.isEstimatedPower }?.let { zones ->
                        item(key = ITEM_ESTIMATED_POWER_ZONES) { EstimatedPowerZonesCard(zones, format, onOpenProfile) }
                    }
                    if (state.isHeartRateTipShown) {
                        item(key = ITEM_HEART_RATE_TIP) {
                            TipCard(
                                title = stringResource(R.string.detail_hr_tip_title),
                                text = stringResource(R.string.detail_hr_tip_text),
                                learnMoreLabel = stringResource(R.string.detail_hr_tip_open_sensors),
                                closeLabel = stringResource(R.string.detail_hr_tip_close),
                                onLearnMore = onOpenSensors,
                                onClose = { onEvent(ActivityDetailUiEvent.DismissHeartRateTip) },
                                iconRes = UiR.drawable.ic_heart,
                                iconTint = RideCompTheme.colors.danger,
                            )
                        }
                    }
                    if (state.laps.size >= MIN_LAPS) item(key = ITEM_LAPS) { Laps(state, format) }
                    tipContent?.let { item(key = ITEM_TIP) { it() } }
                    item(key = ITEM_EXPORT) {
                        ExportSection(state, onEvent, onSaveFit, onOpenStravaHelp) {
                            StravaRow(state, onEvent, onOpenStravaSettings, onOpenStravaActivity)
                        }
                    }
                    item(key = ITEM_MORE) { MoreSection(state.loss, onEvent, onCreateSegment) }
                }
            }
        }
    }
}

/** Date and time under the title of a ride's page. */
@Composable
internal fun rideStartLabel(startedAtMs: Long): String = START_FORMAT.withLocale(LocalConfiguration.current.locales[0])
    .format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()))

/** The pencil, and the menu of a ride that can still go on. */
@Composable
private fun HeaderActions(state: ActivityDetailUiState, onEvent: (ActivityDetailUiEvent) -> Unit, onEdit: () -> Unit) {
    if (state.activity == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        IconSquareButton(
            iconRes = UiR.drawable.ic_edit,
            contentDescription = stringResource(R.string.edit_ride_title),
            onClick = onEdit,
            tint = RideCompTheme.colors.textPrimary,
        )
        if (state.canContinue && !state.isWorking) {
            ContinueMenu(state.isOnStrava) { onEvent(ActivityDetailUiEvent.ContinueRide) }
        }
    }
}

/** "Lanjutkan ride ini", asked once: the ride records at once. [isOnStrava]: says what is left to do there. */
@Composable
private fun ContinueMenu(isOnStrava: Boolean, onContinue: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.detail_continue)
    OverflowMenu(persistentListOf(MenuAction(label, UiR.drawable.ic_play) { isAsking = true }))
    if (isAsking) {
        RideCompDialog(
            title = stringResource(R.string.detail_continue_title),
            subtitle = stringResource(
                if (isOnStrava) R.string.detail_continue_strava_text else R.string.detail_continue_text,
            ),
            confirmLabel = stringResource(R.string.detail_continue_confirm),
            dismissLabel = stringResource(R.string.detail_cancel),
            onConfirm = {
                isAsking = false
                onContinue()
            },
            onDismiss = { isAsking = false },
            iconRes = UiR.drawable.ic_play,
            content = if (isOnStrava) {
                {
                    StepList(
                        persistentListOf(
                            Step(stringResource(R.string.detail_continue_strava_step_1)),
                            Step(stringResource(R.string.detail_continue_strava_step_2)),
                        ),
                    )
                }
            } else {
                null
            },
        )
    }
}

private val START_FORMAT: DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(
    FormatStyle.MEDIUM,
    FormatStyle.SHORT,
)

/**
 * The ride's line: on the online map while there is internet or from the tile cache (D-90, T11.11), else
 * without tiles with start in green and finish in accent; hidden without GPS.
 */
@Composable
private fun RouteSketch(state: ActivityDetailUiState, mapSource: MapSource) {
    if (mapSource.hasTiles) {
        RouteMap(
            isOnline = mapSource.isOnline,
            isCached = mapSource.isCached,
            regionPaths = persistentListOf(),
            route = state.route,
            gaps = state.routeGaps,
            description = stringResource(R.string.detail_route),
            modifier = Modifier
                .fillMaxWidth()
                .height(RideCompDimens.routeMapHeight)
                .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard)),
        )
        return
    }
    TrackSketch(
        points = state.route,
        description = stringResource(R.string.detail_route),
        lineColor = RideCompTheme.colors.accent,
        hasEndpoints = true,
        gaps = state.routeGaps,
        modifier = Modifier.height(RideCompDimens.routeSketchHeight),
    )
}

/** "Bagikan sebagai gambar": the one highlighted action of the screen (13-UI-SCREENS #21). */
@Composable
private fun ShareCardEntry(onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    RideCompCard(tone = CardTone.ACCENT, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            IconTile(UiR.drawable.ic_share)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.detail_share_card_title),
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.detail_share_card_subtitle),
                    style = RideCompTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
            Icon(
                painter = painterResource(UiR.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
        }
    }
}

/** A line needs two points; a lap table, two laps. */
private const val MIN_LINE_POINTS = 2
private const val MIN_LAPS = 2

/** Keys of the page's fixed items (the sections are keyed by their kind). */
private const val ITEM_HEADER = "header"
private const val ITEM_SHARE = "share"
private const val ITEM_LAPS = "laps"
private const val ITEM_HEART_RATE_TIP = "heart_rate_tip"
private const val ITEM_ESTIMATED_POWER_ZONES = "estimated_power_zones"
private const val ITEM_TIP = "tip"
private const val ITEM_EXPORT = "export"
private const val ITEM_MORE = "more"

/**
 * Lap list (Fase 18: one compact card per lap, replacing the dense table — 02-DESIGN §3.7,
 * T18.1 PLAN.md §2.5). The fastest lap gets an accent [Badge] (not by color alone, A11Y-02).
 */
@Composable
private fun Laps(state: ActivityDetailUiState, format: UnitFormatter) {
    val fastest = state.laps.maxByOrNull { it.avgSpeedMps }
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
        SectionHeader(stringResource(R.string.detail_laps), horizontalPadding = RideCompDimens.none)
        state.laps.forEach { lap ->
            LapCard(lap, format, isFastest = lap == fastest)
        }
    }
}

@Composable
private fun LapCard(lap: Lap, format: UnitFormatter, isFastest: Boolean) {
    val colors = RideCompTheme.colors
    RideCompCard(tone = if (isFastest) CardTone.ACCENT else CardTone.NORMAL) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            Text(
                text = stringResource(R.string.detail_lap_row, lap.index + 1),
                style = RideCompTheme.typography.bodyStrong,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (isFastest) Badge(text = stringResource(R.string.detail_lap_fastest), tone = BadgeTone.ACCENT)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingM)) {
            LapStat(format.distance(lap.distanceM), format.distanceUnit)
            LapStat(format.duration(lap.movingS * Units.MS_PER_SECOND), stringResource(R.string.history_moving))
            LapStat(format.speed(lap.avgSpeedMps), format.speedUnit)
            lap.avgHeartRateBpm?.let { LapStat(format.integer(it), stringResource(R.string.detail_unit_bpm)) }
        }
    }
}

@Composable
private fun LapStat(value: String, unit: String) {
    val colors = RideCompTheme.colors
    Column {
        Text(text = value, style = RideCompTheme.typography.bodyStrong, color = colors.textPrimary)
        Text(text = unit, style = RideCompTheme.typography.caption, color = colors.textSecondary)
    }
}

/** Files and Strava: one list, each row says what the file is for. */
@Composable
private fun ExportSection(
    state: ActivityDetailUiState,
    onEvent: (ActivityDetailUiEvent) -> Unit,
    onSaveFit: () -> Unit,
    onOpenStravaHelp: () -> Unit,
    stravaRow: @Composable () -> Unit,
) {
    val colors = RideCompTheme.colors

    // One file action at a time; the rows stay visible while a file is made.
    fun guarded(action: () -> Unit): () -> Unit = { if (!state.isWorking) action() }
    Column {
        SectionHeader(stringResource(R.string.detail_section_export), horizontalPadding = RideCompDimens.none)
        ListCard {
            stravaRow()
            ListCardRow(
                title = stringResource(R.string.detail_send_fit_title),
                subtitle = stringResource(R.string.detail_send_fit_subtitle),
                onClick = guarded { onEvent(ActivityDetailUiEvent.Share(ExportFormat.FIT)) },
                leading = { IconTile(UiR.drawable.ic_share) },
            )
            ListCardRow(
                title = stringResource(R.string.detail_save_fit_title),
                subtitle = stringResource(R.string.detail_save_fit_subtitle),
                value = state.activity?.fitExportedAtMs?.let { stringResource(R.string.history_fit_exported) },
                valueTone = ValueTone.OK,
                onClick = guarded(onSaveFit),
                leading = { IconTile(UiR.drawable.ic_download) },
            )
            ListCardRow(
                title = stringResource(R.string.detail_send_gpx_title),
                subtitle = stringResource(R.string.detail_send_gpx_subtitle),
                onClick = guarded { onEvent(ActivityDetailUiEvent.Share(ExportFormat.GPX)) },
                leading = { IconTile(UiR.drawable.ic_map) },
            )
            ListCardRow(
                title = stringResource(R.string.detail_strava_help),
                subtitle = stringResource(R.string.detail_strava_help_subtitle),
                onClick = onOpenStravaHelp,
                leading = { IconTile(UiR.drawable.ic_info, tint = colors.ok) },
            )
            FormatHelp()
        }
    }
}

/**
 * Upload to Strava (T5.3): connect first when needed, then one tap; while the ride is on its way the row
 * says where it is, and once on Strava it opens the activity.
 */
@Composable
private fun StravaRow(
    state: ActivityDetailUiState,
    onEvent: (ActivityDetailUiEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActivity: (Long) -> Unit,
) {
    val row = state.stravaRowLook(onEvent, onOpenSettings, onOpenActivity) ?: return
    val colors = RideCompTheme.colors
    ListCardRow(
        title = stringResource(row.titleRes),
        subtitle = stringResource(row.subtitleRes),
        value = if (row.isDone) stringResource(R.string.detail_strava_sent) else null,
        valueTone = ValueTone.OK,
        onClick = row.onClick,
        leading = {
            IconTile(
                if (row.isDone) UiR.drawable.ic_check else UiR.drawable.ic_upload,
                tint = when {
                    row.isDone -> colors.ok
                    row.isFailed -> colors.danger
                    else -> colors.accent
                },
            )
        },
    )
}

/**
 * What the Strava row says and does; null hides it: a build without Strava (D-82), still loading, or
 * [StravaOutdatedCard] says it already.
 */
private fun ActivityDetailUiState.stravaRowLook(
    onEvent: (ActivityDetailUiEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActivity: (Long) -> Unit,
): StravaRowLook? {
    if (!hasStrava || outdatedOnStrava != null) return null
    val upload = stravaUpload
    val stravaId = upload?.stravaActivityId
    val isConnected = stravaStatus is StravaStatus.Connected
    return when {
        upload?.state?.isOnStrava == true && stravaId != null -> StravaRowLook(
            R.string.detail_strava_view,
            R.string.detail_strava_on_strava,
            onClick = { onOpenActivity(stravaId) },
            isDone = true,
        )
        !isConnected -> StravaRowLook(
            R.string.detail_strava_upload,
            R.string.detail_strava_connect_first,
            onOpenSettings,
        )
        upload?.state == StravaUploadState.PROCESSING ->
            StravaRowLook(R.string.detail_strava_upload, R.string.detail_strava_processing, onClick = null)
        upload?.state == StravaUploadState.QUEUED -> StravaRowLook(
            R.string.detail_strava_upload,
            upload.error.queuedText(),
            onClick = { onEvent(ActivityDetailUiEvent.UploadToStrava) },
        )
        upload?.state == StravaUploadState.FAILED -> StravaRowLook(
            R.string.detail_strava_retry,
            upload.error.failedText(),
            onClick = { onEvent(ActivityDetailUiEvent.UploadToStrava) },
            isFailed = true,
        )
        else -> StravaRowLook(
            R.string.detail_strava_upload,
            R.string.detail_strava_upload_subtitle,
            onClick = { onEvent(ActivityDetailUiEvent.UploadToStrava) },
        )
    }
}

private class StravaRowLook(
    @param:StringRes val titleRes: Int,
    @param:StringRes val subtitleRes: Int,
    val onClick: (() -> Unit)?,
    val isDone: Boolean = false,
    val isFailed: Boolean = false,
)

@StringRes
internal fun StravaUploadError?.queuedText(): Int = when (this) {
    StravaUploadError.OFFLINE -> R.string.detail_strava_waiting_internet
    StravaUploadError.RATE_LIMITED, StravaUploadError.SERVER -> R.string.detail_strava_busy
    StravaUploadError.NOT_CONNECTED, StravaUploadError.REJECTED, StravaUploadError.FILE, null ->
        R.string.detail_strava_sending
}

@StringRes
internal fun StravaUploadError?.failedText(): Int = when (this) {
    StravaUploadError.NOT_CONNECTED -> R.string.detail_strava_failed_account
    StravaUploadError.REJECTED -> R.string.detail_strava_failed_rejected
    StravaUploadError.FILE -> R.string.detail_strava_failed_file
    StravaUploadError.OFFLINE, StravaUploadError.RATE_LIMITED, StravaUploadError.SERVER, null ->
        R.string.detail_strava_failed
}

/** "Apa itu FIT dan GPX?": opens in place, so a new rider can choose without leaving the screen. */
@Composable
private fun FormatHelp() {
    val colors = RideCompTheme.colors
    var isOpen by rememberSaveable { mutableStateOf(false) }
    ListCardRow(
        title = stringResource(R.string.detail_formats_title),
        subtitle = stringResource(R.string.detail_formats_subtitle),
        onClick = { isOpen = !isOpen },
        hasDivider = false,
        hasChevron = false,
        leading = { IconTile(UiR.drawable.ic_help, tint = colors.ok) },
        trailing = { FoldIcon(isOpen) },
    )
    if (isOpen) {
        Column(
            modifier = Modifier.padding(
                start = RideCompDimens.cardPaddingHorizontal,
                end = RideCompDimens.cardPaddingHorizontal,
                bottom = RideCompDimens.cardPaddingVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            FormatInfo(stringResource(R.string.detail_format_fit), stringResource(R.string.detail_format_fit_text))
            FormatInfo(stringResource(R.string.detail_format_gpx), stringResource(R.string.detail_format_gpx_text))
            Text(
                text = stringResource(R.string.detail_formats_advice),
                style = RideCompTheme.typography.caption,
                color = colors.ok,
            )
        }
    }
}

/** A format name as a small badge, then what the file holds and where it goes. */
@Composable
private fun FormatInfo(name: String, text: String) {
    val colors = RideCompTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        Text(
            text = name,
            style = RideCompTheme.typography.navLabel,
            color = colors.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .width(RideCompDimens.formatBadgeWidth)
                .clip(RoundedCornerShape(RideCompDimens.cornerRadius))
                .background(colors.accentTint)
                .padding(vertical = RideCompDimens.spacingXs),
        )
        Text(
            text = text,
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MoreSection(loss: RideLoss?, onEvent: (ActivityDetailUiEvent) -> Unit, onCreateSegment: (() -> Unit)?) {
    var isDeleteDialogShown by remember { mutableStateOf(false) }
    Column {
        SectionHeader(stringResource(R.string.detail_section_more), horizontalPadding = RideCompDimens.none)
        ListCard {
            onCreateSegment?.let {
                ListCardRow(
                    title = stringResource(R.string.detail_create_segment),
                    subtitle = stringResource(R.string.detail_create_segment_subtitle),
                    onClick = it,
                    leading = { IconTile(UiR.drawable.ic_trophy, tint = RideCompTheme.colors.warnText) },
                )
            }
            ListCardRow(
                title = stringResource(R.string.detail_save_as_route_title),
                subtitle = stringResource(R.string.detail_save_as_route_subtitle),
                onClick = { onEvent(ActivityDetailUiEvent.SaveAsRoute) },
                leading = { IconTile(UiR.drawable.ic_nav_routes, tint = RideCompTheme.colors.accent) },
            )
            ListCardRow(
                title = stringResource(R.string.detail_delete),
                onClick = {
                    isDeleteDialogShown = true
                    onEvent(ActivityDetailUiEvent.DeleteAsked)
                },
                hasDivider = false,
                hasChevron = false,
                isDestructive = true,
                leading = { IconTile(UiR.drawable.ic_trash, tint = RideCompTheme.colors.danger) },
            )
        }
    }
    if (isDeleteDialogShown && loss != null) {
        ConfirmDialog(
            title = stringResource(R.string.detail_delete_title),
            message = stringResource(R.string.detail_delete_message) + lossText(loss),
            confirmLabel = stringResource(R.string.detail_delete),
            dismissLabel = stringResource(R.string.detail_cancel),
            onConfirm = {
                isDeleteDialogShown = false
                onEvent(ActivityDetailUiEvent.Delete)
            },
            onDismiss = { isDeleteDialogShown = false },
        )
    }
}

/**
 * " Badge yang ikut hilang: Maraton, 50 km, Stempel Medan, dan 2 lainnya. Streak turun dari 6 ke 3 minggu.";
 * empty when nothing goes.
 */
@Composable
private fun lossText(loss: RideLoss): String {
    val badges = loss.badges
    val more = badges.size - LOST_BADGES_NAMED
    val names = badges.take(LOST_BADGES_NAMED).map { lostBadgeName(it) } +
        listOfNotNull(if (more > 0) pluralStringResource(R.plurals.detail_delete_badges_more, more, more) else null)
    val sentences = listOfNotNull(
        if (badges.isEmpty()) null else stringResource(R.string.detail_delete_badges, names.joinToString()),
        loss.streak?.let { (from, to) ->
            if (to == 0) {
                pluralStringResource(R.plurals.detail_delete_streak_gone, from, from)
            } else {
                pluralStringResource(R.plurals.detail_delete_streak, to, from, to)
            }
        },
    )
    return sentences.joinToString("") { " $it" }
}

private const val LOST_BADGES_NAMED = 3

@Composable
private fun MessageBanner(message: FileMessage, onShown: () -> Unit) {
    val (text, severity) = when (message) {
        FileMessage.EXPORT_FAILED -> stringResource(R.string.detail_export_failed) to AlertSeverity.DANGER
        FileMessage.SAVED -> stringResource(R.string.detail_saved_copy) to AlertSeverity.OK
        FileMessage.ROUTE_SAVED -> stringResource(R.string.detail_route_saved) to AlertSeverity.OK
        FileMessage.ROUTE_FAILED -> stringResource(R.string.detail_route_save_failed) to AlertSeverity.DANGER
        FileMessage.CONTINUE_NOT_ALLOWED -> stringResource(R.string.detail_continue_not_allowed) to AlertSeverity.DANGER
        FileMessage.CONTINUE_NO_LOCATION -> stringResource(R.string.detail_continue_no_location) to AlertSeverity.DANGER
    }
    AlertBanner(
        message = text,
        severity = severity,
        actions = listOf(BannerAction(stringResource(R.string.detail_ok), onShown)),
    )
}

@ThemePreviews
@Composable
private fun ActivityDetailMissingPreview() {
    RideCompPreview {
        ActivityDetailScreen(
            state = ActivityDetailUiState(isMissing = true),
            onEvent = {},
            onSaveFit = {},
            onOpenStravaHelp = {},
        )
    }
}
