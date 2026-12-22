package com.ridecomp.ui.util

/**
 * Where a dragged item lands: the item at [from], moved by [offset] px, takes the place of every neighbour
 * whose middle its leading edge has passed. [sizes] are the item heights in order, [spacing] the gap between them.
 */
fun reorderTarget(sizes: List<Int>, spacing: Float, from: Int, offset: Float): Int {
    if (from !in sizes.indices) return from
    val direction = if (offset < 0) -1 else 1
    var remaining = kotlin.math.abs(offset)
    var target = from
    while (target + direction in sizes.indices) {
        val neighbour = sizes[target + direction]
        if (remaining < spacing + neighbour / 2f) break
        remaining -= spacing + neighbour
        target += direction
    }
    return target
}
