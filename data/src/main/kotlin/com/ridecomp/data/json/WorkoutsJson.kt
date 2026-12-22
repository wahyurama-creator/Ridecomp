package com.ridecomp.data.json

import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The items of a workout as JSON in `workouts.items_json` (T23.2a):
 * `{"v":1,"items":[{"t":"step","s":{…}},{"t":"repeat","n":2,"s":[{…},{…}]}]}`, a step being
 * `{"k":"work","e":"time","ev":1200,"tt":"power","lo":230,"hi":250}`.
 * Decoding never throws: anything damaged or unknown makes the whole list null, so a half-read workout is
 * never run (STB-09); the repository also validates the result.
 */
internal object WorkoutsJson {
    const val VERSION = 1

    private const val V = "v"
    private const val ITEMS = "items"
    private const val TYPE = "t"
    private const val TYPE_STEP = "step"
    private const val TYPE_REPEAT = "repeat"
    private const val COUNT = "n"
    private const val STEPS = "s"
    private const val KIND = "k"
    private const val END = "e"
    private const val END_VALUE = "ev"
    private const val END_TIME = "time"
    private const val END_DISTANCE = "dist"
    private const val TARGET = "tt"
    private const val LOW = "lo"
    private const val HIGH = "hi"
    private const val TARGET_NONE = "none"
    private const val TARGET_HR = "hr"
    private const val TARGET_POWER = "power"
    private const val TARGET_SPEED = "speed"
    private const val TARGET_CADENCE = "cadence"

    fun encode(items: List<WorkoutItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                when (item) {
                    is WorkoutItem.Single -> JSONObject().put(TYPE, TYPE_STEP).put(STEPS, item.step.toJson())
                    is WorkoutItem.Repeat -> JSONObject().put(TYPE, TYPE_REPEAT).put(COUNT, item.count)
                        .put(STEPS, JSONArray().apply { item.steps.forEach { put(it.toJson()) } })
                },
            )
        }
        return JSONObject().put(V, VERSION).put(ITEMS, array).toString()
    }

    fun decode(json: String?): List<WorkoutItem>? = try {
        val root = JSONObject(json ?: return null)
        if (root.optInt(V) != VERSION) return null
        val array = root.getJSONArray(ITEMS)
        (0 until array.length()).map { array.getJSONObject(it).toItem() ?: return null }
    } catch (_: JSONException) {
        null
    }

    private fun WorkoutStep.toJson(): JSONObject {
        val json = JSONObject().put(KIND, kind.name.lowercase())
        when (val e = end) {
            is StepEnd.Time -> json.put(END, END_TIME).put(END_VALUE, e.durationS)
            is StepEnd.Distance -> json.put(END, END_DISTANCE).put(END_VALUE, e.distanceM)
        }
        when (val t = target) {
            StepTarget.None -> json.put(TARGET, TARGET_NONE)
            is StepTarget.HeartRate -> json.put(TARGET, TARGET_HR).put(LOW, t.minBpm).put(HIGH, t.maxBpm)
            is StepTarget.Power -> json.put(TARGET, TARGET_POWER).put(LOW, t.minW).put(HIGH, t.maxW)
            is StepTarget.Speed -> json.put(TARGET, TARGET_SPEED).put(LOW, t.minMps).put(HIGH, t.maxMps)
            is StepTarget.Cadence -> json.put(TARGET, TARGET_CADENCE).put(LOW, t.minRpm).put(HIGH, t.maxRpm)
        }
        return json
    }

    private fun JSONObject.toItem(): WorkoutItem? = when (getString(TYPE)) {
        TYPE_STEP -> getJSONObject(STEPS).toStep()?.let(WorkoutItem::Single)
        TYPE_REPEAT -> {
            val array = getJSONArray(STEPS)
            val steps = (0 until array.length()).map { array.getJSONObject(it).toStep() ?: return null }
            WorkoutItem.Repeat(getInt(COUNT), steps)
        }
        else -> null
    }

    @Suppress("ReturnCount") // One early-out per unknown field of stored JSON (SEC-IN-03).
    private fun JSONObject.toStep(): WorkoutStep? {
        val kind = StepKind.entries.firstOrNull { it.name.equals(getString(KIND), ignoreCase = true) } ?: return null
        val end = when (getString(END)) {
            END_TIME -> StepEnd.Time(getLong(END_VALUE))
            END_DISTANCE -> StepEnd.Distance(getDouble(END_VALUE))
            else -> return null
        }
        val target = when (getString(TARGET)) {
            TARGET_NONE -> StepTarget.None
            TARGET_HR -> StepTarget.HeartRate(getInt(LOW), getInt(HIGH))
            TARGET_POWER -> StepTarget.Power(getInt(LOW), getInt(HIGH))
            TARGET_SPEED -> StepTarget.Speed(getDouble(LOW), getDouble(HIGH))
            TARGET_CADENCE -> StepTarget.Cadence(getInt(LOW), getInt(HIGH))
            else -> return null
        }
        return WorkoutStep(kind, end, target)
    }
}
