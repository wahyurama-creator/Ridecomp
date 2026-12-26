package com.ridecomp.ui.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

@OptIn(ExperimentalCoroutinesApi::class)
class MapMotionWatchTest {
    private val source = ListenerLists()
    private val calls = mutableListOf<String>()
    private val watch = object : MapMotionWatch {
        override val settleMs = SETTLE_MS

        override fun onShown(level: MapLabelLevel): MapMotionListener {
            calls += "shown $level"
            return object : MapMotionListener {
                override fun onMoveStarted() = Unit

                override fun onFrame(atNanos: Long) = Unit

                override fun onMoveEnded() {
                    calls += "ended"
                }

                override fun onHidden() {
                    calls += "hidden"
                }
            }
        }
    }

    @Test
    fun `a map that closes before it settled is never listened to`() = runTest {
        val job = launch { watch.follow(source, MapLabelLevel.FULL) }
        advanceTimeBy(SETTLE_MS)

        job.cancelAndJoin()

        assertEquals(0, source.added)
        assertEquals(emptyList(), calls)
    }

    @Test
    fun `a settled map is listened to, and all listeners go when it closes`() = runTest {
        val job = launch { watch.follow(source, MapLabelLevel.FULL) }
        advanceTimeBy(SETTLE_MS)
        runCurrent()
        assertEquals(3, source.listeners.size)
        assertEquals(listOf("shown FULL"), calls)

        job.cancelAndJoin()

        assertEquals(emptyList(), source.listeners)
        assertEquals(listOf("shown FULL", "ended", "hidden"), calls)
    }

    private companion object {
        const val SETTLE_MS = 3_000L
    }
}

private class ListenerLists : MapMotionSource {
    val listeners = mutableListOf<Any>()
    var added = 0

    private fun keep(listener: Any) {
        listeners += listener
        added++
    }

    override fun add(listener: MapLibreMap.OnCameraMoveStartedListener) = keep(listener)

    override fun add(listener: MapLibreMap.OnCameraIdleListener) = keep(listener)

    override fun add(listener: MapView.OnDidFinishRenderingFrameListener) = keep(listener)

    override fun remove(listener: MapLibreMap.OnCameraMoveStartedListener) {
        listeners -= listener
    }

    override fun remove(listener: MapLibreMap.OnCameraIdleListener) {
        listeners -= listener
    }

    override fun remove(listener: MapView.OnDidFinishRenderingFrameListener) {
        listeners -= listener
    }
}
