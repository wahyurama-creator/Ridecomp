package com.ridecomp.platform.city

import com.ridecomp.core.engine.cities.EmblemColor
import com.ridecomp.core.engine.cities.EmblemShape
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.site.SignedFiles
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestSigner
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.json.JSONArray
import org.json.JSONObject

class CitiesJsonTest {
    private val signer = TestSigner()
    private val logger = RecordingLogger()
    private val reader = CitiesJson(SignedFiles(signer.publicKey), logger)

    private fun read(json: String) = reader.read(signer.sign("cities/cities.signed", json))?.cities

    @Test
    fun `only a list signed by the project for this place is read`() {
        assertEquals(7, reader.read(signer.sign("cities/cities.signed", list(city()), serial = 7))?.serial)

        listOf(
            TestSigner().sign("cities/cities.signed", list(city())),
            signer.sign("events/events.signed", list(city())),
            list(city()).toByteArray(),
        ).forEach {
            assertNull(reader.read(it))
            assertEquals("The list of cities is not signed by the project", logger.entries.last().message)
        }
    }

    @Test
    fun `a city is read whole`() {
        val city = assertNotNull(read(list(city()))).single()

        assertEquals("semarang" to "Semarang", city.id to city.name)
        val (climb, place) = city.spots
        assertEquals("semarang.gombel", climb.id)
        assertEquals("Gombel" to "Candisari", climb.name to climb.area)
        assertEquals(EventText("Tanjakan Gombel", "Gombel climb"), climb.title)
        assertEquals(
            SpotGoal.Climb(listOf(TrailPoint(-7.03, 110.42), TrailPoint(-7.02, 110.42)), gainM = 80.5),
            climb.goal,
        )
        assertEquals(SpotGoal.Place(TrailPoint(-6.98, 110.41), radiusM = 120.0), place.goal)
        assertEquals(0xFF7CC7E8.toInt(), climb.emblem.colors[EmblemColor.SKY])
        assertEquals(
            listOf(
                EmblemShape("M10 10L90 90Z", EmblemColor.GROUND, strokeWidth = null),
                EmblemShape("M10 10V20", EmblemColor.LIGHT, strokeWidth = 2.2f),
            ),
            climb.emblem.shapes,
        )
        assertEquals(emptyList(), logger.entries)
    }

    @Test
    fun `a city with one wrong part is left out whole with the reason, the others stay`() {
        fun broken(change: (JSONObject) -> Unit) = city().apply { change(getJSONArray("spots").getJSONObject(0)) }
        val wrong = listOf(
            city().put("id", "../x"),
            city().put("spots", JSONArray()),
            broken { it.put("id", "tugu-muda") },
            broken { it.remove("climb") },
            broken { it.getJSONObject("climb").put("gainM", "high") },
            broken { it.getJSONObject("climb").getJSONArray("line").put(JSONArray(listOf(1))) },
            broken { it.getJSONObject("emblem").getJSONObject("colors").put("ink", "red") },
            broken { it.getJSONObject("emblem").getJSONArray("shapes").getJSONObject(0).put("color", "pink") },
            broken { it.getJSONObject("emblem").getJSONArray("shapes").getJSONObject(0).put("path", "url(x)") },
        )
        wrong.forEach { city ->
            val read = read(list(city, city().put("id", "solo")))

            assertEquals(listOf("solo"), read?.map { it.id }, city.toString())
            assertTrue(logger.entries.last().message.startsWith("City 1 left out: "))
        }
    }

    @Test
    fun `the second city with the same id is left out`() {
        assertEquals(listOf("Semarang"), read(list(city(), city().put("name", "Solo")))?.map { it.name })
        assertEquals("City 2 left out: its id is used twice", logger.entries.single().message)
    }

    @Test
    fun `a list of another format or no list at all is not read`() {
        assertNull(read(JSONObject(list(city())).put("format", 2).toString()))
        assertNull(read("""{"format":1}"""))
        assertNull(read("<html>Not found</html>"))
        assertEquals(emptyList(), read("""{"format":1,"cities":[]}"""))
        assertEquals(emptyList(), read("""{"format":1,"cities":[3,null,"x",[]]}"""))
    }

    @Test
    fun `damaged lists never throw`() {
        val json = list(city())
        json.indices.step(7).forEach { read(json.take(it)) }
        val random = Random(1)
        repeat(FUZZ_RUNS) {
            val broken = json.toCharArray()
            repeat(1 + random.nextInt(5)) { broken[random.nextInt(broken.size)] = random.nextInt(128).toChar() }
            read(broken.concatToString())
        }
        assertNull(read("""{"format":1,"cities":""" + "[".repeat(60_000)))
    }

    private fun list(vararg cities: JSONObject) =
        JSONObject().put("format", 1).put("cities", JSONArray(cities.toList())).toString()

    private fun city() = JSONObject().put("id", "semarang").put("name", "Semarang").put(
        "spots",
        JSONArray(
            listOf(
                spot("gombel", "Gombel", "Candisari", "Tanjakan Gombel" to "Gombel climb").put(
                    "climb",
                    JSONObject().put("gainM", 80.5)
                        .put("line", JSONArray("[[-7.03,110.42],[-7.02,110.42]]")),
                ),
                spot("tugu-muda", "Tugu Muda", "Semarang Selatan", "Tugu Muda" to "Tugu Muda")
                    .put("place", JSONObject().put("lat", -6.98).put("lon", 110.41).put("radiusM", 120)),
            ),
        ),
    )

    private fun spot(id: String, name: String, area: String, title: Pair<String, String>) = JSONObject()
        .put("id", id).put("name", name).put("area", area)
        .put("title", JSONObject().put("id", title.first).put("en", title.second))
        .put(
            "emblem",
            JSONObject(
                """{"colors":{"sky":"#7CC7E8","ground":"#5D6B3A","ink":"#2B3319","light":"#F4F7E6","accent":"#8B9C58"},
                "shapes":[{"path":"M10 10L90 90Z","color":"ground"},
                {"path":"M10 10V20","color":"light","stroke":2.2}]}""",
            ),
        )

    private companion object {
        const val FUZZ_RUNS = 3_000
    }
}
