package com.ridecomp.core.engine.geo

import kotlin.math.floor

/**
 * Height of the sea level above the ellipsoid GPS measures from: 18 m in Jakarta, 53 m in Makassar, −16 m in Medan
 * (T38.3c). [grid] is EGM96 (NGA, public domain) every half degree in whole meters: rows from 90° N to 90° S,
 * columns from 0° E.
 */
public class Geoid(private val grid: ByteArray) {
    init {
        require(grid.size == ROWS * COLUMNS) { "Geoid grid has ${grid.size} bytes" }
    }

    public fun heightM(latDeg: Double, lonDeg: Double): Double {
        val y = ((MAX_LAT_DEG - latDeg) / STEP_DEG).coerceIn(0.0, ROWS - 1.0)
        val x = lonDeg.mod(FULL_CIRCLE_DEG) / STEP_DEG
        val row = floor(y).toInt().coerceAtMost(ROWS - 2)
        val column = floor(x).toInt()
        val north = between(at(row, column), at(row, column + 1), x - column)
        val south = between(at(row + 1, column), at(row + 1, column + 1), x - column)
        return between(north, south, y - row)
    }

    private fun at(row: Int, column: Int): Double = grid[row * COLUMNS + column % COLUMNS].toDouble()

    private fun between(from: Double, to: Double, share: Double): Double = from + (to - from) * share

    private companion object {
        const val STEP_DEG = 0.5
        const val MAX_LAT_DEG = 90.0
        const val FULL_CIRCLE_DEG = 360.0
        const val ROWS = (180 / STEP_DEG).toInt() + 1
        const val COLUMNS = (FULL_CIRCLE_DEG / STEP_DEG).toInt()
    }
}
