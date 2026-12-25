package com.ridecomp.data.json

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.SavedLeg
import com.ridecomp.core.engine.planner.SavedPlan
import com.ridecomp.data.mapper.toDbValue
import com.ridecomp.data.mapper.toEnumOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The planner's points in `routes.plan_json` (T31.5):
 * `{"v":1,"loop":false,"p":[[lat,lon,snapM],…],"l":[["road",endIndex],…]}`.
 * Decoding never throws: a damaged plan is null, the route can then still be ridden but not edited.
 */
internal object RoutePlanJson {
    private const val VERSION = 1
    private const val V = "v"
    private const val LOOP = "loop"
    private const val POINTS = "p"
    private const val LEGS = "l"

    fun encode(saved: SavedPlan): String = JSONObject()
        .put(V, VERSION)
        .put(LOOP, saved.plan.isLoop)
        .put(POINTS, array(saved.plan.points) { JSONArray(listOf(it.tap.latDeg, it.tap.lonDeg, it.snapM)) })
        .put(LEGS, array(saved.legs) { JSONArray(listOf(it.kind.toDbValue(), it.endIndex)) })
        .toString()

    fun decode(json: String?): SavedPlan? = try {
        json?.let(::JSONObject)?.takeIf { it.getInt(V) == VERSION }?.let { root ->
            val points = root.getJSONArray(POINTS).rows { PlanPoint(TrailPoint(it.latDeg(), it.lonDeg()), it.snapM()) }
            val legs = root.getJSONArray(LEGS).rows { row ->
                val kind = row.getString(0).toEnumOrNull<LegKind>() ?: throw JSONException("Unknown leg")
                SavedLeg(kind, row.getInt(1))
            }
            SavedPlan(RoutePlan(points, root.getBoolean(LOOP)), legs)
        }
    } catch (_: JSONException) {
        null
    }

    private fun JSONArray.latDeg() = getDouble(0).inRange(MAX_LAT_DEG)

    private fun JSONArray.lonDeg() = getDouble(1).inRange(MAX_LON_DEG)

    private fun JSONArray.snapM() = getDouble(2)

    private fun Double.inRange(limit: Double) =
        takeIf { it in -limit..limit } ?: throw JSONException("Position out of range")

    private fun <T> array(items: List<T>, row: (T) -> JSONArray) = JSONArray().apply { items.forEach { put(row(it)) } }

    private fun <T> JSONArray.rows(read: (JSONArray) -> T): List<T> = List(length()) { read(getJSONArray(it)) }

    private const val MAX_LAT_DEG = 90.0
    private const val MAX_LON_DEG = 180.0
}
