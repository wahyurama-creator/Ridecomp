package com.ridecomp.ui.util

import kotlin.test.Test
import kotlin.test.assertEquals

class ReorderTargetTest {
    private val sizes = listOf(100, 100, 300, 100)

    private fun target(from: Int, offset: Float) = reorderTarget(sizes, spacing = 10f, from = from, offset = offset)

    @Test
    fun `a small drag stays in place`() {
        assertEquals(1, target(1, 0f))
        assertEquals(0, target(0, 59f))
        assertEquals(1, target(1, -59f))
    }

    @Test
    fun `passing the middle of a neighbour takes its place`() {
        assertEquals(1, target(0, 60f))
        assertEquals(0, target(1, -60f))
        // The tall block needs a longer drag: 110 for item 1, then half of 300 plus the gap.
        assertEquals(1, target(0, 269f))
        assertEquals(2, target(0, 270f))
    }

    @Test
    fun `a drag past the ends stops at the ends`() {
        assertEquals(3, target(0, 5_000f))
        assertEquals(0, target(3, -5_000f))
    }

    @Test
    fun `an unknown item stays where it is`() {
        assertEquals(-1, target(-1, 100f))
        assertEquals(0, reorderTarget(emptyList(), 10f, 0, 100f))
    }

    @Test
    fun `holding an item near an edge scrolls faster the closer it is`() {
        fun speed(finger: Float) = edgeScroll(finger, top = 100f, bottom = 1_100f, edge = 100f)
        assertEquals(0f, speed(600f))
        assertEquals(-0.5f, speed(150f))
        assertEquals(0.5f, speed(1_050f))
        assertEquals(-1f, speed(0f))
        assertEquals(1f, speed(2_000f))
        assertEquals(0f, edgeScroll(120f, top = 100f, bottom = 200f, edge = 100f))
    }
}
