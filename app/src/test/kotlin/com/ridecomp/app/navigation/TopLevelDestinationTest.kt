package com.ridecomp.app.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TopLevelDestinationTest {
    @Test
    fun `bottom bar keeps exactly five destinations, four of them regular tabs`() {
        assertEquals(5, TopLevelDestination.entries.size)
        assertEquals(4, TopLevelDestination.TABS.size)
        assertEquals(false, TopLevelDestination.HOME in TopLevelDestination.TABS)
    }

    @Test
    fun `routes are unique`() {
        val routes = TopLevelDestination.entries.map { it.route }

        assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun `fromRoute resolves known routes and ignores unknown ones`() {
        TopLevelDestination.entries.forEach { assertEquals(it, TopLevelDestination.fromRoute(it.route)) }
        assertNull(TopLevelDestination.fromRoute("unknown"))
        assertNull(TopLevelDestination.fromRoute(null))
    }

    @Test
    fun `app starts on home`() {
        assertEquals(TopLevelDestination.HOME, TopLevelDestination.START)
    }

    /** A tab tapped there would throw away unsaved text without asking (T10.32). */
    @Test
    fun `editing a ride has no bottom menu`() {
        assertTrue(AppRoutes.isFullScreen(AppRoutes.EDIT_RIDE, isLandscape = false))
    }
}
