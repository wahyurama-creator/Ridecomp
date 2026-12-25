package com.ridecomp.core.usecase

import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep

/** Where a step sits: item [item] of the workout, and [step] inside it when that item is a repeat block. */
public data class StepRef(val item: Int, val step: Int? = null)

/** Moves the element at [from] to [to]; the list is unchanged when either index is out of range. */
public fun <T> List<T>.moved(from: Int, to: Int): List<T> = if (from == to || from !in indices || to !in indices) {
    this
} else {
    toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * Pure edits of a workout's items for the editor (T23.2b). A reference that no longer exists leaves the
 * items unchanged, and a repeat block that loses its last step disappears.
 */
public object WorkoutEditing {
    public fun stepAt(items: List<WorkoutItem>, ref: StepRef): WorkoutStep? =
        when (val item = items.getOrNull(ref.item)) {
            is WorkoutItem.Single -> item.step.takeIf { ref.step == null }
            is WorkoutItem.Repeat -> ref.step?.let(item.steps::getOrNull)
            null -> null
        }

    public fun replaceStep(items: List<WorkoutItem>, ref: StepRef, step: WorkoutStep): List<WorkoutItem> {
        if (stepAt(items, ref) == null) return items
        return items.replaceAt(ref.item) { item ->
            when (item) {
                is WorkoutItem.Single -> WorkoutItem.Single(step)
                is WorkoutItem.Repeat -> item.copy(
                    steps = item.steps.mapIndexed { index, old -> if (index == ref.step) step else old },
                )
            }
        }
    }

    public fun removeStep(items: List<WorkoutItem>, ref: StepRef): List<WorkoutItem> {
        if (stepAt(items, ref) == null) return items
        val block = items[ref.item] as? WorkoutItem.Repeat
        val rest = block?.steps?.filterIndexed { index, _ -> index != ref.step }.orEmpty()
        return if (block == null || rest.isEmpty()) {
            items.filterIndexed { index, _ -> index != ref.item }
        } else {
            items.replaceAt(ref.item) { block.copy(steps = rest) }
        }
    }

    /** Reorders the steps inside one repeat block. */
    public fun moveStepInBlock(items: List<WorkoutItem>, item: Int, from: Int, to: Int): List<WorkoutItem> =
        items.replaceAt(item) { if (it is WorkoutItem.Repeat) it.copy(steps = it.steps.moved(from, to)) else it }

    /** Changes how often a block repeats, kept within 1..[WorkoutConfig.MAX_REPEAT]. */
    public fun changeRepeat(items: List<WorkoutItem>, item: Int, delta: Int): List<WorkoutItem> =
        items.replaceAt(item) {
            if (it is WorkoutItem.Repeat) {
                it.copy(count = (it.count + delta).coerceIn(1, WorkoutConfig.MAX_REPEAT))
            } else {
                it
            }
        }

    /** A single step next to a repeat block can join it. */
    public fun canJoinBlock(items: List<WorkoutItem>, ref: StepRef): Boolean =
        items.getOrNull(ref.item) is WorkoutItem.Single && neighbourBlock(items, ref.item) != null

    /** Joins the block above (as its last step), else the block below (as its first step). */
    public fun joinBlock(items: List<WorkoutItem>, ref: StepRef): List<WorkoutItem> {
        val step = (items.getOrNull(ref.item) as? WorkoutItem.Single)?.step
        val target = neighbourBlock(items, ref.item)
        if (step == null || target == null) return items
        return items.replaceAt(target) {
            when (it) {
                is WorkoutItem.Single -> it
                is WorkoutItem.Repeat ->
                    it.copy(steps = if (target < ref.item) it.steps + step else listOf(step) + it.steps)
            }
        }.filterIndexed { index, _ -> index != ref.item }
    }

    /** Takes a step out of its block and puts it right after the block. */
    public fun leaveBlock(items: List<WorkoutItem>, ref: StepRef): List<WorkoutItem> {
        val step = ref.step?.let { stepAt(items, ref) } ?: return items
        val removed = removeStep(items, ref)
        val isBlockGone = removed.size < items.size
        val position = if (isBlockGone) ref.item else ref.item + 1
        return removed.toMutableList().apply { add(position, WorkoutItem.Single(step)) }
    }

    private fun neighbourBlock(items: List<WorkoutItem>, index: Int): Int? =
        listOf(index - 1, index + 1).firstOrNull { items.getOrNull(it) is WorkoutItem.Repeat }

    private inline fun List<WorkoutItem>.replaceAt(
        index: Int,
        transform: (WorkoutItem) -> WorkoutItem,
    ): List<WorkoutItem> = mapIndexed { i, item -> if (i == index) transform(item) else item }
}
