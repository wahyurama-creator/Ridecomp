package com.ridecomp.ui.component

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.ridecomp.ui.util.reorderTarget
import kotlinx.collections.immutable.ImmutableList

/** Drag state of one [ReorderableColumn]; the list itself only changes when the finger lifts. */
private class ReorderState {
    var dragged by mutableIntStateOf(NONE)
    var offset by mutableFloatStateOf(0f)
    val sizes = mutableStateMapOf<Int, Int>()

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

/** What TalkBack calls moving an item. */
@Immutable
data class ReorderLabels(val up: String, val down: String)

/**
 * A short column whose items are reordered by holding and dragging (T23.2b, D-196: no library). Put the
 * modifier given to [itemContent] on the part of the item that starts the drag, after any `clickable`, so
 * lifting the finger does not also click. TalkBack gets actions named by [labels] instead.
 */
@Composable
fun <T> ReorderableColumn(
    items: ImmutableList<T>,
    onMove: (from: Int, to: Int) -> Unit,
    spacing: Dp,
    labels: ReorderLabels,
    modifier: Modifier = Modifier,
    itemContent: @Composable (index: Int, item: T, dragModifier: Modifier) -> Unit,
) {
    val state = remember { ReorderState() }
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val currentOnMove by rememberUpdatedState(onMove)
    val move = { from: Int, to: Int -> currentOnMove(from, to) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.forEachIndexed { index, item ->
            key(index) {
                Box(
                    modifier = Modifier
                        .onSizeChanged { state.sizes[index] = it.height }
                        .zIndex(if (state.dragged == index) 1f else 0f)
                        .graphicsLayer { translationY = state.shift(index, items.size, spacingPx) },
                ) {
                    val dragModifier = Modifier
                        .moveActions(index, items.size, labels, move)
                        .dragToMove(state, index, items.size, spacingPx, move)
                    itemContent(index, item, dragModifier)
                }
            }
        }
    }
}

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
    return pointerInput(index, count, spacingPx) {
        // A list that changes size mid-drag cancels this block without calling onDragCancel.
        try {
            detectDragGesturesAfterLongPress(
                onDragStart = {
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
                },
            )
        } finally {
            state.stop()
        }
    }
}
