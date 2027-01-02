package com.ridecomp.platform.site

import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidSiteFilesTest {
    private val parent = createTempDirectory().toFile()
    private val dispatcher = StandardTestDispatcher()
    private val files = AndroidSiteFiles({ parent }, "events", TestDispatcherProvider(dispatcher), RecordingLogger())

    @AfterTest
    fun tearDown() {
        parent.deleteRecursively()
    }

    @Test
    fun `a file is replaced, listed and deleted`() = runTest(dispatcher) {
        assertEquals(emptySet(), files.names())
        assertNull(files.read("a"))

        assertTrue(files.write("a", byteArrayOf(1, 2, 3)))
        assertTrue(files.write("a", byteArrayOf(4)))

        assertContentEquals(byteArrayOf(4), files.read("a"))
        assertEquals(setOf("a"), files.names())
        files.delete("a")
        assertEquals(emptySet(), files.names())
    }

    @Test
    fun `a file that cannot be written leaves the old one`() = runTest(dispatcher) {
        files.write("a", byteArrayOf(1))
        // A folder in the way of the new file fails like a full phone.
        File(parent, "events/a.new").mkdirs()

        assertFalse(files.write("a", byteArrayOf(2)))

        assertContentEquals(byteArrayOf(1), files.read("a"))
    }
}
