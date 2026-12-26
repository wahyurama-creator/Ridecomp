package com.ridecomp.feature.settings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapDetailRule
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.MapDetailSign
import com.ridecomp.feature.settings.viewmodel.MapDetailUiEvent
import com.ridecomp.feature.settings.viewmodel.MapDetailUiState
import com.ridecomp.feature.settings.viewmodel.MapDetailViewModel
import com.ridecomp.ui.component.Badge
import com.ridecomp.ui.component.BadgeTone
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.SegmentedTabs
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.map.PlaceKind
import com.ridecomp.ui.map.PlaceKindIcon
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.SmallScreenPreviews
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompMotion
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.persistentListOf
import org.koin.androidx.compose.koinViewModel

/** Above this the level names no longer fit four in a row, nor a label beside its text. */
private const val MAX_ONE_ROW_FONT_SCALE = 1.3f
private const val LEVELS_PER_ROW_LARGE_FONT = 2

/** Settings → Map: the level the maps use, opening the page with the examples. */
@Composable
internal fun MapDetailRow(choice: MapDetailChoice, advice: MapDetailAdvice, onClick: () -> Unit) {
    val detail = advice.levelOf(choice)
    val name = stringResource(detail.nameRes())
    Column {
        SectionHeader(stringResource(R.string.map_detail_title), horizontalPadding = RideCompDimens.none)
        ListCard {
            ListCardRow(
                title = if (choice.detail == null) stringResource(R.string.map_detail_row_auto, name) else name,
                subtitle = stringResource(detail.hintRes()),
                onClick = onClick,
                hasDivider = false,
                leading = {
                    MapPreviewImage(
                        detail.previewRes(RideCompTheme.colors.isDark),
                        MapPreviewPart.DETAIL,
                        Modifier
                            .width(RideCompDimens.mapPreviewRowWidth)
                            .clip(RoundedCornerShape(RideCompDimens.cornerRadius)),
                    )
                },
            )
        }
    }
}

/** Settings → Map → Map detail (T27.7). */
@Composable
fun MapDetailRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: MapDetailViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(MapDetailUiEvent.Resumed) }
    MapDetailScreen(state, viewModel::onEvent, onBack, modifier)
}

@Composable
internal fun MapDetailScreen(
    state: MapDetailUiState,
    onEvent: (MapDetailUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.map_detail_title),
        onBack = onBack,
        backLabel = stringResource(R.string.onboarding_back_label),
    ) {
        val advice = state.advice
        val shown = state.shown
        if (advice != null && shown != null) MapDetailContent(state, advice, shown, onEvent)
    }
    if (state.asked != null) HeavyDetailSheet(state.asked, state, onEvent)
}

@Composable
private fun MapDetailContent(
    state: MapDetailUiState,
    advice: MapDetailAdvice,
    shown: MapDetail,
    onEvent: (MapDetailUiEvent) -> Unit,
) {
    val isPreviewDark = state.isPreviewDark(isAppDark = RideCompTheme.colors.isDark)
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                bottom = RideCompDimens.screenPaddingBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        ListCard {
            SwitchRow(
                label = stringResource(R.string.map_detail_auto),
                isChecked = state.isAutomatic,
                onCheckedChange = { onEvent(MapDetailUiEvent.Automatic(it)) },
                description = advice.automaticText(),
            )
        }
        PreviewThemeChoice(isPreviewDark) { onEvent(MapDetailUiEvent.PreviewTheme(it)) }
        BigPreview(shown, isPreviewDark, state.signOf(shown))
        LevelChoice(shown, isPreviewDark) { onEvent(MapDetailUiEvent.Pick(it)) }
        LevelCard(shown, hasStuttered = state.signOf(shown) == MapDetailSign.STUTTERED)
        Note(stringResource(R.string.map_detail_estimate))
        Note(stringResource(R.string.map_detail_keeps_maps))
    }
}

/** The theme of the examples only: the maps follow the app. */
@Composable
private fun PreviewThemeChoice(isDark: Boolean, onSelect: (Boolean) -> Unit) {
    val tabs = persistentListOf(
        stringResource(R.string.display_theme_dark),
        stringResource(R.string.display_theme_light),
    )
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
        SegmentedTabs(tabs, selectedIndex = if (isDark) 0 else 1, onSelect = { onSelect(it == 0) })
        Note(
            stringResource(
                R.string.map_detail_theme_note,
                stringResource(R.string.settings_title),
                stringResource(R.string.settings_display),
            ),
        )
    }
}

@Composable
private fun BigPreview(detail: MapDetail, isDark: Boolean, sign: MapDetailSign?) {
    val description = stringResource(
        if (isDark) R.string.map_detail_preview_dark else R.string.map_detail_preview_light,
        stringResource(detail.nameRes()),
    )
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
        Box {
            MapPreviewImage(
                detail.previewRes(isDark),
                MapPreviewPart.WHOLE,
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
                    .semantics {
                        role = Role.Image
                        contentDescription = description
                    },
            )
            Crossfade(
                sign,
                // Where the example has no places.
                Modifier.align(Alignment.BottomStart).padding(RideCompDimens.spacingS),
                RideCompMotion.fade(),
                label = "mapDetailBadge",
            ) { shown ->
                when (shown) {
                    MapDetailSign.SUITED -> Badge(stringResource(R.string.map_detail_badge_suited), tone = BadgeTone.OK)
                    MapDetailSign.HEAVY -> Badge(stringResource(R.string.map_detail_badge_heavy), tone = BadgeTone.WARN)
                    MapDetailSign.STUTTERED ->
                        Badge(stringResource(R.string.map_detail_badge_stuttered), tone = BadgeTone.WARN)
                    null -> Unit
                }
            }
        }
        Text(
            text = stringResource(R.string.map_detail_preview_credit),
            style = RideCompTheme.typography.attribution,
            color = RideCompTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun LevelChoice(shown: MapDetail, isDark: Boolean, onPick: (MapDetail) -> Unit) {
    val levels = MapDetail.entries
    val perRow = if (isLargeFont()) LEVELS_PER_ROW_LARGE_FONT else levels.size
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        levels.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
                row.forEach { level ->
                    LevelThumbnail(level, isDark, isSelected = level == shown, { onPick(level) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LevelThumbnail(
    detail: MapDetail,
    isDark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall)
    val frame by animateColorAsState(
        if (isSelected) colors.accent else colors.divider,
        RideCompMotion.fade(),
        label = "mapDetailFrame",
    )
    val text by animateColorAsState(
        if (isSelected) colors.accent else colors.textSecondary,
        RideCompMotion.fade(),
        label = "mapDetailName",
    )
    Column(
        modifier = modifier
            .clip(shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        MapPreviewImage(
            detail.previewRes(isDark),
            MapPreviewPart.DETAIL,
            Modifier.fillMaxWidth().clip(shape).border(RideCompDimens.borderPreview, frame, shape),
        )
        Text(
            text = stringResource(detail.nameRes()),
            style = RideCompTheme.typography.caption,
            color = text,
            textAlign = TextAlign.Center,
        )
    }
}

/** What the level costs, whom it suits and what it shows. */
@Composable
private fun LevelCard(detail: MapDetail, hasStuttered: Boolean) {
    RideCompCard {
        AnimatedContent(
            detail,
            transitionSpec = {
                fadeIn(RideCompMotion.fade()) togetherWith fadeOut(RideCompMotion.fade()) using
                    SizeTransform { _, _ -> RideCompMotion.fade() }
            },
            label = "mapDetailCard",
        ) { level ->
            Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
                LevelTitle(level, hasStuttered)
                LabelledText(stringResource(R.string.map_detail_effect_label), level.effectText())
                LabelledText(stringResource(R.string.map_detail_fits_label), level.fitsText())
                ShownKinds(level.placeKinds())
            }
        }
    }
}

@Composable
private fun LevelTitle(detail: MapDetail, hasStuttered: Boolean) {
    val colors = RideCompTheme.colors
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(detail.nameRes()), style = RideCompTheme.typography.cardTitle, color = colors.textPrimary)
        Text(
            text = stringResource(if (hasStuttered) R.string.map_detail_proven_weight else detail.weightRes()),
            style = RideCompTheme.typography.caption,
            color = if (hasStuttered || detail > MapDetail.LIGHT) colors.warnText else colors.ok,
        )
    }
}

/** Side by side, or one below the other when the letters are large. */
@Composable
private fun LabelledText(label: String, text: String) {
    if (isLargeFont()) {
        Column {
            CardLabel(label)
            CardText(text)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            CardLabel(label, Modifier.width(RideCompDimens.mapDetailLabelWidth))
            CardText(text)
        }
    }
}

@Composable
private fun CardLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
}

@Composable
private fun CardText(text: String) {
    Text(text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textPrimary)
}

@Composable
private fun ColumnScope.ShownKinds(kinds: List<PlaceKind>) {
    CardLabel(stringResource(R.string.map_detail_kinds_label))
    if (kinds.isEmpty()) {
        CardText(stringResource(R.string.map_detail_kinds_off))
        return
    }
    FlowRow(
        modifier = Modifier.align(Alignment.Start),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        kinds.forEach { KindChip(it) }
    }
}

@Composable
private fun KindChip(kind: PlaceKind) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .background(colors.surfaceRaised)
            .padding(
                start = RideCompDimens.spacingXs,
                end = RideCompDimens.cardGap,
                top = RideCompDimens.spacingXs,
                bottom = RideCompDimens.spacingXs,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.chartLabelGap),
    ) {
        PlaceKindIcon(kind)
        Text(stringResource(kind.nameRes()), style = RideCompTheme.typography.caption, color = colors.textPrimary)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
}

@Composable
private fun isLargeFont(): Boolean = LocalDensity.current.fontScale > MAX_ONE_ROW_FONT_SCALE

/** Asked before a level that is heavy for this phone, or stuttered on it, is saved. The page behind shows it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeavyDetailSheet(detail: MapDetail, state: MapDetailUiState, onEvent: (MapDetailUiEvent) -> Unit) {
    RideCompBottomSheet(
        onDismissRequest = { onEvent(MapDetailUiEvent.DismissPick) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        HeavyDetailQuestion(detail, state.advice?.ramGb, detail in state.stutter.seen, onEvent)
    }
}

@Composable
private fun ColumnScope.HeavyDetailQuestion(
    detail: MapDetail,
    ramGb: Int?,
    hasStuttered: Boolean,
    onEvent: (MapDetailUiEvent) -> Unit,
) {
    val name = stringResource(detail.nameRes())
    MapQuestion(
        title = stringResource(R.string.map_detail_ask_title, name),
        text = if (hasStuttered || ramGb == null) {
            stringResource(R.string.map_detail_ask_stuttered, name)
        } else {
            stringResource(R.string.map_detail_ask_text, ramGb, name, MapDetailRule.minimumRamGb(detail))
        },
        confirm = stringResource(R.string.map_detail_ask_confirm, name),
        onConfirm = { onEvent(MapDetailUiEvent.ConfirmPick) },
        cancel = stringResource(R.string.backup_cancel),
        onCancel = { onEvent(MapDetailUiEvent.DismissPick) },
    )
}

@ThemePreviews
@SmallScreenPreviews
@Composable
private fun MapDetailPreview() {
    RideCompPreview {
        MapDetailScreen(
            MapDetailUiState(MapDetailChoice.AUTO, MapDetailAdvice(ramGb = 4)),
            onEvent = {},
            onBack = {},
        )
    }
}

@ThemePreviews
@Composable
private fun HeavyDetailPreview() {
    RideCompPreview {
        Column { HeavyDetailQuestion(MapDetail.FULL, ramGb = 4, hasStuttered = false, onEvent = {}) }
    }
}

@ThemePreviews
@Composable
private fun StutteredDetailPreview() {
    RideCompPreview {
        MapDetailScreen(
            MapDetailUiState(
                MapDetailChoice.FULL,
                MapDetailAdvice(ramGb = 4),
                stutter = MapStutter(setOf(MapDetail.FULL)),
            ),
            onEvent = {},
            onBack = {},
        )
    }
}
