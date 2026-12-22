package com.ridecomp.core.usecase

import com.ridecomp.core.model.BikeComponent
import com.ridecomp.core.model.ComponentType
import com.ridecomp.core.model.WearStatus
import com.ridecomp.core.testing.FakeBikeComponentRepository
import com.ridecomp.core.testing.FakeBikeRide
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.util.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class BikeComponentUseCasesTest {
    private val repository = FakeBikeComponentRepository()
    private val wear = ObserveComponentWearUseCase(repository)

    @Test
    fun `a part counts the rides on its bike since it was fitted, plus what it already had`() = runTest {
        repository.rides.value = listOf(
            FakeBikeRide(bikeId = 1, startedAtMs = 500, distanceM = 9_000.0),
            FakeBikeRide(bikeId = 1, startedAtMs = 2_000, distanceM = 40_000.0),
            FakeBikeRide(bikeId = 2, startedAtMs = 3_000, distanceM = 70_000.0),
        )
        SaveComponentUseCase(repository)(
            BikeComponent(bikeId = 1, type = ComponentType.CHAIN, installedAtMs = 1_000, initialDistanceM = 5_000.0),
        )

        val chain = wear(1).first().single()
        assertEquals(45_000.0, chain.distanceM)
        assertEquals(3_000_000.0, chain.component.limitM)
        assertFalse(chain.isDue)
        assertTrue(wear(2).first().isEmpty())
        assertEquals(49_000.0, ObserveBikeDistanceUseCase(repository)(1).first())
    }

    @Test
    fun `a part over its limit is due, a part without limit never is`() = runTest {
        val save = SaveComponentUseCase(repository)
        save(BikeComponent(bikeId = 1, type = ComponentType.BRAKE_PADS, installedAtMs = 0))
        save(BikeComponent(bikeId = 1, type = ComponentType.OTHER, installedAtMs = 0))
        repository.rides.value = listOf(FakeBikeRide(1, 10, 2_100_000.0))

        val due = wear.due().first()
        assertEquals(listOf(ComponentType.BRAKE_PADS), due.map { it.component.type })
        assertEquals(1f, due.single().fraction)
        assertNull(wear(1).first().last().fraction)
    }

    @Test
    fun `replacing restarts the count from now`() = runTest {
        val clock = FakeClock(5_000)
        val id = (
            SaveComponentUseCase(repository)(
                BikeComponent(bikeId = 1, type = ComponentType.TIRES, installedAtMs = 0, initialDistanceM = 800_000.0),
            ) as Outcome.Success
            ).value
        repository.rides.value = listOf(FakeBikeRide(1, 1_000, 3_500_000.0), FakeBikeRide(1, 6_000, 20_000.0))

        ReplaceComponentUseCase(repository, clock)(id)

        assertEquals(20_000.0, wear(1).first().single().distanceM)
    }

    @Test
    fun `a status of near appears from 80 percent of the limit`() = runTest {
        val id = (
            SaveComponentUseCase(repository)(
                BikeComponent(bikeId = 1, type = ComponentType.CHAIN, installedAtMs = 0),
            ) as Outcome.Success
            ).value
        repository.rides.value = listOf(FakeBikeRide(1, 1, 2_400_000.0))
        assertEquals(WearStatus.NEAR, wear(1).first().single().status)

        repository.rides.value = listOf(FakeBikeRide(1, 1, 3_000_000.0))
        assertEquals(WearStatus.DUE, wear(1).first().single().status)
        assertEquals(id, wear(1).first().single().component.id)
    }

    @Test
    fun `a due part is found once, not again after it is marked notified`() = runTest {
        val findDue = FindDueComponentsUseCase(repository)
        val markNotified = MarkComponentsNotifiedUseCase(repository)
        SaveComponentUseCase(repository)(
            BikeComponent(bikeId = 1, type = ComponentType.CHAIN, installedAtMs = 0),
        )
        repository.rides.value = listOf(FakeBikeRide(1, 1, 3_000_000.0))

        val firstFind = findDue(1)
        assertEquals(1, firstFind.size)
        markNotified(firstFind.map { it.component.id })
        assertTrue(findDue(1).isEmpty())

        val id = wear(1).first().single().component.id
        ReplaceComponentUseCase(repository, FakeClock(0))(id)
        repository.rides.value = listOf(FakeBikeRide(1, 1, 3_000_000.0))
        assertEquals(1, findDue(1).size)
    }

    @Test
    fun `a not-yet-shown notification is not marked, so the next ride retries`() = runTest {
        val findDue = FindDueComponentsUseCase(repository)
        SaveComponentUseCase(repository)(
            BikeComponent(bikeId = 1, type = ComponentType.CHAIN, installedAtMs = 0),
        )
        repository.rides.value = listOf(FakeBikeRide(1, 1, 3_000_000.0))

        findDue(1)
        // No markNotified call, as if the notifier reported it did not post.
        assertEquals(1, findDue(1).size)
    }

    @Test
    fun `renaming a part keeps it notified, a changed limit notifies again`() = runTest {
        val findDue = FindDueComponentsUseCase(repository)
        val markNotified = MarkComponentsNotifiedUseCase(repository)
        val save = SaveComponentUseCase(repository)
        val id = (
            save(BikeComponent(bikeId = 1, type = ComponentType.CHAIN, installedAtMs = 0)) as Outcome.Success
            ).value
        repository.rides.value = listOf(FakeBikeRide(1, 1, 3_000_000.0))
        markNotified(findDue(1).map { it.component.id })
        assertTrue(findDue(1).isEmpty())

        val stored = requireNotNull(repository.get(id))
        save(stored.copy(name = "KMC X11"))
        assertTrue(findDue(1).isEmpty())

        save(stored.copy(limitM = 3_500_000.0))
        assertTrue(findDue(1).isEmpty())
        repository.rides.value = listOf(FakeBikeRide(1, 1, 3_600_000.0))
        assertEquals(1, findDue(1).size)
    }

    @Test
    fun `limits and distances out of range are refused`() = runTest {
        val result = SaveComponentUseCase(repository)(
            BikeComponent(
                bikeId = 1,
                type = ComponentType.CHAIN,
                installedAtMs = 0,
                initialDistanceM = -1.0,
                limitM = 0.0,
            ),
        )

        assertEquals(
            setOf(ComponentField.LIMIT, ComponentField.INITIAL_DISTANCE),
            assertIs<Outcome.Failure<InvalidComponent>>(result).error.fields,
        )
        assertTrue(wear(1).first().isEmpty())
    }
}
