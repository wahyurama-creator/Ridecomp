package com.ridecomp.platform.map

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.core.engine.map.PmTilesHeader
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidPlacePackStoreTest {
    private val filesDir: File = Files.createTempDirectory("files").toFile()
    private val stored = File(filesDir, "places")
    private val logger = RecordingLogger()
    private val store = AndroidPlacePackStore(
        { filesDir },
        { Long.MAX_VALUE },
        TestDispatcherProvider(UnconfinedTestDispatcher()),
        logger,
    )

    @AfterTest
    fun tearDown() {
        filesDir.deleteRecursively()
    }

    @Test
    fun `a complete file is moved into files places with its box`() = runTest {
        val download = store.downloadFile(BALI).apply { writeBytes(header()) }

        assertTrue(store.adopt(download, BALI))

        val file = File(stored, "$BALI.pmtiles")
        val expected = PlacePack(BALI, file.length(), MapBounds(114.0, -9.0, 116.0, -8.0), file.path)
        assertEquals(listOf(expected), store.observeAll().first())
        assertFalse(download.exists())

        store.delete(BALI)
        assertTrue(store.observeAll().first().isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `a broken download is refused and the file that was there stays`() = runTest {
        store.adopt(store.downloadFile(BALI).apply { writeBytes(header()) }, BALI)

        val cut = store.downloadFile(BALI).apply { writeBytes(header().copyOf(PmTilesHeader.SIZE_BYTES - 1)) }
        assertFalse(store.adopt(cut, BALI))
        assertFalse(store.adopt(File(stored, "gone.download"), BALI))

        assertEquals(listOf(BALI), store.observeAll().first().map { it.name })
    }

    @Test
    fun `a stored file that got damaged is not listed but can be deleted`() = runTest {
        stored.mkdirs()
        File(stored, "$BALI.pmtiles").writeBytes(header())
        val damaged = File(stored, "places-papua.pmtiles").apply { writeText("damaged") }

        assertEquals(listOf(BALI), store.observeAll().first().map { it.name })
        val warning = logger.entries.single()
        assertEquals(RecordingLogger.Level.WARN, warning.level)
        // Neither the path nor the province.
        assertFalse(warning.message.contains(stored.path) || warning.message.contains("papua"))

        store.delete("places-papua")
        assertFalse(damaged.exists())
    }

    @Test
    fun `files no longer in the index are deleted, but not when the index is empty`() = runTest {
        stored.mkdirs()
        val names = listOf("$BALI.pmtiles", "places-papua.download", "places-old.pmtiles", "places-old.download")
        names.forEach { File(stored, it).writeBytes(header()) }

        store.cleanTemporary(emptySet())
        assertEquals(names.toSet(), stored.list().orEmpty().toSet())

        store.cleanTemporary(setOf(BALI, "places-papua"))
        assertEquals(setOf("$BALI.pmtiles", "places-papua.download"), stored.list().orEmpty().toSet())
    }

    private fun header(): ByteArray = ByteBuffer.allocate(PmTilesHeader.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        .put("PMTiles".toByteArray(Charsets.US_ASCII))
        .put(3)
        .put(TILE_TYPE_OFFSET, 1)
        .put(MAX_ZOOM_OFFSET, 14)
        .putInt(BOUNDS_OFFSET, 114 * E7)
        .putInt(BOUNDS_OFFSET + 4, -9 * E7)
        .putInt(BOUNDS_OFFSET + 8, 116 * E7)
        .putInt(BOUNDS_OFFSET + 12, -8 * E7)
        .array()

    private companion object {
        const val BALI = "places-bali"
        const val TILE_TYPE_OFFSET = 99
        const val MAX_ZOOM_OFFSET = 101
        const val BOUNDS_OFFSET = 102
        const val E7 = 10_000_000
    }
}
