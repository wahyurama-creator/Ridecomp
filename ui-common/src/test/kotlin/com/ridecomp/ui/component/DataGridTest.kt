package com.ridecomp.ui.component

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class DataGridTest {
    @Test
    fun `layouts follow the design table`() {
        assertEquals(emptyList(), gridRows(0, false))
        assertEquals(listOf(listOf(0)), gridRows(1, false))
        assertEquals(listOf(listOf(0), listOf(1)), gridRows(2, false))
        assertEquals(listOf(listOf(0), listOf(1, 2)), gridRows(3, false))
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), gridRows(4, false))
        assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5)), gridRows(6, false))
        assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5), listOf(6, 7)), gridRows(8, false))
    }

    @Test
    fun `first field can span the full width`() {
        assertEquals(listOf(listOf(0), listOf(1, 2), listOf(3, 4), listOf(5)), gridRows(6, true))
    }

    @Test
    fun `rows give way when they get too low`() {
        fun rows(height: Int) = rowsThatFit(count = 4, height.dp, gap = 10.dp, minRow = 60.dp, firstRowWeight = 1.5f)
        assertEquals(4, rows(300))
        assertEquals(3, rows(299))
        assertEquals(2, rows(160))
        assertEquals(1, rows(159))
        assertEquals(1, rows(20))
        assertEquals(0, rowsThatFit(count = 0, 300.dp, gap = 10.dp, minRow = 60.dp, firstRowWeight = 1f))
    }
}
