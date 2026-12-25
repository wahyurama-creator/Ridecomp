package com.ridecomp.core.engine.elevation

import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.RideSample
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TerrainClimbTest {
    /** North along a meridian, one position every 10 m; [heightM] gets the distance ridden. */
    private fun climb(points: Int, heightM: (Double) -> Double?): TerrainClimb? = TerrainClimb.of(
        RideTrack().apply { repeat(points) { add(sample(it, it * STEP_M)) } },
    ) { latDeg, _ -> heightM((latDeg - START_LAT) * M_PER_DEG) }

    private fun sample(second: Int, northM: Double?) = RideSample(
        timeMs = second * 1_000L,
        latDeg = northM?.let { START_LAT + it / M_PER_DEG },
        lonDeg = northM?.let { START_LON },
    )

    @Test
    fun `a hill counts once up and once down`() {
        val climb = assertNotNull(climb(points = 401) { m -> if (m < 2_000) m * 0.05 else 200 - m * 0.05 })

        // 100 m, less 2.5 m each at the top and at the foot: the averaging rounds both.
        assertEquals(95.0, climb.ascentM, 0.5)
        assertEquals(95.0, climb.descentM, 0.5)
    }

    @Test
    fun `every hill counts, not only the first`() {
        val climb = assertNotNull(climb(points = 1_201) { m -> 25 - 25 * cos(m * 2 * PI / 4_000) })

        // Three times 50 m, each less the rounding by the averaging.
        assertEquals(150.0, climb.ascentM, 3.0)
        assertEquals(150.0, climb.descentM, 3.0)
    }

    @Test
    fun `houses and trees on a flat road are not a climb`() {
        val climb = assertNotNull(climb(points = 1_000) { m -> 20 + 4 * sin(m / 10) })

        assertEquals(TerrainClimb(ascentM = 0.0, descentM = 0.0), climb)
    }

    @Test
    fun `standing still adds nothing`() {
        val track = RideTrack()
        repeat(600) { track.add(sample(it, northM = (it % 2) * 2.0)) }

        assertEquals(TerrainClimb(0.0, 0.0), TerrainClimb.of(track) { latDeg, _ -> latDeg * M_PER_DEG * 5 })
    }

    @Test
    fun `a jump without positions is not climbed`() {
        val track = RideTrack()
        repeat(100) { track.add(sample(it, it * STEP_M)) }
        track.add(sample(100, northM = null))
        repeat(100) { track.add(sample(101 + it, 20_000 + it * STEP_M)) }

        val climb = TerrainClimb.of(track) { latDeg, _ ->
            if ((latDeg - START_LAT) * M_PER_DEG <
                10_000
            ) {
                5.0
            } else {
                900.0
            }
        }

        assertEquals(TerrainClimb(0.0, 0.0), climb)
    }

    @Test
    fun `one position without a height, or no positions, gives no result`() {
        assertNull(climb(points = 100) { m -> if (m > 500 && m < 520) null else 10.0 })
        assertNull(TerrainClimb.of(RideTrack().apply { add(sample(0, northM = null)) }) { _, _ -> 1.0 })
        assertNull(TerrainClimb.of(RideTrack()) { _, _ -> 1.0 })
    }

    private companion object {
        const val START_LAT = -7.5
        const val START_LON = 110.5
        const val STEP_M = 10.0
        const val M_PER_DEG = 111_194.93
    }
}
