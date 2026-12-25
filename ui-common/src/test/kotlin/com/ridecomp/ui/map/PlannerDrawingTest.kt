package com.ridecomp.ui.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

class PlannerDrawingTest {
    private val a = MapPoint(0.0, 0.0)
    private val b = MapPoint(0.0, 1.0)
    private val c = MapPoint(1.0, 1.0)
    private val finger = MapPoint(5.0, 5.0)
    private val road = PlannerLine(persistentListOf(a, b), isRoad = true)
    private val searched = PlannerLine(persistentListOf(), isRoad = false)

    @Test
    fun `lines without a road are straight between their points`() {
        val open = PlannerDrawing(persistentListOf(a, b, c), persistentListOf(road, searched))
        assertEquals(listOf(listOf(b, c)), open.straightLines(hold = null))
    }

    @Test
    fun `a dragged point pulls its own lines only, on a loop also the way home`() {
        val loop = PlannerDrawing(persistentListOf(a, b, c), persistentListOf(road, road, road))
        assertEquals(listOf(listOf(finger, b), listOf(c, finger)), loop.straightLines(0 to finger))
        assertEquals(listOf(listOf(a, finger), listOf(finger, c)), loop.straightLines(1 to finger))
    }
}
