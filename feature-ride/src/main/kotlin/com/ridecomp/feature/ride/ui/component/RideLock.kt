package com.ridecomp.feature.ride.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.ridecomp.feature.ride.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.holdToConfirm

/** At the end of the status strip: a tap locks the ride screen, only [UnlockBar] opens it again (T10.30). */
@Composable
fun RideLockButton(isLocked: Boolean, onLock: () -> Unit) {
    IconButton(
        onClick = onLock,
        enabled = !isLocked,
        // RULE-EXCEPTION: UI-07 asks for 56 dp; 48 dp high as in the approved mockup, to leave the numbers their room.
        modifier = Modifier.size(width = RideCompDimens.touchTargetMin, height = RideCompDimens.rideTopBarHeight),
    ) {
        Icon(
            painter = painterResource(if (isLocked) UiR.drawable.ic_lock else UiR.drawable.ic_lock_open),
            contentDescription = stringResource(if (isLocked) R.string.ride_locked else R.string.ride_lock),
            tint = if (isLocked) RideCompTheme.colors.accent else RideCompTheme.colors.textPrimary,
        )
    }
}

/** In the place of PAUSE and LAP while the screen is locked; it fills up while it is held (T10.30). */
@Composable
fun UnlockBar(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    var isHeld by remember { mutableStateOf(false) }
    // Only shows the time; holdToConfirm measures it, also on a phone with its animations switched off.
    val filled by animateFloatAsState(
        targetValue = if (isHeld) 1f else 0f,
        animationSpec = tween(if (isHeld) UNLOCK_HOLD_MS.toInt() else 0, easing = LinearEasing),
    )
    val fill = colors.accent.copy(alpha = FILL_ALPHA)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = RideCompDimens.spacingSm,
                top = RideCompDimens.spacingS,
                end = RideCompDimens.spacingSm,
                bottom = RideCompDimens.spacingM,
            )
            .height(RideCompDimens.buttonHeightPrimary)
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusButton))
            .background(colors.surfaceRaised)
            .drawBehind { drawRect(fill, size = Size(size.width * filled, size.height)) }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    onUnlock()
                    true
                }
            }
            .holdToConfirm(UNLOCK_HOLD_MS, onHeldChange = { isHeld = it }, onConfirm = onUnlock),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(UiR.drawable.ic_lock), contentDescription = null, tint = colors.textPrimary)
        Text(
            text = stringResource(if (isHeld) R.string.ride_unlock_holding else R.string.ride_unlock),
            style = RideCompTheme.typography.buttonSmall,
            color = colors.textPrimary,
        )
    }
}

/** While [isBlocked] every touch ends here, before the content below can see it. */
fun Modifier.blockTouches(isBlocked: Boolean): Modifier = if (isBlocked) {
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
} else {
    this
}

private const val UNLOCK_HOLD_MS = 1_000L
private const val FILL_ALPHA = 0.5f

@ThemePreviews
@Composable
private fun RideLockPreview() {
    RideCompPreview {
        Column {
            Row {
                RideLockButton(isLocked = false, onLock = {})
                RideLockButton(isLocked = true, onLock = {})
            }
            UnlockBar(onUnlock = {})
        }
    }
}
