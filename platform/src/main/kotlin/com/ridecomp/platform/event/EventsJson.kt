package com.ridecomp.platform.event

import com.ridecomp.core.config.EventConfig
import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.EventImage
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.EventList
import com.ridecomp.core.engine.events.EventStyle
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.events.EventTexts
import com.ridecomp.core.engine.events.problem
import com.ridecomp.core.engine.site.SignedFiles
import com.ridecomp.core.source.EventListReader
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
import java.time.LocalDate
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The site's list of events (04-INTEGRATIONS §F). Nothing of it is read unless the project signed it (D-400). Even
 * then it is untrusted input (SEC-IN): reading never throws, and an event that is not right in every part is left out
 * while the others stay.
 */
class EventsJson(private val files: SignedFiles, private val logger: Logger) : EventListReader {
    override fun read(file: ByteArray): EventList? {
        val signed = files.open(EventConfig.LIST_PATH, file)
        if (signed == null) logger.warn(TAG) { "The list of events is not signed by the project" }
        val events = signed?.let {
            read(it.text) { index, reason -> logger.info(TAG) { "Event ${index + 1} left out: ${reason.message}" } }
        }
        return events?.let { EventList(signed.serial, it) }
    }

    /** The text of the list; [onLeftOut] gets the place in it and the reason. Also checks the files before upload. */
    fun read(json: String, onLeftOut: (index: Int, reason: Throwable) -> Unit): List<AppEvent>? {
        val list = listIn(json) ?: return null
        val events = linkedMapOf<String, AppEvent>()
        for (index in 0 until list.length()) {
            runCatchingCancellable {
                require(index < EventConfig.MAX_EVENTS) { "more than ${EventConfig.MAX_EVENTS} events" }
                val event = list.getJSONObject(index).toEvent()
                val problem = event.problem()
                require(problem == null) { "$problem" }
                require(event.id !in events) { "its id is used twice" }
                events[event.id] = event
            }.onFailure { onLeftOut(index, it) }
        }
        return events.values.toList()
    }

    private fun listIn(json: String): JSONArray? = try {
        val root = if (json.isTooDeep()) JSONObject() else JSONObject(json)
        val format = root.optInt(FORMAT)
        if (format == EventConfig.FORMAT) {
            root.getJSONArray(EVENTS)
        } else {
            logger.warn(TAG) { "The list of events has format $format, not ${EventConfig.FORMAT}" }
            null
        }
    } catch (error: JSONException) {
        logger.warn(TAG, error) { "Unreadable list of events" }
        null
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

    private fun JSONObject.toEvent() = AppEvent(
        id = getString("id"),
        days = date("start")..date("end"),
        texts = EventTexts(
            name = text("name"),
            title = text("title"),
            description = text("description"),
            cardTitle = text("cardTitle"),
            cardSubtitle = if (has(CARD_SUBTITLE)) text(CARD_SUBTITLE) else null,
            badge = text("badge"),
        ),
        style = getJSONObject("colors").let {
            EventStyle(it.color("title"), it.color("accent"), it.color("muted"), getString("hashtag"))
        },
        challenge = getJSONObject("challenge").let { challenge ->
            val name = challenge.getString("kind")
            val kind = ChallengeKind.entries.firstOrNull { it.name.lowercase(Locale.ROOT) == name }
            EventChallenge(requireNotNull(kind) { "there is no challenge \"$name\"" }, challenge.getInt("target"))
        },
        images = getJSONObject("images").let { images ->
            EventImageKind.entries.associateWith { kind ->
                val image = images.getJSONObject(kind.name.lowercase(Locale.ROOT))
                EventImage(image.getString("file"), image.getString("sha256"))
            }
        },
    )

    private fun JSONObject.text(key: String): EventText =
        getJSONObject(key).let { EventText(it.getString("id"), it.getString("en")) }

    /** Only "2027-02-08": Java also reads years of more digits, which later sums cannot hold. */
    private fun JSONObject.date(key: String): LocalDate {
        val text = getString(key)
        require(DATE.matches(text)) { "$key is not a date like 2027-02-08" }
        return LocalDate.parse(text)
    }

    private fun JSONObject.color(key: String): Int {
        val text = getString(key)
        require(COLOR.matches(text)) { "colour $key is not like #FFDF8A" }
        return text.drop(1).toInt(radix = 16) or OPAQUE
    }

    private companion object {
        const val TAG = "Events"
        const val FORMAT = "format"
        const val EVENTS = "events"
        const val CARD_SUBTITLE = "cardSubtitle"
        const val OPAQUE = 0xFF shl 24

        /** The list itself has five levels. */
        const val MAX_DEPTH = 8
        val DATE = Regex("""\d{4}-\d{2}-\d{2}""")
        val COLOR = Regex("#[0-9A-Fa-f]{6}")
    }
}
