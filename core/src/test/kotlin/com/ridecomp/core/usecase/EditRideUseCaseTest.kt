package com.ridecomp.core.usecase

import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.RideEdit
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.TestDispatcherProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Title, bike and note of a saved ride (T10.32). */
class EditRideUseCaseTest {
    private val repository = FakeActivityRepository()

    @Test
    fun `an edit trims, cuts a long note and needs a title`() = runTest {
        val id = repository.create(NewActivity("u", "Old", 0, bikeId = 1))
        val edit = EditRideUseCase(repository, badgeBook(FakeBadgeRepository(repository)))

        edit(id, RideEdit("  Gombel  ", bikeId = 2, note = "  " + "a".repeat(ActivityConfig.MAX_NOTE_LENGTH + 5)))
        edit(id, RideEdit("   ", bikeId = 1, note = "gone"))

        val ride = repository.get(id)
        assertEquals("Gombel" to 2L, ride?.name to ride?.bikeId)
        assertEquals("a".repeat(ActivityConfig.MAX_NOTE_LENGTH), ride?.note)
    }

    @Test
    fun `renaming keeps the bike and the note`() = runTest {
        val id = repository.create(NewActivity("u", "Old", 0, bikeId = 2))
        repository.edit(id, RideEdit("Old", bikeId = 2, note = "Rem bunyi"))

        RenameActivityUseCase(repository)(id, "New")

        assertEquals(listOf("New", 2L, "Rem bunyi"), repository.get(id)?.let { listOf(it.name, it.bikeId, it.note) })
    }

    /** The bike that gets the ride may have gone far enough with it; the other one keeps the badge it has. */
    @Test
    fun `a ride moved to another bike counts for its badge`() = runTest {
        val id = repository.create(NewActivity("u", "Ride", startedAtMs = 1_796_000_000_000, bikeId = 1))
        repository.finish(id, "Ride", RideTotals(distanceM = 1_000_500.0), 1)
        repository.analyzedVersions[id] = 1
        val badges = FakeBadgeRepository(repository)
        val book = badgeBook(badges)
        book.update()
        assertTrue("bike:1" in badges.stored && "bike:2" !in badges.stored)

        EditRideUseCase(repository, book)(id, RideEdit("Ride", bikeId = 2, note = ""))

        assertTrue("bike:1" in badges.stored && "bike:2" in badges.stored)
    }

    private fun TestScope.badgeBook(badges: FakeBadgeRepository): BadgeBook {
        val calendar = TrainingCalendar(FakeClock())
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        return BadgeBook(badges, FakeEvents(calendar).book, FakeCities(calendar).book, calendar, dispatchers)
    }
}
