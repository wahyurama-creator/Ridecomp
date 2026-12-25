package com.ridecomp.ui.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

class ClimbChartTest {
    private val heights = listOf(ChartValue(0.0, 100.0), ChartValue(1.0, 110.0), ChartValue(2.0, null))

    private fun data(vararg heights: ChartValue) =
        ClimbChartData(heights.toList().toImmutableList(), persistentListOf(), xUnit = "km", minSpan = 20.0)

    @Test
    fun `heights between two points are on the line, unknown in a gap`() {
        assertEquals(105.0, heights.heightAt(0.5))
        assertEquals(110.0, heights.heightAt(1.0))
        assertNull(heights.heightAt(1.5))
        assertNull(heights.heightAt(9.0))
        assertEquals(
            listOf(ChartValue(0.5, 105.0), ChartValue(1.0, 110.0), ChartValue(1.5, null)),
            heights.slice(0.5, 1.5),
        )
    }

    @Test
    fun `a flat road keeps a tall axis, unknown heights have none`() {
        val axis = assertNotNull(data(ChartValue(0.0, 100.0), ChartValue(1.0, 101.0)).axis())
        assertTrue(axis.range >= 20)
        assertTrue(axis.min <= 100 && axis.max >= 101)
        assertNull(data(ChartValue(0.0, null), ChartValue(1.0, 5.0)).axis())
        assertNull(data().axis())
    }
}
