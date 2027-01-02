package com.ridecomp.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.ridecomp.ui.theme.LocalRideCompColors
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isNarrow
import kotlinx.coroutines.launch

/**
 * A question or a small form, as a bottom sheet (T36.9, D-310): an icon, a big title, [content], and the two
 * buttons near the thumb. The buttons stay on screen; only [content] scrolls. The sheet slides away before
 * [onConfirm] or [onDismiss] runs, so both must remove it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideCompDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** Null for a note with only one button. */
    dismissLabel: String? = null,
    isConfirmDestructive: Boolean = false,
    isConfirmEnabled: Boolean = true,
    @DrawableRes iconRes: Int? = null,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = RideCompTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheetState)
    SheetShell(sheetState, onDismissRequest = { close(onDismiss) }, modifier) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            iconRes?.let { IconTile(it, tint = if (isConfirmDestructive) colors.danger else colors.accent) }
            SheetTitle(title)
            subtitle?.let { Text(text = it, style = RideCompTheme.typography.body, color = colors.textSecondary) }
            content?.invoke()
        }
        DialogButtons(
            confirm = { buttonModifier ->
                BigButton(
                    text = confirmLabel,
                    onClick = { close(onConfirm) },
                    modifier = buttonModifier,
                    style = if (isConfirmDestructive) BigButtonStyle.DANGER else BigButtonStyle.PRIMARY,
                    isEnabled = isConfirmEnabled,
                    size = BigButtonSize.TERTIARY,
                )
            },
            dismiss = dismissLabel?.let {
                { buttonModifier ->
                    BigButton(
                        text = it,
                        onClick = { close(onDismiss) },
                        modifier = buttonModifier,
                        style = BigButtonStyle.SECONDARY,
                        size = BigButtonSize.TERTIARY,
                    )
                }
            },
        )
    }
}

/** Slides the sheet away, then runs the action; a second tap or a swipe meanwhile does nothing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSheetClose(sheetState: SheetState): (action: () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }
    return { action ->
        if (!isClosing) {
            isClosing = true
            // Also when the slide is cut short (screen turned): the rider did tap.
            scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
        }
    }
}

/** Side by side, or under each other where the words would break. */
@Composable
private fun DialogButtons(confirm: @Composable (Modifier) -> Unit, dismiss: (@Composable (Modifier) -> Unit)?) {
    when {
        dismiss == null -> confirm(Modifier.padding(top = RideCompDimens.spacingM))
        isNarrow() -> Column(
            modifier = Modifier.padding(top = RideCompDimens.spacingM),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            confirm(Modifier)
            dismiss(Modifier)
        }
        else -> Row(
            // Both as tall as the one with two lines.
            modifier = Modifier.padding(top = RideCompDimens.spacingM).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            dismiss(Modifier.weight(1f).fillMaxHeight())
            confirm(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
internal fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = RideCompTheme.typography.title,
        color = RideCompTheme.colors.textPrimary,
        modifier = modifier.semantics { heading() },
    )
}

/** A bottom sheet in RideComp's style with a big [title] above [content]; it opens at full height. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideCompBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    /** Null when [content] already carries its own heading. */
    title: String? = null,
    /** A button that stays on screen under [content], which then scrolls by itself. */
    closeLabel: String? = null,
    /** The main button, beside the one that closes. */
    action: SheetAction? = null,
    /** A quiet action under [closeLabel]; the sheet slides away first. */
    quietAction: SheetAction? = null,
    /** From edge to edge at the top, in place of the handle. */
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheetState)
    SheetShell(sheetState, onDismissRequest, modifier, header) {
        title?.let { SheetTitle(it, Modifier.padding(bottom = RideCompDimens.spacingSm)) }
        if (closeLabel == null) {
            content()
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                content = content,
            )
            SheetButtons(closeLabel, onClose = { close(onDismissRequest) }, action)
            quietAction?.let { quiet ->
                TextButton(
                    onClick = { close(quiet.onClick) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = RideCompDimens.touchTargetMin),
                ) {
                    Text(
                        text = quiet.label,
                        style = RideCompTheme.typography.bodyStrong,
                        color = RideCompTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

/** The main button of a [RideCompBottomSheet] that closes with its own button. */
@Immutable
class SheetAction(
    val label: String,
    val onClick: () -> Unit,
    @param:DrawableRes val iconRes: Int? = null,
    val isEnabled: Boolean = true,
)

/** Beside each other, or the main one on top where there is no room for both. */
@Composable
private fun SheetButtons(closeLabel: String, onClose: () -> Unit, action: SheetAction?) {
    val close: @Composable (Modifier) -> Unit = { modifier ->
        BigButton(
            closeLabel,
            onClose,
            modifier,
            style = BigButtonStyle.SECONDARY,
            size = BigButtonSize.TERTIARY,
        )
    }
    val act: @Composable (Modifier) -> Unit = { modifier ->
        action?.let {
            BigButton(
                it.label,
                it.onClick,
                modifier,
                isEnabled = it.isEnabled,
                size = BigButtonSize.TERTIARY,
                iconRes = it.iconRes,
            )
        }
    }
    val top = Modifier.padding(top = RideCompDimens.spacingM)
    when {
        action == null -> close(top)
        isNarrow() -> Column(modifier = top, verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            act(Modifier)
            close(Modifier)
        }
        else -> Row(modifier = top, horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            close(Modifier.weight(1f))
            act(Modifier.weight(1f))
        }
    }
}

/** For a sheet that opens from another one, where `surface` is raised already. */
private val LocalSheetBackground = staticCompositionLocalOf<Color?> { null }

/** RideComp's surface and corners, and room for the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetShell(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RideCompTheme.colors
    val background = LocalSheetBackground.current ?: colors.surface
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = RideCompDimens.cornerRadiusHero,
            topEnd = RideCompDimens.cornerRadiusHero,
        ),
        containerColor = background,
        dragHandle = { header?.invoke() ?: BottomSheetDefaults.DragHandle(color = colors.disabled) },
    ) {
        // Chips, fields and buttons are `surface` themselves: raised here, so they stand out on every sheet.
        CompositionLocalProvider(
            LocalRideCompColors provides colors.copy(surface = colors.surfaceRaised),
            LocalSheetBackground provides background,
        ) {
            Column(
                modifier = Modifier
                    .imePadding()
                    .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
                    .padding(bottom = RideCompDimens.spacingM),
                content = content,
            )
        }
    }
}
