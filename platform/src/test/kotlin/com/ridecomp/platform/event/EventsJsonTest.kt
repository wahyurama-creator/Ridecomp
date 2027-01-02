package com.ridecomp.platform.event

import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.EventImage
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.EventStyle
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.site.SignedFiles
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestSigner
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.json.JSONArray
import org.json.JSONObject

class EventsJsonTest {
    private val signer = TestSigner()
    private val logger = RecordingLogger()
    private val reader = EventsJson(SignedFiles(signer.publicKey), logger)

    @Test
    fun `only a list signed by the project is read`() {
        val signed = signer.sign("events/events.signed", list(event()), serial = 7)
        assertEquals(7, reader.read(signed)?.serial)
        assertEquals(emptyList(), logger.entries)

        val forged = TestSigner().sign("events/events.signed", list(event()), serial = 8)
        val changed = signed.decodeToString().replace("Finish 5 rides", "Visit my site").toByteArray()
        val ofAnotherPlace = signer.sign("places/places.signed", list(event()))
        listOf(forged, changed, ofAnotherPlace, list(event()).toByteArray(), ByteArray(0)).forEach {
            assertNull(reader.read(it))
            assertEquals("The list of events is not signed by the project", logger.entries.last().message)
        }
    }

    @Test
    fun `an event is read whole`() {
        val event = assertNotNull(read(list(event()))).single()

        assertEquals("ramadan-2027", event.id)
        assertEquals(LocalDate.of(2027, 2, 8)..LocalDate.of(2027, 3, 9), event.days)
        assertEquals(EventText("Selesaikan 5 ride.", "Finish 5 rides."), event.texts.description)
        assertEquals(EventText("Gowes Ramadan", "Ramadan ride"), event.texts.cardTitle)
        assertNull(event.texts.cardSubtitle)
        val white = 0xFFFFFFFF.toInt()
        assertEquals(EventStyle(white, 0xFFFFDF8A.toInt(), 0xFFC9BDEB.toInt(), "#RideCompRamadan"), event.style)
        assertEquals(EventChallenge(ChallengeKind.RIDES, target = 5), event.challenge)
        assertEquals(EventImage("ramadan-badge.webp", "4".repeat(64)), event.images[EventImageKind.BADGE])
        assertEquals(EventImageKind.entries.toSet(), event.images.keys)
    }

    @Test
    fun `the line under the card title is optional`() {
        val event = event().put("cardSubtitle", text("Mohon maaf lahir dan batin", "Happy Eid"))

        assertEquals("Happy Eid", read(list(event))?.single()?.texts?.cardSubtitle?.en)
    }

    @Test
    fun `an event that is wrong is left out with its reason, the others stay`() {
        val wrong = listOf(
            "challenge" to JSONObject().put("kind", "climb").put("target", 5),
            "challenge" to JSONObject().put("kind", "rides").put("target", 0),
            "challenge" to JSONObject().put("kind", "rides").put("target", "five"),
            "start" to "2027-02-30",
            "start" to "+12027-02-08",
            "start" to "8 Februari",
            "end" to "2027-02-07",
            "title" to text("a", "b").apply { remove("en") },
            "title" to 7,
            "title" to text("a".repeat(41), "b"),
            "hashtag" to "Ramadan",
            "colors" to JSONObject().put("title", "#FFF").put("accent", "#FFDF8A").put("muted", "#C9BDEB"),
            "images" to JSONObject(),
            "images" to JSONArray(),
        )

        wrong.forEach { (key, value) ->
            val before = logger.entries.size
            val events = read(list(event().put("id", "wrong").put(key, value), event()))
            assertEquals(listOf("ramadan-2027"), events?.map { it.id }, "$key $value")
            assertEquals(before + 1, logger.entries.size, "$key $value")
        }
        assertEquals(listOf("ramadan-2027"), read(list(event().apply { remove("id") }, event()))?.map { it.id })
    }

    @Test
    fun `the log says what is wrong, for who makes the files`() {
        val climb = JSONObject().put("kind", "climb").put("target", 5)
        read(list(event().put("challenge", climb)))
        assertEquals("Event 1 left out: there is no challenge \"climb\"", logger.entries.last().message)

        read("""{"format":2,"events":[]}""")
        assertEquals("Unreadable list of events: format 2, not 1", logger.entries.last().message)
    }

    @Test
    fun `the second event with the same id and all beyond the limit are left out`() {
        val events = (1..25).map { event().put("id", "event-$it") }

        assertEquals(1, read(list(event(), event()))?.size)
        assertEquals(20, read(list(*events.toTypedArray()))?.size)
    }

    @Test
    fun `a list of another format or no list at all is not read`() {
        val whole = JSONObject(list(event()))

        assertNull(read(whole.put("format", 2).toString()))
        assertNull(read("""{"events":[]}"""))
        assertNull(read("""{"format":1}"""))
        assertNull(read("<html>Not found</html>"))
        assertNull(read(""))
        assertEquals(emptyList(), read("""{"format":1,"events":[]}"""))
        assertEquals(emptyList(), read("""{"format":1,"events":[3,null,"x",[]]}"""))
    }

    @Test
    fun `damaged lists never throw`() {
        val json = list(event(), event().put("id", "second"))
        json.indices.step(7).forEach { read(json.take(it)) }
        val random = Random(1)
        repeat(FUZZ_RUNS) {
            val broken = json.toCharArray()
            repeat(1 + random.nextInt(5)) { broken[random.nextInt(broken.size)] = random.nextInt(128).toChar() }
            read(broken.concatToString())
        }
        // Deeper than any stack: org.json gives up by itself or the reader does.
        assertNull(read("[".repeat(60_000)))
        assertNull(read("""{"format":1,"events":""" + "[".repeat(60_000)))
        assertTrue(logger.entries.isNotEmpty())
    }

    private fun list(vararg events: JSONObject) =
        JSONObject().put("format", 1).put("events", JSONArray(events.toList())).toString()

    private fun event() = JSONObject()
        .put("id", "ramadan-2027").put("start", "2027-02-08").put("end", "2027-03-09")
        .put("name", text("Ramadan", "Ramadan")).put("title", text("Ramadan 1448 H", "Ramadan 1448 H"))
        .put("description", text("Selesaikan 5 ride.", "Finish 5 rides."))
        .put("cardTitle", text("Gowes Ramadan", "Ramadan ride")).put("badge", text("5 ride Ramadan", "5 Ramadan rides"))
        .put("colors", JSONObject().put("title", "#FFFFFF").put("accent", "#FFDF8A").put("muted", "#c9bdeb"))
        .put("hashtag", "#RideCompRamadan")
        .put("challenge", JSONObject().put("kind", "rides").put("target", 5))
        .put(
            "images",
            JSONObject().put("story", image("story", 1)).put("square", image("square", 2))
                .put("banner", image("banner", 3)).put("badge", image("badge", 4)),
        )

    private fun text(id: String, en: String) = JSONObject().put("id", id).put("en", en)

    private fun read(json: String) = reader.read(signer.sign("events/events.signed", json))?.events

    private fun image(name: String, digit: Int) =
        JSONObject().put("file", "ramadan-$name.webp").put("sha256", "$digit".repeat(64))

    private companion object {
        const val FUZZ_RUNS = 3_000
    }
}
