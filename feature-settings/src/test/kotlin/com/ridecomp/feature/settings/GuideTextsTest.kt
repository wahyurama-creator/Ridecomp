package com.ridecomp.feature.settings

import com.ridecomp.core.engine.planner.RouteStyle
import com.ridecomp.core.model.GuideTopic
import com.ridecomp.feature.settings.ui.GUIDE_TEXTS
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GuideTextsTest {
    @Test
    fun `every help topic has its texts`() {
        assertEquals(GuideTopic.entries.toSet(), GUIDE_TEXTS.keys)
    }

    @Test
    fun `the map topic names the page and its four levels as the page does, in both languages`() {
        LANGUAGES.forEach { folder ->
            val body = text(SETTINGS, folder, "guide_offline_maps_body")

            assertTrue(body.contains(text(SETTINGS, folder, "map_detail_title")), folder)
            assertTrue(body.contains(text(SETTINGS, folder, "map_detail_auto")), folder)
            listOf("off", "light", "medium", "full").forEach { level ->
                val name = text(SETTINGS, folder, "map_detail_$level")
                assertTrue(body.contains("\\n• $name: "), "$folder $name")
            }
        }
    }

    @Test
    fun `the topic about drawing a route uses the names on its buttons, in both languages`() {
        LANGUAGES.forEach { folder ->
            val body = text(SETTINGS, folder, "guide_create_route_body")

            assertTrue(body.contains(text(SETTINGS, folder, "guide_routes_gpx_title")), folder)
            listOf(
                "routes_create", "planner_save", "planner_save_route", "planner_remove", "planner_close_loop",
                "planner_edit_title", "planner_styles", "planner_leg_change", "planner_choice_direct",
                "planner_choice_straight",
            ).forEach { assertTrue(body.contains(text(ROUTES, folder, it)), "$folder $it") }
            RouteStyle.entries.forEach { style ->
                val name = text(ROUTES, folder, "planner_style_${style.name.lowercase()}")
                assertTrue(body.contains("\\n• $name: "), "$folder $name")
            }
        }
    }

    @Test
    fun `the topics about recording and Strava use the names on the buttons, in both languages`() {
        LANGUAGES.forEach { folder ->
            val firstRide = text(SETTINGS, folder, "guide_first_ride_body")
            listOf("ride_start_button", "ride_pause", "summary_save", "summary_continue").forEach {
                assertTrue(firstRide.contains(text(RIDE, folder, it)), "$folder $it")
            }
            // With the full stop: nothing may follow the name.
            assertTrue(firstRide.contains(text(RIDE, folder, "ride_finish_save") + "."), "$folder ride_finish_save")
            assertTrue(firstRide.contains(text(HISTORY, folder, "detail_continue")), "$folder detail_continue")

            val strava = text(SETTINGS, folder, "guide_export_strava_body")
            listOf("detail_strava_upload", "detail_strava_view", "detail_strava_upload_again").forEach {
                assertTrue(strava.contains(text(HISTORY, folder, it)), "$folder $it")
            }
        }
    }

    @Test
    fun `the topic about sensors uses the names on the buttons, in both languages`() {
        LANGUAGES.forEach { folder ->
            val body = text(SETTINGS, folder, "guide_sensors_body")

            listOf("sensors_scan_action", "sensors_check", "sensors_check_save", "sensors_zero").forEach {
                assertTrue(body.contains(text(SENSORS, folder, it)), "$folder $it")
            }
            assertTrue(body.contains(text(SETTINGS, folder, "settings_bikes")), "$folder settings_bikes")
            assertTrue(body.contains(text(RIDE, folder, "bike_tyre"), ignoreCase = true), "$folder bike_tyre")
        }
    }

    @Test
    fun `the topic about badges uses the names on their pages, in both languages`() {
        LANGUAGES.forEach { folder ->
            val body = text(SETTINGS, folder, "guide_badges_body")

            listOf(
                "history_title",
                "badges_title",
                "cities_title",
                "badges_route",
                "passport_title",
                "mission_pick",
                "streak_reminder",
            ).forEach { assertTrue(body.contains(text(HISTORY, folder, it)), "$folder $it") }
            listOf("settings_update", "events_on").forEach {
                assertTrue(body.contains(text(SETTINGS, folder, it)), "$folder $it")
            }
        }
    }

    private fun text(module: String, folder: String, name: String): String {
        val file = File("../$module/src/main/res/$folder/strings.xml").readText()
        return checkNotNull(Regex("""<string name="$name"[^>]*>(.*?)</string>""").find(file), { "$folder $name" })
            .groupValues[1]
    }

    private companion object {
        const val SETTINGS = "feature-settings"
        const val ROUTES = "feature-routes"
        const val RIDE = "feature-ride"
        const val HISTORY = "feature-history"
        const val SENSORS = "feature-sensors"
        val LANGUAGES = listOf("values", "values-in")
    }
}
