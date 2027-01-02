package com.ridecomp.feature.training.ui.share

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareAction
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import com.ridecomp.feature.training.viewmodel.ShareMessage
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.SharePageColors

/** What can be changed; one group per tab. */
internal enum class EditTab(@StringRes val labelRes: Int) {
    PHOTO(R.string.share_tab_photo),
    ELEMENTS(R.string.share_tab_elements),
    TEXT(R.string.share_tab_text),
    COLOR(R.string.share_tab_color),
    GLASS(R.string.share_tab_glass),
    CORNERS(R.string.share_tab_corners),
    DATA(R.string.share_tab_data),
    SIZE(R.string.share_tab_size),
    SAVED(R.string.share_tab_saved),
    ;

    fun isFor(design: ShareDesign): Boolean = when (this) {
        GLASS -> design.category == ShareCategory.GLASS
        PHOTO -> design.canHavePhoto
        // The event brings its own.
        COLOR -> design.category != ShareCategory.EVENT
        else -> true
    }
}

/** One design with its settings: the pile above, the tabs below, and Save and Share. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShareEditor(
    source: CardSource,
    card: GalleryCard,
    actions: ShareCardActions,
    modifier: Modifier = Modifier,
) {
    var chosen by rememberSaveable { mutableStateOf(EditTab.entries.first()) }
    val tabs = EditTab.entries.filter { it.isFor(card.design) }
    // Not the next tab: on Elemen a swipe would no longer change the design.
    val tab = chosen.takeIf { it in tabs } ?: EditTab.COLOR.takeIf { it in tabs } ?: EditTab.TEXT
    val page by animateColorAsState(source.input(card).pageColor(), label = "sharePage")
    Column(modifier = modifier.fillMaxSize().pageColor(page).aboveKeyboard()) {
        TopBar(source, card, actions.onEvent)
        val hasPhoto = source.input(card).photo != null
        CardStack(
            source = source,
            front = card,
            onEvent = actions.onEvent,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // A finger on the card moves what the tab is about.
            overlay = when {
                source.state.isBusy -> null
                tab == EditTab.PHOTO && hasPhoto -> { scene -> PhotoOverlay(scene, Editing(actions.onEvent)) }
                tab == EditTab.ELEMENTS -> { scene ->
                    ElementOverlay(
                        scene = scene,
                        selected = source.state.selected,
                        onSelect = { actions.onEvent(ShareCardUiEvent.Select(it)) },
                        edit = Editing(actions.onEvent),
                    )
                }
                else -> null
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = RideCompDimens.spacingM)
                .downToTheEdge(RideCompTheme.colors.surface)
                .clip(RoundedCornerShape(topStart = SHEET_RADIUS, topEnd = SHEET_RADIUS))
                .background(RideCompTheme.colors.surface),
        ) {
            Tabs(tabs, tab) { chosen = it }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = RideCompDimens.shareTabMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = RideCompDimens.screenPaddingHorizontal, vertical = RideCompDimens.spacingSm),
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
            ) { TabContent(tab, source, card, actions) }
            // While the title is typed the card needs the room more.
            if (!WindowInsets.isImeVisible) Buttons(source, card, actions)
        }
    }
}

@Composable
private fun TopBar(source: CardSource, card: GalleryCard, onEvent: (ShareCardUiEvent) -> Unit) {
    val state = source.state
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // As wide as undo and redo, so the name stands in the middle.
        Row(Modifier.width(RideCompDimens.touchTargetMin * 2)) {
            RoundButton(
                iconRes = UiR.drawable.ic_arrow_back,
                label = stringResource(R.string.segment_back),
                onClick = { onEvent(ShareCardUiEvent.BackToGallery) },
            )
        }
        Text(
            text = source.nameOf(card),
            style = RideCompTheme.typography.cardTitle,
            color = RideCompTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        RoundButton(
            iconRes = UiR.drawable.ic_undo,
            label = stringResource(R.string.share_undo),
            onClick = { onEvent(ShareCardUiEvent.Undo) },
            isEnabled = state.canUndo && !state.isBusy,
        )
        RoundButton(
            iconRes = UiR.drawable.ic_redo,
            label = stringResource(R.string.share_redo),
            onClick = { onEvent(ShareCardUiEvent.Redo) },
            isEnabled = state.canRedo && !state.isBusy,
        )
    }
}

@Composable
private fun Tabs(tabs: List<EditTab>, selected: EditTab, onSelect: (EditTab) -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = RideCompDimens.spacingS)
                .selectableGroup(),
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                Column(
                    modifier = Modifier
                        .height(RideCompDimens.chipHeight)
                        .width(IntrinsicSize.Max)
                        .selectable(isSelected, role = Role.Tab) { onSelect(tab) }
                        .padding(horizontal = RideCompDimens.spacingSm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = RideCompTheme.typography.bodyStrong,
                        color = with(RideCompTheme.colors) { if (isSelected) textPrimary else textSecondary },
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(top = RideCompDimens.spacingSm),
                    )
                    val line = if (isSelected) RideCompTheme.colors.accent else Color.Transparent
                    HorizontalDivider(
                        Modifier.clip(CircleShape),
                        thickness = RideCompDimens.shareTabUnderline,
                        color = line,
                    )
                }
            }
        }
        HorizontalDivider(color = RideCompTheme.colors.divider)
    }
}

@Composable
private fun Buttons(source: CardSource, card: GalleryCard, actions: ShareCardActions) {
    val state = source.state
    val design = card.design
    val input = source.input(card)
    val note = when {
        state.message == ShareMessage.SAVED -> R.string.share_saved
        state.message == ShareMessage.FAILED -> R.string.share_failed
        state.message == ShareMessage.PHOTO_FAILED -> R.string.share_photo_failed
        design.category == ShareCategory.PHOTO && input.photo == null -> R.string.share_photo_needed
        design.category == ShareCategory.MAP && input.map == null -> R.string.share_map_loading
        design.category == ShareCategory.MAP -> R.string.share_map_hint
        else -> null
    }
    Column(
        modifier = Modifier.padding(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            bottom = RideCompDimens.spacingM,
        ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        note?.let {
            Text(
                text = stringResource(it),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val isReady = !state.isBusy && !state.isPhotoLoading && input.isComplete()
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            PillButton(
                text = stringResource(R.string.share_save_short),
                iconRes = UiR.drawable.ic_download,
                onClick = actions.onSave,
                isEnabled = isReady,
                modifier = Modifier.weight(SAVE_WEIGHT),
            )
            PillButton(
                text = stringResource(R.string.share_send_short),
                onClick = { actions.onEvent(ShareCardUiEvent.Export(ShareAction.Share)) },
                isMain = true,
                isEnabled = isReady,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** False while a picture the card is made of is still missing. */
private fun CardInput.isComplete(): Boolean = when (design.category) {
    ShareCategory.MAP -> map != null
    ShareCategory.PHOTO -> photo != null
    ShareCategory.EVENT -> event?.isLoading == false
    ShareCategory.CARD, ShareCategory.GLASS, ShareCategory.TRANSPARENT -> true
}

/** The card's own background, for its place before it is drawn. */
internal fun CardInput.background(): Color =
    event?.background ?: Color((style.colors ?: design.ownColors(facts)).background)

/** The card's colour, darker so the card stands out and the white title stays readable. */
private fun CardInput.pageColor(): Color = when {
    design.isTransparent && photo == null -> SharePageColors.Page
    else -> background().let { mix(it, Color.Black, if (it.luminance() > BRIGHT) LIGHT_PAGE else DARK_PAGE) }
}

private val SHEET_RADIUS = RideCompDimens.shareSheetRadius
private const val SAVE_WEIGHT = 0.6f
private const val BRIGHT = 0.15f
private const val LIGHT_PAGE = 0.78f
private const val DARK_PAGE = 0.35f
