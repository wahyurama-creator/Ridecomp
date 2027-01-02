package com.ridecomp.core.engine.events

import com.ridecomp.core.config.EventConfig
import com.ridecomp.core.model.AppLanguage
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A text of an event in both languages of the app. */
public data class EventText(val id: String, val en: String) {
    /** For a [language] of the phone, e.g. "in". */
    public fun inLanguage(language: String): String = if (AppLanguage.isIndonesian(language)) id else en
}

public data class EventTexts(
    /** Short, for the home screen: "Ramadan". */
    val name: EventText,
    /** "Ramadan 1448 H". */
    val title: EventText,
    val description: EventText,
    /** On the share card: "Gowes Ramadan". */
    val cardTitle: EventText,
    /** Under [cardTitle]; null for the date of the ride. */
    val cardSubtitle: EventText?,
    /** What the badge is called: "5 ride Ramadan". */
    val badge: EventText,
)

/** Colours (ARGB) and hashtag of the share card. */
public data class EventStyle(val titleColor: Int, val accentColor: Int, val mutedColor: Int, val hashtag: String)

public enum class ChallengeKind(public val maxTarget: Int) {
    RIDES(maxTarget = 60),
    TOTAL_KM(maxTarget = 2_000),

    /** One ride of that many kilometres. */
    LONGEST_KM(maxTarget = 300),
}

public data class EventChallenge(val kind: ChallengeKind, val target: Int)

/** The images of an event, WebP of exactly this size. */
public enum class EventImageKind(public val widthPx: Int, public val heightPx: Int, public val maxBytes: Int) {
    STORY(widthPx = 1_080, heightPx = 1_920, maxBytes = 300 * 1_024),
    SQUARE(widthPx = 1_080, heightPx = 1_080, maxBytes = 300 * 1_024),
    BANNER(widthPx = 1_080, heightPx = 450, maxBytes = 150 * 1_024),

    /** Small: it is kept in the database with the badge. */
    BADGE(widthPx = 512, heightPx = 512, maxBytes = 100 * 1_024),
}

/** An image in the events folder of the site; on the phone its file is called after [sha256] (SEC-IN-04). */
public data class EventImage(val file: String, val sha256: String)

/** A seasonal event (T39.5). [days] are whole days on the clock of the phone, the last one included. */
public data class AppEvent(
    val id: String,
    val days: ClosedRange<LocalDate>,
    val texts: EventTexts,
    val style: EventStyle,
    val challenge: EventChallenge,
    val images: Map<EventImageKind, EventImage>,
)

/** What the site lists; a list made later has a higher [serial]. */
public data class EventList(val serial: Long, val events: List<AppEvent>)

/** Why the app cannot use this event, null when it can. Its content comes from the network (SEC-IN). */
public fun AppEvent.problem(): String? = when {
    !ID.matches(id) -> "id is not 3 to 40 of a-z, 0-9 and -"
    days.isEmpty() -> "it ends before it starts"
    ChronoUnit.DAYS.between(
        days.start,
        days.endInclusive,
    ) >= EventConfig.MAX_DAYS -> "more than ${EventConfig.MAX_DAYS} days"
    !HASHTAG.matches(style.hashtag) -> "hashtag is not # with 2 to 30 letters or digits"
    challenge.target !in 1..challenge.kind.maxTarget -> "target is not 1 to ${challenge.kind.maxTarget}"
    else -> texts.problem() ?: images.problem()
}

private fun EventTexts.problem(): String? = listOfNotNull(
    Triple("name", name, EventConfig.MAX_NAME_CHARS),
    Triple("title", title, EventConfig.MAX_TITLE_CHARS),
    Triple("description", description, EventConfig.MAX_TEXT_CHARS),
    Triple("card title", cardTitle, EventConfig.MAX_TITLE_CHARS),
    cardSubtitle?.let { Triple("card subtitle", it, EventConfig.MAX_TITLE_CHARS) },
    Triple("badge", badge, EventConfig.MAX_TITLE_CHARS),
).firstOrNull { (_, text, max) -> !text.id.isPlain(max) || !text.en.isPlain(max) }
    ?.let { (what, _, max) -> "$what is empty, longer than $max or holds a control character" }

/** One line of text: no line breaks and nothing that turns the reading direction. */
internal fun String.isPlain(maxChars: Int): Boolean = isNotBlank() &&
    length <= maxChars &&
    none { it.isISOControl() || it.category == CharCategory.FORMAT }

private fun Map<EventImageKind, EventImage>.problem(): String? = EventImageKind.entries.firstOrNull { kind ->
    val image = this[kind]
    image == null || !IMAGE_FILE.matches(image.file) || !SHA_256.matches(image.sha256)
}?.let { "image $it is missing or its file name or hash is wrong" }
    ?: "an image is used twice".takeIf { values.distinctBy { it.sha256 }.size < size }

private val ID = Regex("[a-z0-9][a-z0-9-]{2,39}")
private val HASHTAG = Regex("#[A-Za-z0-9]{2,30}")
private val IMAGE_FILE = Regex("[a-z0-9][a-z0-9-]{0,59}\\.webp")
private val SHA_256 = Regex("[0-9a-f]{64}")
