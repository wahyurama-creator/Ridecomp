package com.ridecomp.feature.history

import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.repository.RideEdit
import com.ridecomp.core.usecase.EditRideUseCase
import com.ridecomp.core.usecase.ObserveActivityUseCase
import com.ridecomp.core.usecase.ObserveBikeChoiceUseCase
import com.ridecomp.feature.history.viewmodel.EditRideEffect
import com.ridecomp.feature.history.viewmodel.EditRideUiEvent
import com.ridecomp.feature.history.viewmodel.EditRideViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Title, bike and note of a saved ride (T10.32). */
class EditRideViewModelTest : ActivityDetailTestBase() {
    @Test
    fun `what the rider changes shows on the detail page`() = runTest {
        val id = rideOnBike(1)
        val detail = detailViewModel(id)
        assertEquals("Strattos" to "", detail.uiState.value.let { it.bike?.name to it.activity?.note })

        val viewModel = editViewModel(id)
        assertEquals(RideEdit("Ride", bikeId = 1, note = ""), viewModel.uiState.value.edit)
        assertEquals(listOf("Strattos", "Lipat"), viewModel.uiState.value.bikes.map { it.name })
        viewModel.onEvent(EditRideUiEvent.TitleChanged("Gombel"))
        viewModel.onEvent(EditRideUiEvent.BikePicked(2))
        viewModel.onEvent(EditRideUiEvent.NoteChanged("Rem bunyi"))
        viewModel.onEvent(EditRideUiEvent.Save)

        assertEquals(EditRideEffect.Close, viewModel.effects.first())
        val shown = detail.uiState.value
        assertEquals(
            listOf("Gombel", "Lipat", "Rem bunyi"),
            listOf(shown.activity?.name, shown.bike?.name, shown.activity?.note),
        )
    }

    /** The page stays alive behind the tabs while the bike is changed in Settings. */
    @Test
    fun `a bike renamed or deleted elsewhere changes on the open detail page`() = runTest {
        val detail = detailViewModel(rideOnBike(1))

        bikes.save(Bike(1, "Strattos S2", profileId = 1))
        assertEquals("Strattos S2", detail.uiState.value.bike?.name)

        bikes.delete(1)
        assertNull(detail.uiState.value.bike)
    }

    @Test
    fun `a ride without a title cannot be saved`() = runTest {
        val id = rideOnBike(1)
        val viewModel = editViewModel(id)

        viewModel.onEvent(EditRideUiEvent.TitleChanged("  "))
        assertFalse(viewModel.uiState.value.canSave)
        viewModel.onEvent(EditRideUiEvent.Save)

        assertEquals("Ride", repository.get(id)?.name)
    }

    @Test
    fun `leaving asks first when something changed, and then saves nothing`() = runTest {
        val id = rideOnBike(1)
        val viewModel = editViewModel(id)
        viewModel.onEvent(EditRideUiEvent.NoteChanged("Rem bunyi"))

        viewModel.onEvent(EditRideUiEvent.Back)
        assertTrue(viewModel.uiState.value.isLeaveAsked)
        viewModel.onEvent(EditRideUiEvent.Stay)
        assertFalse(viewModel.uiState.value.isLeaveAsked)
        assertEquals("Rem bunyi", viewModel.uiState.value.edit?.note)
        viewModel.onEvent(EditRideUiEvent.Back)
        viewModel.onEvent(EditRideUiEvent.Leave)

        assertEquals(EditRideEffect.Close, viewModel.effects.first())
        assertEquals("", repository.get(id)?.note)
    }

    @Test
    fun `leaving without a change closes at once`() = runTest {
        val viewModel = editViewModel(rideOnBike(1))

        viewModel.onEvent(EditRideUiEvent.Back)

        assertEquals(EditRideEffect.Close, viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isLeaveAsked)
    }

    /** From the page of a ride that was deleted meanwhile. */
    @Test
    fun `a ride that is gone closes the page`() = runTest {
        assertEquals(EditRideEffect.Close, editViewModel(99).effects.first())
    }

    private suspend fun rideOnBike(bikeId: Long): Long {
        val id = repository.create(NewActivity("u", "Ride", 0, bikeId = bikeId))
        repository.finish(id, "Ride", RideTotals(distanceM = 1_000.0), 1_000)
        return id
    }

    private fun editViewModel(id: Long) = EditRideViewModel(
        id,
        ObserveActivityUseCase(repository),
        ObserveBikeChoiceUseCase(bikes),
        EditRideUseCase(repository, badgeBook),
    )
}
