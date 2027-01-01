package com.ridecomp.platform.event

import com.ridecomp.core.config.EventConfig
import com.ridecomp.core.engine.events.EventImage
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.webpSize
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.sha256Of
import com.ridecomp.core.testing.testEvent
import com.ridecomp.core.testing.testImage
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.json.JSONArray
import org.json.JSONObject

/**
 * Checks `site/events` with the app's own reader before it goes to the site, so the two can never disagree
 * (scripts/check-events.sh).
 */
class SiteEventsTest {
    private val sample = createTempDirectory().toFile()

    @AfterTest
    fun tearDown() {
        sample.deleteRecursively()
    }

    @Test
    fun `the events made for the site are right in every part`() {
        val folder = File("../site/events")
        if (folder.exists()) assertEquals(emptyList(), problemsIn(folder))
    }

    @Test
    fun `the check finds what the app would refuse`() {
        writeSample()
        assertEquals(emptyList(), problemsIn(sample))

        File(sample, "ramadan-2027-badge.webp").writeBytes(testImage("other", EventImageKind.BADGE))
        File(sample, "ramadan-2027-story.webp").delete()
        File(sample, "old.webp").writeBytes(ByteArray(1))
        assertEquals(3, problemsIn(sample).size, problemsIn(sample).toString())

        writeSample(hashtag = "Ramadan")
        assertTrue(problemsIn(sample).first().startsWith("event 1: "))
        File(sample, EventConfig.LIST_FILE).writeText("{}")
        assertEquals(listOf("events.json is no list of format 1"), problemsIn(sample))
    }

    private fun problemsIn(folder: File): List<String> {
        val list = File(folder, EventConfig.LIST_FILE)
        val problems = mutableListOf<String>()
        if (list.length() > EventConfig.MAX_LIST_BYTES) problems += "events.json is larger than the app reads"
        val events = EventsJson(RecordingLogger()).read(list.readText()) { index, reason ->
            problems += "event ${index + 1}: ${reason.message}"
        } ?: return listOf("events.json is no list of format ${EventConfig.FORMAT}")
        val images = events.flatMap { it.images.entries }
        images.mapNotNullTo(problems) { (kind, image) -> problemOf(kind, image, File(folder, image.file)) }
        val unused = folder.list().orEmpty().toSet() - images.map { it.value.file }.toSet() - EventConfig.LIST_FILE
        return problems + unused.map { "$it belongs to no event" }
    }

    private fun problemOf(kind: EventImageKind, image: EventImage, file: File): String? {
        val bytes = if (file.exists()) file.readBytes() else return "${image.file} is missing"
        return when {
            sha256Of(bytes) != image.sha256 -> "${image.file} has the hash ${sha256Of(bytes)}"
            webpSize(bytes) != kind.widthPx to kind.heightPx ->
                "${image.file} is not WebP of ${kind.widthPx} by ${kind.heightPx}"
            bytes.size > kind.maxBytes -> "${image.file} is larger than ${kind.maxBytes} bytes"
            else -> null
        }
    }

    private fun writeSample(hashtag: String = "#RideCompRamadan") {
        val event = testEvent("ramadan-2027", "2027-02-08", "2027-03-09")
        val text = JSONObject().put("id", "Ramadan").put("en", "Ramadan")
        val images = JSONObject()
        event.images.forEach { (kind, image) ->
            File(sample, image.file).writeBytes(testImage(event.id, kind))
            images.put(kind.name.lowercase(), JSONObject().put("file", image.file).put("sha256", image.sha256))
        }
        val json = JSONObject().put("id", event.id).put("start", "2027-02-08").put("end", "2027-03-09")
            .put("colors", JSONObject().put("title", "#FFFFFF").put("accent", "#FFDF8A").put("muted", "#C9BDEB"))
            .put("hashtag", hashtag).put("images", images)
            .put("challenge", JSONObject().put("kind", "rides").put("target", 5))
        listOf("name", "title", "description", "cardTitle", "badge").forEach { json.put(it, text) }
        val list = JSONObject().put("format", EventConfig.FORMAT).put("events", JSONArray(listOf(json)))
        File(sample, EventConfig.LIST_FILE).writeText(list.toString())
    }
}
