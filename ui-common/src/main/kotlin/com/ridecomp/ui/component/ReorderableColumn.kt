package com.ridecomp.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.util.edgeScroll
import com.ridecomp.ui.util.reorderTarget
import kotlinx.collections.immutable.ImmutableList

/** Drag state of one [ReorderableColumn]; the list itself only changes when the finger lifts. */
private class ReorderState {
    var dragged by mutableIntStateOf(NONE)
    var offset by mutableFloatStateOf(0f)
    val sizes = mutableStateMapOf<Int, Int>()

    /** Height of the finger in the window, to scroll near the edges. */
    var fingerY = 0f

    fun sizes(count: Int): List<Int> = List(count) { sizes[it] ?: 0 }

    fun target(count: Int, spacing: Float): Int = reorderTarget(sizes(count), spacing, dragged, offset)

    fun stop() {
        dragged = NONE
        offset = 0f
    }

    /** How far [index] shifts to make room for the dragged item. */
    fun shift(index: Int, count: Int, spacing: Float): Float {
        val target = if (dragged == NONE) NONE else target(count, spacing)
        val room = (sizes[dragged] ?: 0) + spacing
        return when {
            dragged == NONE -> 0f
            index == dragged -> offset
            index in (dragged + 1)..target -> -room
            index in target..<dragged -> room
            else -> 0f
        }
    }

    companion object {
        const val NONE = -1
    }
}

/** The scrolling area around a [ReorderableColumn]: a drag near its top or bottom edge scrolls it. */
@Stable
class ReorderScroll(val state: ScrollState) {
    internal var top = 0f
    internal var bottom = 0f
}

@Composable
fun rememberReorderScroll(): ReorderScroll {
    val state = rememberScrollState()
    return remember(state) { ReorderScroll(state) }
}

/** `verticalScroll` that also lets a drag scroll the content. */
fun Modifier.reorderScroll(scroll: ReorderScroll): Modifier = onGloballyPositioned {
    scroll.top = it.positionInWindow().y
    scroll.bottom = scroll.top + it.size.height
}.verticalScroll(scroll.state)

/** What TalkBack calls moving an item. */
@Immutable
data class ReorderLabels(val up: String, val down: String)

/** How a [ReorderableColumn] is spaced, named and scrolled. */
@Immutable
data class ReorderSpec(val spacing: Dp, val labels: ReorderLabels, val scroll: ReorderScroll)

/**
 * A short column whose items are reordered by holding and dragging (T23.2b, D-196: no library). Put the
 * modifier given to [itemContent] on the part of the item that starts the drag, after any `clickable`, so
 * lifting the finger does not also click. TalkBack gets actions named by [ReorderSpec.labels] instead.
 */
@Composable
fun <T> ReorderableColumn(
    items: ImmutableList<T>,
    onMove: (from: Int, to: Int) -> Unit,
    spec: ReorderSpec,
    modifier: Modifier = Modifier,
    itemContent: @Composable (index: Int, item: T, dragModifier: Modifier) -> Unit,
) {
    val state = remember { ReorderState() }
    val spacingPx = with(LocalDensity.current) { spec.spacing.toPx() }
    val currentOnMove by rememberUpdatedState(onMove)
    val move = { from: Int, to: Int -> currentOnMove(from, to) }
    AutoScroll(state, spec.scroll)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spec.spacing)) {
        items.forEachIndexed { index, item ->
            key(index) {
                Box(
                    modifier = Modifier
                        .onSizeChanged { state.sizes[index] = it.height }
                        .zIndex(if (state.dragged == index) 1f else 0f)
                        .graphicsLayer { translationY = state.shift(index, items.size, spacingPx) },
                ) {
                    val dragModifier = Modifier
                        .moveActions(index, items.size, spec.labels, move)
                        .dragToMove(state, index, items.size, spacingPx, move)
                    itemContent(index, item, dragModifier)
                }
            }
        }
    }
}

/** Scrolls while an item is held near an edge, also when the finger rests; the item stays under the finger. */
@Composable
private fun AutoScroll(state: ReorderState, scroll: ReorderScroll) {
    val density = LocalDensity.current
    val isDragging = state.dragged != ReorderState.NONE
    LaunchedEffect(isDragging, scroll, density) {
        if (!isDragging) return@LaunchedEffect
        val edge = with(density) { RideCompDimens.dragScrollEdge.toPx() }
        val pxPerSecond = with(density) { RideCompDimens.dragScrollPerSecond.toPx() }
        var lastNanos = withFrameNanos { it }
        while (true) {
            val nanos = withFrameNanos { it }
            val step = edgeScroll(state.fingerY, scroll.top, scroll.bottom, edge) *
                pxPerSecond * (nanos - lastNanos) / NANOS_PER_SECOND
            lastNanos = nanos
            if (step != 0f) state.offset += scroll.state.scrollBy(step)
        }
    }
}

private const val NANOS_PER_SECOND = 1e9f

private fun Modifier.moveActions(index: Int, count: Int, labels: ReorderLabels, onMove: (Int, Int) -> Unit) =
    semantics {
        customActions = listOfNotNull(
            CustomAccessibilityAction(labels.up) {
                onMove(index, index - 1)
                true
            }.takeIf { index > 0 },
            CustomAccessibilityAction(labels.down) {
                onMove(index, index + 1)
                true
            }.takeIf { index < count - 1 },
        )
    }

@Composable
private fun Modifier.dragToMove(
    state: ReorderState,
    index: Int,
    count: Int,
    spacingPx: Float,
    onMove: (Int, Int) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { coordinates[0] = it }.pointerInput(index, count, spacingPx) {
        // A list that changes size mid-drag cancels this block without calling onDragCancel.
        try {
            detectDragGesturesAfterLongPress(
                onDragStart = { start ->
                    state.fingerY = coordinates[0]?.localToWindow(start)?.y ?: 0f
                    state.dragged = index
                    state.offset = 0f
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDragEnd = {
                    val target = state.target(count, spacingPx)
                    state.stop()
                    if (target != index) onMove(index, target)
                },
                onDragCancel = state::stop,
                onDrag = { change, amount ->
                    change.consume()
                    state.offset += amount.y
                    state.fingerY += amount.y
                },
            )
        } finally {
            state.stop()
        }
    }
}
