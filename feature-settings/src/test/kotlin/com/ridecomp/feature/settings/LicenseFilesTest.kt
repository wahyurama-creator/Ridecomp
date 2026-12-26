package com.ridecomp.feature.settings

import com.ridecomp.feature.settings.viewmodel.OssComponent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the licenses of the place names and the map font ask to pass on (T27.7). */
class LicenseFilesTest {
    private fun raw(name: String) = File("src/main/res/raw/$name.txt").readText()

    @Test
    fun `Overture and the font are on the page`() {
        assertTrue(
            OssComponent.entries.map {
                it.textRes
            }.containsAll(listOf(R.raw.license_overture, R.raw.license_noto_sans)),
        )
    }

    @Test
    fun `the Overture text holds the CDLA agreement and the notice of Foursquare`() {
        val text = raw("license_overture")

        listOf(
            "Community Data License Agreement - Permissive - Version 2.0",
            "5.4. \"Results\" means",
            "Foursquare Labs, Inc. All rights reserved.",
            "http://www.apache.org/licenses/LICENSE-2.0",
            "https://creativecommons.org/publicdomain/zero/1.0/",
        ).forEach { assertTrue(text.contains(it), it) }
    }

    @Test
    fun `the font license is the one shipped with the font`() {
        assertEquals(File("../ui-common/src/main/assets/fonts/OFL.txt").readText(), raw("license_noto_sans"))
    }
}
