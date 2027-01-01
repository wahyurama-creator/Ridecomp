package com.ridecomp.core.engine.events

import com.ridecomp.core.testing.testEvent
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AppEventTest {
    private val event = testEvent("ramadan-2027", "2027-02-08", "2027-03-09")

    @Test
    fun `a whole event is fine, also one of a single day and one over New Year`() {
        assertNull(event.problem())
        assertNull(testEvent("sepeda-2027", "2027-06-03", "2027-06-03").problem())
        assertNull(testEvent("nataru-2027", "2027-12-20", "2028-01-01").problem())
        assertNull(event.copy(days = days("2027-02-01", "2027-04-01")).problem(), "60 days")
    }

    @Test
    fun `days in the wrong order or too many are refused`() {
        assertNotNull(event.copy(days = days("2027-02-08", "2027-02-07")).problem())
        assertNotNull(event.copy(days = days("2027-02-01", "2027-04-02")).problem(), "61 days")
    }

    @Test
    fun `an id or a hashtag with odd characters is refused`() {
        listOf("", "ab", "Ramadan", "../x", "a b c", "a".repeat(41)).forEach {
            assertNotNull(event.copy(id = it).problem(), it)
        }
        listOf("", "#", "Ramadan", "#Gowes Ramadan", "#" + "a".repeat(31)).forEach {
            assertNotNull(event.copy(style = event.style.copy(hashtag = it)).problem(), it)
        }
    }

    @Test
    fun `an empty, too long or multi-line text is refused in either language`() {
        fun withName(name: EventText) = event.copy(texts = event.texts.copy(name = name))

        listOf(" ", "a".repeat(21), "a\nb", "a\u202Eb").forEach {
            assertNotNull(withName(EventText(it, "x")).problem(), it)
            assertNotNull(withName(EventText("x", it)).problem(), it)
        }
        assertNull(withName(EventText("a".repeat(20), "x")).problem())
        assertNotNull(event.copy(texts = event.texts.copy(cardSubtitle = EventText("", ""))).problem())
        assertNotNull(event.copy(texts = event.texts.copy(description = EventText("a".repeat(241), "x"))).problem())
    }

    @Test
    fun `a target out of range is refused`() {
        ChallengeKind.entries.forEach { kind ->
            assertNotNull(event.copy(challenge = EventChallenge(kind, target = 0)).problem())
            assertNull(event.copy(challenge = EventChallenge(kind, kind.maxTarget)).problem())
            assertNotNull(event.copy(challenge = EventChallenge(kind, kind.maxTarget + 1)).problem())
        }
    }

    @Test
    fun `every image is needed, with a plain file name and a whole hash`() {
        fun withStory(image: EventImage) = event.copy(images = event.images + (EventImageKind.STORY to image))
        val story = event.images.getValue(EventImageKind.STORY)

        assertNotNull(event.copy(images = event.images - EventImageKind.BADGE).problem())
        assertNotNull(withStory(event.images.getValue(EventImageKind.SQUARE)).problem(), "one image twice")
        listOf("story.png", "../story.webp", "a/story.webp", "https://x.y/story.webp", ".webp").forEach {
            assertNotNull(withStory(story.copy(file = it)).problem(), it)
        }
        listOf("", "events.json", story.sha256.dropLast(1), story.sha256.uppercase()).forEach {
            assertNotNull(withStory(story.copy(sha256 = it)).problem(), it)
        }
    }

    private fun days(start: String, end: String) = LocalDate.parse(start)..LocalDate.parse(end)
}
