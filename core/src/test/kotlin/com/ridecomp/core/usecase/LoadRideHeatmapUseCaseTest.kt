package com.ridecomp.core.usecase

import com.ridecomp.core.config.HeatmapConfig
import com.ridecomp.core.repository.HeatmapPoint
import com.ridecomp.core.repository.HeatmapRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

/** Map of all rides (T27.1). */
@OptIn(ExperimentalCoroutinesApi::class)
class LoadRideHeatmapUseCaseTest {
    private class FakeHeatmap(private val rides: Map<Long, List<HeatmapPoint>>) : HeatmapRepository {
        val read = mutableListOf<Long>()

        override suspend fun rideIds() = rides.keys.sortedDescending()

        override suspend fun line(activityId: Long, bucketMs: Long) =
            rides.getValue(activityId).also { read += activityId }
    }

    /** Straight north from [latDeg]; [zigzag] keeps every point. */
    private fun ride(size: Int, latDeg: Double = -7.0, zigzag: Double = 0.0) = List(size) {
        HeatmapPoint(it.toLong(), latDeg + it * 0.0005, 110.0 + if (it % 2 == 0) 0.0 else zigzag)
    }

    private suspend fun load(repository: HeatmapRepository) =
        LoadRideHeatmapUseCase(repository, TestDispatcherProvider(UnconfinedTestDispatcher()))().toList()

    @Test
    fun `a straight ride becomes a line of two points, a gap splits it`() = runTest {
        val gap = ride(10) + ride(10, latDeg = -6.9).map { it.copy(bucket = it.bucket + 100) }

        val heatmap = load(FakeHeatmap(mapOf(1L to ride(10), 2L to gap, 3L to emptyList()))).single()

        assertEquals(listOf(2, 2, 2), heatmap.lines.map { it.size })
        assertEquals(2, heatmap.rideCount)
        assertTrue(heatmap.isComplete)
        assertFalse(heatmap.isLimited)
    }

    @Test
    fun `rides are shown on the way, ever less often`() = runTest {
        val updates = load(FakeHeatmap((1L..50L).associateWith { ride(3) }))

        assertEquals(listOf(10, 20, 40, 50), updates.map { it.rideCount })
        assertEquals(listOf(false, false, false, true), updates.map { it.isComplete })
    }

    @Test
    fun `beyond the limit the oldest rides are left out`() = runTest {
        val pointsPerRide = 1_000
        val fitting = HeatmapConfig.MAX_POINTS / pointsPerRide
        val line = ride(pointsPerRide, zigzag = 0.01)
        val repository = FakeHeatmap((1L..fitting + 5L).associateWith { line })

        val heatmap = load(repository).last()

        assertEquals((fitting + 5L downTo 6L).toList(), repository.read)
        assertEquals(fitting, heatmap.rideCount)
        assertTrue(heatmap.isLimited)
    }

    @Test
    fun `the map opens on the rides near the newest one`() = runTest {
        // The newest ride goes on 50 km further after a break; ride 2 is a holiday.
        val afterBreak = ride(10, latDeg = -6.5).map { it.copy(bucket = it.bucket + 100) }
        val rides = mapOf(1L to ride(10, latDeg = -7.01), 2L to ride(10, latDeg = 3.0), 3L to ride(10) + afterBreak)

        val corners = load(FakeHeatmap(rides)).last().focus

        assertEquals(listOf(-7.01, -6.5 + 9 * 0.0005), corners.map { it.latDeg })
        assertEquals(emptyList(), load(FakeHeatmap(emptyMap())).last().focus)
    }
}
