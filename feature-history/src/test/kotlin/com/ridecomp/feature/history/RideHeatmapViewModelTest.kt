package com.ridecomp.feature.history

import com.ridecomp.core.repository.HeatmapPoint
import com.ridecomp.core.repository.HeatmapRepository
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.LoadRideHeatmapUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.feature.history.viewmodel.RideHeatmapViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** Map of all rides (T27.1). */
@OptIn(ExperimentalCoroutinesApi::class)
class RideHeatmapViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(repository: HeatmapRepository) = RideHeatmapViewModel(
        LoadRideHeatmapUseCase(repository, TestDispatcherProvider(dispatcher)),
        ObserveOfflineMapsUseCase(FakeOfflineMapRepository()),
        ObserveMapTilesUseCase(FakeNetworkStatusSource(), FakeSettingsRepository(), FakeOfflineMapRepository()),
        TestDispatcherProvider(dispatcher),
    )

    @Test
    fun `rides appear while older ones are still read, and the map does not move again`() = runTest {
        val older = CompletableDeferred<Unit>()
        val viewModel = viewModel(
            object : HeatmapRepository {
                override suspend fun rideIds() = (11L downTo 1L).toList()

                override suspend fun line(activityId: Long, bucketMs: Long): List<HeatmapPoint> {
                    if (activityId == 1L) older.await()
                    val latDeg = -7.0 - 1.0 / activityId / 100
                    return listOf(HeatmapPoint(0, latDeg, 110.0), HeatmapPoint(1, -7.0, 110.01))
                }
            },
        )

        val early = viewModel.uiState.value
        assertEquals(10, early.rides.size)
        assertTrue(early.isLoading)
        older.complete(Unit)

        val done = viewModel.uiState.value
        assertEquals(11, done.rides.size)
        assertFalse(done.isLoading)
        assertEquals(early.focus, done.focus)
    }

    @Test
    fun `a ride that cannot be read ends the loading and keeps the others`() = runTest {
        val viewModel = viewModel(
            object : HeatmapRepository {
                override suspend fun rideIds() = (11L downTo 1L).toList()

                override suspend fun line(activityId: Long, bucketMs: Long): List<HeatmapPoint> {
                    check(activityId != 1L) { "disk I/O error" }
                    return listOf(HeatmapPoint(0, -7.0, 110.0), HeatmapPoint(1, -7.0, 110.01))
                }
            },
        )

        val state = viewModel.uiState.value
        assertEquals(10, state.rides.size)
        assertTrue(state.isLoadFailed && !state.isLoading)
    }

    @Test
    fun `without rides the map stays empty`() = runTest {
        val viewModel = viewModel(
            object : HeatmapRepository {
                override suspend fun rideIds() = emptyList<Long>()

                override suspend fun line(activityId: Long, bucketMs: Long) = emptyList<HeatmapPoint>()
            },
        )

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.rides.isEmpty() && viewModel.uiState.value.focus.isEmpty())
    }
}
