package com.ridecomp.feature.settings

import com.ridecomp.feature.settings.ui.MapPreviewPart
import com.ridecomp.feature.settings.ui.previewOrNull
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The example maps of the map detail page (T27.7): a new recording must keep the size the code cuts them by. */
class MapPreviewFilesTest {
    private val files = File("src/main/res/raw").listFiles().orEmpty()
        .filter { it.name.startsWith("map_preview_") }

    @Test
    fun `every level and theme has a picture of the same size`() {
        val whole = MapPreviewPart.WHOLE

        assertEquals(LEVELS_AND_THEMES, files.size)
        files.forEach { assertEquals(whole.width to whole.height, it.webpSize(), it.name) }
        assertTrue(MapPreviewPart.DETAIL.run { left + width <= whole.width && top + height <= whole.height })
    }

    @Test
    fun `together they stay within 300 KB`() {
        assertTrue(files.sumOf { it.length() } <= MAX_BYTES)
    }

    @Test
    fun `an unreadable picture is reported and left empty, but leaving the page is no error`() {
        val errors = mutableListOf<Throwable>()

        assertEquals("picture", previewOrNull(errors::add) { "picture" })
        assertNull(previewOrNull<String>(errors::add) { error("damaged") })
        assertEquals(listOf("damaged"), errors.map { it.message })

        assertFailsWith<CancellationException> { previewOrNull<String>(errors::add) { throw CancellationException() } }
        assertEquals(1, errors.size)
    }

    /** From the frame header of a lossy WebP. */
    private fun File.webpSize(): Pair<Int, Int> {
        val header = ByteBuffer.wrap(readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        return header.getShort(WIDTH_OFFSET).toInt() to header.getShort(WIDTH_OFFSET + 2).toInt()
    }

    private companion object {
        const val LEVELS_AND_THEMES = 8
        const val MAX_BYTES = 300_000L
        const val WIDTH_OFFSET = 26
    }
}
