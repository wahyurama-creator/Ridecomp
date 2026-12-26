package com.ridecomp.ui.map

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

class LastFitTest {
    private val fit = LastFit()
    private val route = persistentListOf(MapPoint(-6.2, 106.8), MapPoint(-6.3, 106.8))

    @Test
    fun `the camera is fitted once for a route, also when the style is loaded again`() {
        assertTrue(fit.isNew(route to false))

        // The same route read again is another list with the same points.
        assertFalse(fit.isNew(persistentListOf(MapPoint(-6.2, 106.8), MapPoint(-6.3, 106.8)) to false))
    }

    @Test
    fun `a new route or a turned screen is fitted again`() {
        fit.isNew(route to false)

        assertTrue(fit.isNew(route to true))
        assertTrue(fit.isNew(route.removingAt(1) to true))
    }
}
