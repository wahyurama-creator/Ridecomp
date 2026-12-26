package com.ridecomp.ui.map

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest

/** The names of a map are optional (T27.7): whatever happens to them, the map opens. */
class ReadLabelsTest {
    @Test
    fun `names are passed on`() = runTest {
        val labels = MapLabelSources(MapLabelLevel.LIGHT, persistentListOf())

        assertSame(labels, readLabelsOrNull { labels })
    }

    @Test
    fun `a map without a reader has no names`() = runTest {
        assertNull(readLabelsOrNull(null))
    }

    @Test
    fun `a reader that fails costs only the names`() = runTest {
        assertNull(readLabelsOrNull { throw IOException("broken file") })
        assertNull(readLabelsOrNull { error("broken setting") })
    }

    @Test
    fun `a closed map still stops the reader`() = runTest {
        assertFailsWith<CancellationException> { readLabelsOrNull { throw CancellationException("closed") } }
    }
}
