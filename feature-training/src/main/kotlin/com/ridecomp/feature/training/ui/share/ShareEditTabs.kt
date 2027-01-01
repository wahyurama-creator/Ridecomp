package com.ridecomp.feature.training.ui.share

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.ridecomp.core.engine.share.ElementPlacement
import com.ridecomp.core.engine.share.SavedShareStyle
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.ShareFont
import com.ridecomp.core.engine.share.SharePhoto
import com.ridecomp.core.engine.share.ShareStyle
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ConfirmDialog
import com.ridecomp.ui.component.RideCompDialog
import com.ridecomp.ui.component.RideCompTextField
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.dashedBorder
import kotlin.math.roundToInt

@Composable
internal fun PhotoTab(design: ShareDesign, photo: SharePhoto?, edit: Editing, onPickPhoto: () -> Unit) {
    if (photo == null) {
        AddPhoto(design, onPickPhoto)
        return
    }
    PercentSlider(
        stringResource(R.string.share_photo_dim),
        photo.dimPercent,
        { edit.drag("dim") { copy(photo = this.photo?.copy(dimPercent = it)) } },
        edit::done,
    )
    PercentSlider(
        stringResource(R.string.share_photo_blend),
        photo.blendPercent,
        { edit.drag("blend") { copy(photo = this.photo?.copy(blendPercent = it)) } },
        edit::done,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        PillButton(
            stringResource(R.string.share_photo_change),
            onPickPhoto,
            Modifier.weight(1f),
            iconRes = UiR.drawable.ic_picture,
        )
        PillButton(
            stringResource(R.string.share_photo_remove),
            { edit.once { copy(photo = null) } },
            Modifier.weight(1f),
            iconRes = UiR.drawable.ic_close,
        )
    }
}

@Composable
private fun AddPhoto(design: ShareDesign, onPickPhoto: () -> Unit) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RideCompDimens.shareTileRadius))
            .dashedBorder(colors.textSecondary, RideCompDimens.shareTileRadius)
            .clickable(role = Role.Button, onClick = onPickPhoto)
            .padding(RideCompDimens.spacingM),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(RideCompDimens.shareRoundButton).background(colors.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(UiR.drawable.ic_picture), null, tint = colors.onAccent) }
        Column {
            Text(
                stringResource(R.string.share_photo_add),
                style = RideCompTheme.typography.cardTitle,
                color = colors.textPrimary,
            )
            Text(
                stringResource(
                    if (design.isTransparent) R.string.share_photo_add_transparent else R.string.share_photo_add_hint,
                ),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
    }
}

/** Shows and hides the parts, and sizes the chosen one. Its height stays the same, so the card never jumps. */
@Composable
internal fun ElementsTab(source: CardSource, card: GalleryCard, edit: Editing) {
    val design = card.design
    val input = source.input(card)
    val style = input.style
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        design.elements.filter { it in design.hideable }.forEach { element ->
            PillChip(
                text = stringResource(element.labelRes(design)),
                isSelected = style.isShown(element),
                onClick = {
                    edit.once {
                        val placement = placements[element] ?: ElementPlacement()
                        withPlacement(element, placement.copy(isHidden = !placement.isHidden))
                    }
                },
                isToggle = true,
            )
        }
    }
    Note(R.string.share_logo_note)
    val measurer = remember(source.renderer) { source.renderer.measurer() }
    // Only what changes where the parts are before the rider moves them.
    val plain = input.copy(
        style = style.copy(
            placements = style.placements.filterValues { it.isHidden },
            photo = null,
            colors = null,
        ),
        photo = null,
    )
    val scene = remember(plain) { layoutCard(plain, measurer) }
    val item = scene.items.firstOrNull { it.element == source.state.selected && it.element in design.movable }
    val scale = item?.let { style.placements[it.element]?.scale } ?: 1f
    PercentSlider(
        label = item?.let { stringResource(R.string.share_element_size, stringResource(it.element.labelRes(design))) }
            ?: stringResource(R.string.share_element_none),
        percent = (scale * ShareStyle.PERCENT_MAX).roundToInt(),
        onChange = { percent ->
            if (item != null) {
                edit.drag("size") {
                    val placement = placements[item.element] ?: ElementPlacement()
                    val next = placement.copy(scale = percent.toFloat() / ShareStyle.PERCENT_MAX)
                    withPlacement(item.element, next.keptInside(item.elementBox, CARD_WIDTH, scene.height))
                }
            }
        },
        onDone = edit::done,
        range = SIZE_RANGE,
        isEnabled = item != null,
    )
}

@Composable
internal fun TextTab(source: CardSource, design: ShareDesign, style: ShareStyle, edit: Editing) {
    // Everything typed in one visit is one step.
    DisposableEffect(design) { onDispose(edit::done) }
    // An event has its own title.
    if (ShareElement.TITLE in design.elements && design.category != ShareCategory.EVENT) {
        RideCompTextField(
            label = stringResource(R.string.share_element_title),
            value = style.title ?: source.facts.name,
            onValueChange = { edit.drag("title") { copy(title = it.take(ShareStyle.MAX_TITLE_LENGTH)) } },
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = RideCompDimens.spacingXs).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        ShareFont.entries.forEach { font ->
            val shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(RideCompTheme.colors.surfaceRaised)
                    .chosenBorder(font == style.font, shape)
                    .selectable(font == style.font, role = Role.RadioButton) { edit.once { copy(font = font) } }
                    .padding(vertical = RideCompDimens.spacingS),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = source.facts.distance,
                    style = RideCompTheme.typography.title.copy(fontFamily = font.family()),
                    color = RideCompTheme.colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                Text(
                    text = stringResource(font.labelRes()),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** "Gayaku": looks the rider kept, without photo and title. */
@Composable
internal fun SavedTab(source: CardSource, card: GalleryCard, style: ShareStyle, onEvent: (ShareCardUiEvent) -> Unit) {
    val saved = source.state.savedStyles
    var isNaming by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val used = saved.firstOrNull { it.applyTo(style, card.design) == style }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        saved.forEach { SavedTile(source, it, isUsed = it == used) { onEvent(ShareCardUiEvent.UseStyle(it)) } }
        if (saved.size < SavedShareStyle.MAX_SAVED) SaveTile { isNaming = true }
    }
    if (saved.size >= SavedShareStyle.MAX_SAVED) Note(R.string.share_saved_full)
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        PillButton(
            stringResource(R.string.share_reset),
            { onEvent(ShareCardUiEvent.Reset) },
            Modifier.weight(1f),
            isEnabled = style != ShareStyle(),
        )
        if (used != null) {
            PillButton(stringResource(R.string.share_saved_delete), { isDeleting = true }, Modifier.weight(1f))
        }
    }
    if (isNaming) {
        NameDialog(
            taken = saved.map { it.name },
            onSave = {
                isNaming = false
                onEvent(ShareCardUiEvent.SaveStyle(it))
            },
            onDismiss = { isNaming = false },
        )
    }
    if (isDeleting && used != null) {
        ConfirmDialog(
            title = stringResource(R.string.share_saved_delete),
            message = stringResource(R.string.share_saved_delete_message, used.name),
            confirmLabel = stringResource(R.string.share_photo_remove),
            dismissLabel = stringResource(R.string.share_cancel),
            onConfirm = {
                isDeleting = false
                onEvent(ShareCardUiEvent.DeleteStyle(used.name))
            },
            onDismiss = { isDeleting = false },
        )
    }
}

@Composable
private fun SavedTile(source: CardSource, saved: SavedShareStyle, isUsed: Boolean, onClick: () -> Unit) {
    // A ride without the data for that design shows the look on the open one, as does the design of an event.
    val state = source.state
    val card = GalleryCard(saved.design).takeIf { it in state.available } ?: state.card ?: return
    val design = card.design
    val input = source.input(card, saved.applyTo(ShareStyle(), design))
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall)
    val widthPx = with(LocalDensity.current) { RideCompDimens.shareSavedWidth.roundToPx() }
    val picture = rememberThumbnail(source, input, widthPx)
    Column(
        modifier = Modifier
            .width(RideCompDimens.shareSavedWidth)
            .selectable(isUsed, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(SAVED_RATIO)
                .chosenBorder(isUsed, shape)
                .clip(shape)
                .then(if (design.isTransparent) Modifier.checkerboard() else Modifier.background(input.background())),
        ) {
            picture?.let {
                Image(
                    it,
                    null,
                    Modifier.fillMaxSize(),
                    contentScale = if (design.isTransparent) ContentScale.Fit else ContentScale.Crop,
                )
            }
        }
        Text(
            saved.name,
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SaveTile(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(RideCompDimens.shareSavedWidth)
            .aspectRatio(SAVED_RATIO)
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
            .dashedBorder(RideCompTheme.colors.textSecondary, RideCompDimens.cornerRadiusSmall)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(RideCompDimens.spacingXs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.share_saved_add),
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NameDialog(taken: List<String>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    RideCompDialog(
        title = stringResource(R.string.share_saved_add),
        subtitle = stringResource(R.string.share_saved_note),
        confirmLabel = stringResource(R.string.share_save_short),
        onConfirm = { onSave(name) },
        onDismiss = onDismiss,
        isConfirmEnabled = name.isNotBlank(),
        dismissLabel = stringResource(R.string.share_cancel),
        content = {
            Column(Modifier.heightIn(min = RideCompDimens.touchTargetMin)) {
                RideCompTextField(
                    label = stringResource(R.string.share_saved_name),
                    value = name,
                    onValueChange = { name = it.take(SavedShareStyle.MAX_NAME_LENGTH) },
                )
                if (name.trim() in taken) Note(R.string.share_saved_replace)
            }
        },
    )
}

@Composable
private fun Note(@StringRes textRes: Int) {
    Text(
        stringResource(textRes),
        style = RideCompTheme.typography.caption,
        color = RideCompTheme.colors.textSecondary,
    )
}

private val SIZE_RANGE = with(ElementPlacement) {
    IntRange(
        (MIN_SCALE * ShareStyle.PERCENT_MAX).roundToInt(),
        (MAX_SCALE * ShareStyle.PERCENT_MAX).roundToInt(),
    )
}

private const val SAVED_RATIO = 9f / 16
