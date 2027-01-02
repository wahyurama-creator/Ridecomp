package com.ridecomp.platform.site

import com.ridecomp.core.engine.events.EventText
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The array [key] of a list of the site in this [format]; a [JSONException] when it is none. */
internal fun listIn(json: String, key: String, format: Int): JSONArray {
    if (json.isTooDeep()) throw JSONException("too many levels")
    val root = JSONObject(json)
    val found = root.optInt(FORMAT)
    if (found != format) throw JSONException("format $found, not $format")
    return root.getJSONArray(key)
}

internal fun JSONObject.text(key: String): EventText =
    getJSONObject(key).let { EventText(it.getString("id"), it.getString("en")) }

internal fun JSONObject.color(key: String): Int {
    val text = getString(key)
    require(COLOR.matches(text)) { "colour $key is not like #FFDF8A" }
    return text.drop(1).toInt(radix = 16) or OPAQUE
}

/** Android's JSON reader calls itself for every level and would run out of stack. */
private fun String.isTooDeep(): Boolean {
    var depth = 0
    return any {
        if (it == '{' || it == '[') depth++
        if (it == '}' || it == ']') depth--
        depth > MAX_DEPTH
    }
}

private const val FORMAT = "format"
private const val OPAQUE = 0xFF shl 24

/** The list of cities has the most levels: eight. */
private const val MAX_DEPTH = 10
private val COLOR = Regex("#[0-9A-Fa-f]{6}")
