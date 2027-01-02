package com.ridecomp.feature.history

import app.cash.turbine.test
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.StravaAccount
import com.ridecomp.core.model.StravaStatus
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeStravaApi
import com.ridecomp.core.usecase.ExportFormat
import com.ridecomp.core.usecase.RideLoss
import com.ridecomp.feature.history.viewmodel.ActivityDetailEffect
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiEvent
import com.ridecomp.feature.history.viewmodel.FileMessage
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Files, Strava, routes and deleting from the ride detail. */
class ActivityDetailActionsTest : ActivityDetailTestBase() {
    @Test
    fun `strava row follows the account and queues the ride`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        val viewModel = detailViewModel(id)
        assertEquals(StravaStatus.NotConnected, viewModel.uiState.value.stravaStatus)

        stravaStore.account.value = StravaAccount(tokens = FakeStravaApi.GRANT.tokens)
        viewModel.onEvent(ActivityDetailUiEvent.UploadToStrava)

        assertIs<StravaStatus.Connected>(viewModel.uiState.value.stravaStatus)
        assertEquals(StravaUploadState.QUEUED, viewModel.uiState.value.stravaUpload?.state)
    }

    @Test
    fun `share exports and hands the file to the share sheet`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        val viewModel = detailViewModel(id)

        viewModel.onEvent(ActivityDetailUiEvent.Share(ExportFormat.FIT))

        assertEquals(ExportFormat.FIT, handler.shared.single().format)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `failed save shows an error message`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        val viewModel = detailViewModel(id)
        handler.isCopyFailing = true

        viewModel.onEvent(ActivityDetailUiEvent.SaveTo(ExportFormat.FIT, "content://x"))

        assertEquals(FileMessage.EXPORT_FAILED, viewModel.uiState.value.message)
        viewModel.onEvent(ActivityDetailUiEvent.MessageShown)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `delete removes the ride and closes the screen`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        val viewModel = detailViewModel(id)

        viewModel.effects.test {
            viewModel.onEvent(ActivityDetailUiEvent.Delete)
            assertEquals(ActivityDetailEffect.Deleted, awaitItem())
        }
        assertNull(repository.get(id))
        assertTrue(viewModel.uiState.value.isMissing)
    }

    @Test
    fun `the badges that go with the ride are named before it is deleted`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        repository.analyzedVersions[id] = 1
        badges.add(listOf(EarnedBadge("rides:1", FakeClock.DEFAULT_START_MS, id, openedAtMs = null)))
        val viewModel = detailViewModel(id)
        assertNull(viewModel.uiState.value.loss)

        viewModel.onEvent(ActivityDetailUiEvent.DeleteAsked)

        assertEquals(listOf(BadgeGroup.RIDES to "1"), viewModel.uiState.value.loss?.badges?.map { it.group to it.key })
        assertNotNull(repository.get(id))
    }

    @Test
    fun `asking again forgets the badges of the last time until they are known`() = runTest {
        val viewModel = detailViewModel(savedRide(FakeClock.DEFAULT_START_MS))
        viewModel.onEvent(ActivityDetailUiEvent.DeleteAsked)
        val read = CompletableDeferred<Unit>()
        badges.beforeRead = { read.await() }

        viewModel.onEvent(ActivityDetailUiEvent.DeleteAsked)
        assertNull(viewModel.uiState.value.loss)

        read.complete(Unit)
        assertEquals(RideLoss(), viewModel.uiState.value.loss)
    }

    @Test
    fun `a ride can still be deleted when its badges cannot be read`() = runTest {
        val viewModel = detailViewModel(savedRide(FakeClock.DEFAULT_START_MS))
        badges.beforeRead = { error("damaged") }

        viewModel.onEvent(ActivityDetailUiEvent.DeleteAsked)

        assertEquals(RideLoss(), viewModel.uiState.value.loss)
    }

    @Test
    fun `a ride saved just now opens what it brought once that is known`() = runTest {
        badgeBook.update()
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        val viewModel = detailViewModel(id)

        viewModel.effects.test {
            viewModel.onEvent(ActivityDetailUiEvent.SavedJustNow)
            expectNoEvents()

            repository.analyzedVersions[id] = 1
            badgeBook.update()
            assertEquals(ActivityDetailEffect.Rewarded, awaitItem())

            // Back on the page: once is enough.
            viewModel.onEvent(ActivityDetailUiEvent.SavedJustNow)
            expectNoEvents()
        }
    }

    @Test
    fun `a ride that brought nothing opens nothing`() = runTest {
        badges.streakShown = LocalDate.ofEpochDay(0)
        val first = savedRide(FakeClock.DEFAULT_START_MS)
        val id = savedRide(FakeClock.DEFAULT_START_MS + 10_000)
        repository.analyzedVersions += mapOf(first to 1, id to 1)
        badgeBook.update()
        val viewModel = detailViewModel(id)

        viewModel.effects.test {
            viewModel.onEvent(ActivityDetailUiEvent.SavedJustNow)
            expectNoEvents()
        }
    }

    @Test
    fun `save as route turns the ride's gps points into a route`() = runTest {
        val id = repository.create(NewActivity("u1", "Gowes Pagi", FakeClock.DEFAULT_START_MS))
        repository.appendSamples(
            id,
            (1..5).map {
                RideSample(it * 1_000L, latDeg = -7.0 + it * 0.001, lonDeg = 110.0, distanceM = it * 10.0)
            },
        )
        repository.finish(id, "Gowes Pagi", RideTotals(distanceM = 50.0), FakeClock.DEFAULT_START_MS + 5_000)
        val viewModel = detailViewModel(id)

        viewModel.onEvent(ActivityDetailUiEvent.SaveAsRoute)

        assertEquals(FileMessage.ROUTE_SAVED, viewModel.uiState.value.message)
        assertEquals(id, routeRepository.observeAll().first().single().sourceRideId)
    }

    @Test
    fun `save as route fails for a ride without gps`() = runTest {
        val id = repository.create(NewActivity("u2", "Indoor", FakeClock.DEFAULT_START_MS))
        repository.finish(id, "Indoor", RideTotals(distanceM = 0.0), FakeClock.DEFAULT_START_MS + 1_000)
        val viewModel = detailViewModel(id)

        viewModel.onEvent(ActivityDetailUiEvent.SaveAsRoute)

        assertEquals(FileMessage.ROUTE_FAILED, viewModel.uiState.value.message)
        assertEquals(emptyList(), routeRepository.observeAll().first())
    }

    @Test
    fun `suggested file name for the save dialog`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)

        assertEquals("RideComp_20260101_0000.fit", detailViewModel(id).suggestedFileName(ExportFormat.FIT))
    }
}
