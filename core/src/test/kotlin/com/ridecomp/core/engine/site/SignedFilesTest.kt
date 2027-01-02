package com.ridecomp.core.engine.site

import com.ridecomp.core.testing.TestSigner
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SignedFilesTest {
    private val signer = TestSigner()
    private val files = SignedFiles(signer.publicKey)
    private val signed = signer.sign(PATH, TEXT, serial = 1_798_790_000)

    @Test
    fun `a file signed with the key of the project is opened`() {
        assertEquals(SignedText(1_798_790_000, TEXT), files.open(PATH, signed))
        assertEquals(SignedText(2, ""), files.open(PATH, signer.sign(PATH, "", serial = 2)))
    }

    @Test
    fun `a file signed with another key is refused`() {
        assertNull(files.open(PATH, TestSigner().sign(PATH, TEXT)))
    }

    @Test
    fun `a changed text, serial or place is refused`() {
        val file = signed.decodeToString()

        assertNull(files.open(PATH, file.replace("Gowes", "Gowez").toByteArray()))
        assertNull(files.open(PATH, (file + "\n").toByteArray()))
        assertNull(files.open(PATH, file.replace("1798790000", "1798790001").toByteArray()))
        assertNull(files.open("places/places.signed", signed))
    }

    @Test
    fun `a file without a signature or a damaged one is refused and never throws`() {
        listOf(
            "",
            "\n",
            TEXT,
            "1 \n$TEXT",
            "1 AAAA\n$TEXT",
            "-1 ${"A".repeat(96)}\n$TEXT",
            "1 ${"A".repeat(96)}\n$TEXT",
        )
            .forEach { assertNull(files.open(PATH, it.toByteArray()), it) }
        signed.indices.forEach { assertNull(files.open(PATH, signed.copyOf(it))) }
        val random = Random(1)
        repeat(1_000) {
            val index = random.nextInt(signed.size)
            val broken = signed.copyOf().also { it[index] = (it[index] + 1 + random.nextInt(255)).toByte() }
            // The last letter of the signature has bits that mean nothing; all else must be refused.
            files.open(PATH, broken)?.let { assertEquals(files.open(PATH, signed), it, "byte $index") }
        }
    }

    private companion object {
        const val PATH = "events/events.signed"
        const val TEXT = """{"title":"Gowes Ramadan – 5 ride"}"""
    }
}
