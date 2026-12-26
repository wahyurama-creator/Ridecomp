package com.ridecomp.ui.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tab labels stay whole on a 320 dp phone with the largest font (T27.7). */
class LabelScaleTest {
    @Test
    fun `labels that fit keep their size`() {
        assertEquals(1f, labelScale(widestPx = 120, availablePx = 240f))
        assertEquals(1f, labelScale(widestPx = 240, availablePx = 240f))
        assertEquals(1f, labelScale(widestPx = 0, availablePx = 240f))
    }

    @Test
    fun `labels that do not fit shrink until the widest one does`() {
        // "Training" at font 2.0 on 320 dp (4 px per dp): 41 dp wide at font 1.0, measured on the emulator.
        val widest = 41 * 2 * PX_PER_DP
        val tab = (320 / TABS - GAP_DP) * PX_PER_DP

        val scale = labelScale(widest, tab.toFloat())

        assertTrue(widest * scale <= tab, "$scale")
        assertTrue(scale * 2 > 1f, "still larger than at the normal font size: $scale")
    }

    @Test
    fun `a row without room does not turn the size negative`() {
        assertEquals(0f, labelScale(widestPx = 100, availablePx = -4f))
    }

    private companion object {
        const val PX_PER_DP = 4
        const val TABS = 5
        const val GAP_DP = 4
    }
}
