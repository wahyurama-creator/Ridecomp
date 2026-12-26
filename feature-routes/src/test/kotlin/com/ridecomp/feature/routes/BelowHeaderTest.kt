package com.ridecomp.feature.routes

import androidx.compose.ui.unit.Density
import com.ridecomp.feature.routes.ui.BelowHeader
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** The planner's question about a missing map never lies under its header (T27.7, 320 dp with font 2.0). */
class BelowHeaderTest {
    private fun arrange(total: Int, vararg sizes: Int): IntArray =
        IntArray(sizes.size).also { with(BelowHeader) { Density(1f).arrange(total, sizes, it) } }

    @Test
    fun `a card that fits stays in the middle of the map`() {
        assertContentEquals(intArrayOf(0, 200), arrange(500, 56, 100))
    }

    @Test
    fun `a card too tall for the middle starts under the header`() {
        assertContentEquals(intArrayOf(0, 68), arrange(300, 56, 232))
    }

    @Test
    fun `the header alone is at the top`() {
        assertContentEquals(intArrayOf(0), arrange(300, 56))
    }
}
