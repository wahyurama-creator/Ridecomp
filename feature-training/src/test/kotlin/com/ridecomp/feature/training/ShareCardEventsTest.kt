package com.ridecomp.feature.training

import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.share.ElementPlacement
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.testing.testEvent
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The cards of the events of a ride (T39.6b). */
class ShareCardEventsTest : ShareCardTestBase() {
    private fun twoEvents() {
        val oneRide = EventChallenge(ChallengeKind.RIDES, target = 1)
        events.put(
            testEvent("first", "1970-01-01", "1970-01-01", oneRide),
            testEvent("second", "1970-01-01", "1970-01-02"),
        )
    }

    @Test
    fun `the cards of every running event come first, the result only when it is earned`() {
        twoEvents()
        val viewModel = viewModel()
        val (route, numbers, result) = ShareDesign.entries.filter { it.category == ShareCategory.EVENT }
        val ofFirst = listOf(route, numbers, result).map { GalleryCard(it, "first") }
        val ofSecond = listOf(route, numbers, result).map { GalleryCard(it, "second") }
        assertEquals(ofFirst + ofSecond, viewModel.state.gallery.take(6))

        // The ride is analyzed: it counts.
        activities.analyzedVersions[1] = 1
        val state = viewModel().apply { onEvent(ShareCardUiEvent.SetCategory(ShareCategory.EVENT)) }.state

        assertEquals(ofFirst + ofSecond, state.gallery)
        assertEquals(ofFirst + ofSecond.take(2), state.pile)
        assertEquals(listOf(ofSecond.last()), state.gallery.filter(state::isLocked))
    }

    @Test
    fun `a locked card cannot be opened`() {
        twoEvents()
        val viewModel = viewModel()

        viewModel.onEvent(ShareCardUiEvent.Open(GalleryCard(ShareDesign.EVENT_RESULT, "second")))

        assertNull(viewModel.state.card)
    }

    @Test
    fun `a result that was not reached goes away with its event`() {
        twoEvents()
        activities.analyzedVersions[1] = 1
        clock.setWallClock(Duration.ofDays(5).toMillis())

        val cards = viewModel().state.available

        assertTrue(GalleryCard(ShareDesign.EVENT_RESULT, "first") in cards)
        assertTrue(GalleryCard(ShareDesign.EVENT_NUMBERS, "second") in cards)
        assertTrue(GalleryCard(ShareDesign.EVENT_RESULT, "second") !in cards)
    }

    @Test
    fun `a ride without a route has only the event card with numbers`() {
        twoEvents()
        ride(points = 401, hasPosition = false)

        val pile = viewModel().state.pile

        assertTrue(pile.none { it.design == ShareDesign.EVENT_ROUTE })
        assertTrue(GalleryCard(ShareDesign.EVENT_NUMBERS, "second") in pile)
    }

    @Test
    fun `the same design of two events keeps its own edits`() {
        twoEvents()
        val viewModel = viewModel()
        fun hide() = ShareCardUiEvent.Edit { withPlacement(ShareElement.DATE, ElementPlacement(isHidden = true)) }
        viewModel.onEvent(ShareCardUiEvent.Open(GalleryCard(ShareDesign.EVENT_NUMBERS, "first")))
        viewModel.onEvent(hide())

        viewModel.onEvent(ShareCardUiEvent.Open(GalleryCard(ShareDesign.EVENT_NUMBERS, "second")))

        assertTrue(viewModel.state.style.isShown(ShareElement.DATE))
        assertEquals("second", viewModel.state.eventOf(GalleryCard(ShareDesign.EVENT_NUMBERS, "second"))?.event?.id)
        assertNull(viewModel.state.eventOf(GalleryCard(ShareDesign.LABELS)))
    }
}
