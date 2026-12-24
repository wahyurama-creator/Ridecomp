package com.ridecomp.core.engine.wayback

import com.ridecomp.core.engine.map.TrailPoint
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sinh
import kotlin.math.tan

/** Meters east and south of a corner near the rider: tiles and positions on one flat plane. */
internal class TilePlane(latDeg: Double, lonDeg: Double) {
    private val originX = floor(tileX(lonDeg))
    private val originY = floor(tileY(latDeg))
    private val tileM = EQUATOR_M * cos(Math.toRadians(latDeg)) / TILES

    fun x(lonDeg: Double): Double = (tileX(lonDeg) - originX) * tileM

    fun y(latDeg: Double): Double = (tileY(latDeg) - originY) * tileM

    /** From a part of tile ([tileX], [tileY]) to meters. */
    fun xInTile(tileX: Int, part: Double): Double = (tileX - originX + part) * tileM

    fun yInTile(tileY: Int, part: Double): Double = (tileY - originY + part) * tileM

    fun point(x: Double, y: Double): TrailPoint = TrailPoint(
        latDeg = Math.toDegrees(atan(sinh(PI * (1 - 2 * (y / tileM + originY) / TILES)))),
        lonDeg = (x / tileM + originX) / TILES * FULL_TURN_DEG - HALF_TURN_DEG,
    )

    /** Tiles that cover [radiusM] around a position. */
    fun tilesAround(x: Double, y: Double, radiusM: Double): List<Pair<Int, Int>> {
        fun span(at: Double, origin: Double): IntRange =
            floor((at - radiusM) / tileM + origin).toInt()..floor((at + radiusM) / tileM + origin).toInt()
        return span(x, originX).flatMap { tileX -> span(y, originY).map { tileX to it } }
            .filter { (tileX, tileY) -> tileX in 0 until TILES && tileY in 0 until TILES }
    }

    private fun tileX(lonDeg: Double) = (lonDeg + HALF_TURN_DEG) / FULL_TURN_DEG * TILES

    private fun tileY(latDeg: Double) = (1 - asinh(tan(Math.toRadians(latDeg))) / PI) / 2 * TILES

    private companion object {
        const val TILES = 1 shl PmTilesReader.ZOOM
        const val EQUATOR_M = 40_075_016.68
        const val HALF_TURN_DEG = 180.0
        const val FULL_TURN_DEG = 360.0
    }
}
