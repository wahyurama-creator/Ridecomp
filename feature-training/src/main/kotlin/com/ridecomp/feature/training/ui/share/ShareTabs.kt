package com.ridecomp.feature.training.ui.share

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.engine.share.MixedColor
import com.ridecomp.core.engine.share.ShareColors
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.core.engine.share.ShareNeed
import com.ridecomp.core.engine.share.ShareStat
import com.ridecomp.core.engine.share.ShareStyle
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

@Composable
internal fun TabContent(tab: EditTab, source: CardSource, card: GalleryCard, actions: ShareCardActions) {
    val design = card.design
    val style = source.state.styleOf(card)
    val edit = Editing(actions.onEvent)
    when (tab) {
        EditTab.PHOTO -> PhotoTab(design, style.photo, edit, actions.onPickPhoto)
        EditTab.ELEMENTS -> ElementsTab(source, card, edit)
        EditTab.TEXT -> TextTab(source, design, style, edit)
        EditTab.COLOR -> ColorTab(style.colors ?: design.ownColors(source.facts), edit)
        EditTab.GLASS -> GlassTab(style, edit)
        EditTab.CORNERS -> CornersTab(style, edit)
        EditTab.DATA -> DataTab(source, design, style, edit)
        EditTab.SIZE -> SizeTab(style.format, edit)
        EditTab.SAVED -> SavedTab(source, card, style, actions.onEvent)
    }
}

/** Sends changes of the look; [drag] ones are one undo step until [done]. */
internal class Editing(private val onEvent: (ShareCardUiEvent) -> Unit) {
    fun once(change: ShareStyle.() -> ShareStyle) = onEvent(ShareCardUiEvent.Edit(change = change))

    fun drag(name: String, change: ShareStyle.() -> ShareStyle) = onEvent(ShareCardUiEvent.Edit(name, change))

    fun done() = onEvent(ShareCardUiEvent.EndGesture)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Chips(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) { content() }
}

/** What the colour tab changes. */
private enum class ColorPart(@StringRes val labelRes: Int) {
    READY(R.string.share_color_ready),
    BACKGROUND(R.string.share_color_background),
    LINE(R.string.share_color_line),
}

@Composable
private fun ColorTab(colors: ShareColors, edit: Editing) {
    var part by rememberSaveable { mutableStateOf(ColorPart.READY) }
    Chips {
        ColorPart.entries.forEach { PillChip(stringResource(it.labelRes), it == part, { part = it }) }
    }
    if (part == ColorPart.READY) Presets(colors, edit) else Mixer(colors, isLine = part == ColorPart.LINE, edit)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Presets(colors: ShareColors, edit: Editing) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ShareColors.PRESETS.forEach { preset ->
            val name = stringResource(preset.labelRes())
            Box(
                modifier = Modifier
                    .size(RideCompDimens.touchTargetMin)
                    .clip(CircleShape)
                    .selectable(preset == colors, role = Role.RadioButton) { edit.once { copy(colors = preset) } }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(RideCompDimens.swatchSize)
                        .chosenBorder(preset == colors, CircleShape)
                        .padding(RideCompDimens.spacingXs)
                        .background(Color(preset.background), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(RideCompDimens.spacingSm).background(Color(preset.line), CircleShape)) }
            }
        }
    }
}

/** Two sliders for the background or the line; text colours follow by themselves. */
@Composable
private fun Mixer(colors: ShareColors, isLine: Boolean, edit: Editing) {
    val color = if (isLine) colors.line else colors.background
    // Black, white and grey have no hue: the slider stays where the rider left it.
    var picked by remember(isLine) { mutableStateOf(MixedColor.of(color)) }
    val shown = picked.takeIf { it.argb == color } ?: MixedColor.of(color)
    val change = { next: MixedColor ->
        picked = next
        edit.drag(if (isLine) "line" else "background") {
            copy(colors = if (isLine) colors.copy(line = next.argb) else colors.copy(background = next.argb))
        }
    }
    CardSlider(
        label = stringResource(R.string.share_color_hue),
        value = shown.hue,
        onChange = { change(shown.copy(hue = it)) },
        onDone = edit::done,
        track = Brush.horizontalGradient(HUES.map { Color(MixedColor(it, FULL_COLOR).argb) }),
    )
    CardSlider(
        label = stringResource(R.string.share_color_shade),
        value = shown.shade,
        onChange = { change(shown.copy(shade = it)) },
        onDone = edit::done,
        track = Brush.horizontalGradient(SHADES.map { Color(shown.copy(shade = it).argb) }),
    )
}

@Composable
private fun GlassTab(style: ShareStyle, edit: Editing) {
    PercentSlider(
        stringResource(R.string.share_glass_blur),
        style.blurPercent,
        { edit.drag("blur") { copy(blurPercent = it) } },
        edit::done,
    )
    PercentSlider(
        stringResource(R.string.share_glass_dark),
        style.darkPercent,
        { edit.drag("dark") { copy(darkPercent = it) } },
        edit::done,
    )
}

@Composable
private fun CornersTab(style: ShareStyle, edit: Editing) {
    PercentSlider(
        stringResource(R.string.share_corner_card),
        style.cardCornerPercent,
        { edit.drag("card corner") { copy(cardCornerPercent = it) } },
        edit::done,
    )
    PercentSlider(
        stringResource(R.string.share_corner_content),
        style.contentCornerPercent,
        { edit.drag("content corner") { copy(contentCornerPercent = it) } },
        edit::done,
    )
}

@Composable
private fun DataTab(source: CardSource, design: ShareDesign, style: ShareStyle, edit: Editing) {
    val stats = source.state.stats
    val canChoose = design.elements.any { it in STAT_ELEMENTS } && design != ShareDesign.EVENT_RESULT
    if (canChoose) {
        val shown = style.statsFor(design, stats)
        Chips {
            stats.filterNot { design.isDistanceHero && it == ShareStat.DISTANCE }.forEach { stat ->
                PillChip(
                    text = stringResource(stat.titleRes()),
                    isSelected = stat in shown,
                    onClick = { edit.once { toggled(stat, design, stats) } },
                    isToggle = true,
                )
            }
        }
    }
    val hasRoute = ShareElement.ROUTE in design.elements || ShareNeed.MAP in design.needs
    if (hasRoute) {
        SwitchRow(
            label = stringResource(R.string.share_hide_ends),
            description = stringResource(R.string.share_hide_ends_hint),
            isChecked = style.isEndsHidden,
            onCheckedChange = { edit.once { copy(isEndsHidden = it) } },
        )
    }
    if (!hasRoute && !canChoose) {
        Text(
            stringResource(R.string.share_data_fixed),
            style = RideCompTheme.typography.body,
            color = RideCompTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun SizeTab(format: ShareFormat, edit: Editing) {
    Chips {
        ShareFormat.entries.forEach { choice ->
            PillChip(
                text = stringResource(choice.labelRes()),
                isSelected = choice == format,
                onClick = { edit.once { copy(format = choice) } },
            )
        }
    }
}

private val STAT_ELEMENTS =
    setOf(ShareElement.STATS, ShareElement.STAT_1, ShareElement.STAT_2, ShareElement.STAT_3)
private const val FULL_COLOR = 0.7f
private const val STEPS = 12
private val HUES = List(STEPS + 1) { it.toFloat() / STEPS }
private val SHADES = listOf(0f, FULL_COLOR, 1f)
