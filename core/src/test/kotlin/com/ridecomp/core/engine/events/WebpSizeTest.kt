package com.ridecomp.core.engine.events

import com.ridecomp.core.testing.testImage
import java.util.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WebpSizeTest {
    @Test
    fun `the size is read from all three kinds of WebP`() {
        listOf(LOSSY, LOSSLESS, EXTENDED).forEach { assertEquals(37 to 21, webpSize(decode(it)), it) }
        assertEquals(1_080 to 1_920, webpSize(testImage("a", EventImageKind.STORY)))
    }

    @Test
    fun `anything else has no size and never throws`() {
        assertNull(webpSize(ByteArray(0)))
        assertNull(webpSize("\u0089PNG and more than thirty bytes of it".toByteArray()))
        assertNull(webpSize("RIFF0000WEBPVP9 0000 and more than that".toByteArray()))
        listOf(LOSSY, LOSSLESS, EXTENDED).map(::decode).forEach { image ->
            image.indices.forEach { webpSize(image.copyOf(it)) }
            val random = Random(1)
            repeat(1_000) {
                val broken = image.copyOf().also { it[random.nextInt(it.size)] = random.nextInt().toByte() }
                webpSize(broken)
            }
        }
    }

    private fun decode(text: String) = Base64.getDecoder().decode(text)

    private companion object {
        /** 37 by 21, made with libwebp. */
        const val LOSSY = "UklGRkoAAABXRUJQVlA4ID4AAABwAwCdASolABUAPtFmrFCoJaQipWgBABoJZwDPkoAAL4urIoAA/ujXH9fAFP2f" +
            "/+N48CvJdlGCViYDAAAAAA=="
        const val LOSSLESS = "UklGRh4AAABXRUJQVlA4TBEAAAAvJAAFAAdQlCJXof+BiOh/AAA="
        const val EXTENDED =
            "UklGRm4AAABXRUJQVlA4WAoAAAAQAAAAJAAAFAAAQUxQSAoAAAABB1CtiAhERP8DVlA4ID4AAABwAwCdASolABUA" +
                "PtFmrFCoJaQipWgBABoJZwDPkoAAL4urIoAA/ujXH9fAFP2f/+N48CvJdlGCViYDAAAAAA=="
    }
}
