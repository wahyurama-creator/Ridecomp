package com.ridecomp.feature.settings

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
        listOf("values", "values-in").forEach { folder ->
            val file = File("src/main/res/$folder/strings.xml").readText()
            fun text(name: String) = checkNotNull(Regex("""<string name="$name"[^>]*>(.*?)</string>""").find(file))
                .groupValues[1]
            val body = text("guide_offline_maps_body")

            assertTrue(body.contains(text("map_detail_title")), folder)
            assertTrue(body.contains(text("map_detail_auto")), folder)
            listOf("off", "light", "medium", "full").forEach { level ->
                val name = text("map_detail_$level")
                assertTrue(body.contains("\\n• $name: "), "$folder $name")
            }
        }
    }
}
