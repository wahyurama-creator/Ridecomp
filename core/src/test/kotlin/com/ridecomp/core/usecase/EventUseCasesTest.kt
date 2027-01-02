package com.ridecomp.core.usecase

import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.EventImage
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.EventList
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEventRepository
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeSiteFiles
import com.ridecomp.core.testing.FakeSiteSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.testing.sha256Of
import com.ridecomp.core.testing.testEvent
import com.ridecomp.core.testing.testImage
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class EventUseCasesTest {
    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatcherProvider(dispatcher)
    private val zone = ZoneId.of("Asia/Jakarta")
    private val clock = FakeClock(at("2027-02-08T09:00"))
    private val calendar = TrainingCalendar(clock) { zone }
    private val site = FakeSiteSource()
    private val files = FakeSiteFiles()
    private val settings = FakeEventRepository()
    private val rides = FakeRideController()
    private val logger = RecordingLogger()

    /** The list on the site is a serial and the ids of [published]; one with "?" cannot be read. */
    private val published = mutableMapOf<String, AppEvent>()
    private var serial = 0
    private val book = newBook()
    private val check = CheckEventsUseCase(
        book,
        BadgeBook(FakeBadgeRepository(), book, FakeCities(calendar).book, calendar, dispatchers),
        rides,
        dispatchers,
        logger,
    )
    private val observe = ObserveEventsUseCase(book, calendar, dispatchers)

    private val ramadan = testEvent("ramadan-2027", "2027-02-08", "2027-03-09")
    private val nataru = testEvent("nataru-2026", "2026-12-20", "2027-01-01")

    @BeforeTest
    fun setUp() = publish(ramadan)

    @Test
    fun `an event shows from midnight of its first day until midnight after its last`() = runTest(dispatcher) {
        setNow("2027-02-07T23:59")
        check()
        assertEquals(emptyList(), running())

        setNow("2027-02-08T00:00")
        assertEquals(listOf("ramadan-2027"), running())
        setNow("2027-03-09T23:59")
        assertEquals(listOf("ramadan-2027"), running())
        setNow("2027-03-10T00:00")
        assertEquals(emptyList(), running())
    }

    @Test
    fun `an event over New Year keeps its days`() = runTest(dispatcher) {
        publish(nataru)
        setNow("2026-12-31T23:59")
        check()
        assertEquals(listOf("nataru-2026"), running())

        setNow("2027-01-01T12:00")
        assertEquals(listOf("nataru-2026"), running())
        setNow("2027-01-02T00:00")
        assertEquals(emptyList(), running())
    }

    @Test
    fun `a ride counts by the day it started`() {
        assertTrue(calendar.dateOf(at("2027-03-09T23:50")) in ramadan.days)
        assertTrue(calendar.dateOf(at("2027-03-10T00:10")) !in ramadan.days)
        assertTrue(calendar.dateOf(at("2027-02-07T23:59")) !in ramadan.days)
    }

    @Test
    fun `the site is asked once a day, and the images only once`() = runTest(dispatcher) {
        check()
        assertEquals(1 + EventImageKind.entries.size, site.asked.size)

        setNow("2027-02-09T08:59")
        check()
        assertEquals(1 + EventImageKind.entries.size, site.asked.size)

        setNow("2027-02-09T09:00")
        check()
        assertEquals(LIST, site.asked.last())
        assertEquals(2 + EventImageKind.entries.size, site.asked.size)
    }

    @Test
    fun `without network the event goes on, ends, and the site is asked again after an hour`() = runTest(dispatcher) {
        check()
        site.content.clear()
        site.asked.clear()

        setNow("2027-02-10T09:00")
        check()
        setNow("2027-02-10T09:59")
        check()
        assertEquals(1, site.asked.size)
        assertEquals(listOf("ramadan-2027"), running())

        setNow("2027-02-10T10:00")
        check()
        assertEquals(2, site.asked.size)
        setNow("2027-03-10T00:00")
        assertEquals(emptyList(), running())
    }

    @Test
    fun `nothing is asked while the events are off or a ride runs`() = runTest(dispatcher) {
        settings.isOn.value = false
        check()
        assertEquals(emptyList(), site.asked)

        settings.isOn.value = true
        rides.live.value = LiveRide(status = RideStatus.PAUSED)
        check()
        assertEquals(emptyList(), site.asked)

        rides.live.value = LiveRide()
        check()
        assertEquals(listOf("ramadan-2027"), running())
        settings.isOn.value = false
        assertEquals(emptyList(), running())
    }

    @Test
    fun `images come two weeks ahead and go a week after the event`() = runTest(dispatcher) {
        setNow("2027-01-24T12:00")
        check()
        assertEquals(setOf("events.signed"), files.content.keys)

        setNow("2027-01-25T12:00")
        check()
        assertEquals(1 + EventImageKind.entries.size, files.content.size)

        setNow("2027-03-16T12:00")
        check()
        assertEquals(1 + EventImageKind.entries.size, files.content.size)

        setNow("2027-03-17T12:00")
        check()
        assertEquals(setOf("events.signed"), files.content.keys)
    }

    @Test
    fun `an image that is not the promised one hides only its event, and is not fetched again that day`() =
        runTest(dispatcher) {
            val lebaran = testEvent("lebaran-2027", "2027-02-08", "2027-02-16")
            publish(ramadan, lebaran)
            site.content["events/ramadan-2027-badge.webp"] = testImage("other", EventImageKind.BADGE)
            check()
            assertEquals(listOf("lebaran-2027"), running())

            site.asked.clear()
            setNow("2027-02-08T12:00")
            check()
            assertEquals(emptyList(), site.asked)
        }

    @Test
    fun `an image of the wrong size is refused even with the right hash`() = runTest(dispatcher) {
        val tooShort = testImage("short", EventImageKind.SQUARE)
        val story = EventImage("story.webp", sha256Of(tooShort))
        publish(ramadan.copy(images = ramadan.images + (EventImageKind.STORY to story)))
        site.content["events/story.webp"] = tooShort

        check()

        assertEquals(emptyList(), running())
    }

    @Test
    fun `an image that did not come is tried again after an hour`() = runTest(dispatcher) {
        val badge = site.content.remove("events/ramadan-2027-badge.webp")
        check()
        assertEquals(emptyList(), running())

        site.content["events/ramadan-2027-badge.webp"] = checkNotNull(badge)
        site.asked.clear()
        setNow("2027-02-08T10:00")
        check()
        assertEquals(listOf(LIST, "events/ramadan-2027-badge.webp"), site.asked)
        assertEquals(listOf("ramadan-2027"), running())
    }

    @Test
    fun `an event taken off the site is gone after the next check`() = runTest(dispatcher) {
        check()
        publish()
        setNow("2027-02-09T09:00")

        check()

        assertEquals(emptyList(), running())
        assertEquals(setOf("events.signed"), files.content.keys)
    }

    @Test
    fun `a list that cannot be read changes nothing until the next day`() = runTest(dispatcher) {
        check()
        publishList("?")
        setNow("2027-02-09T09:00")
        check()
        assertEquals(listOf("ramadan-2027"), running())

        site.asked.clear()
        setNow("2027-02-09T12:00")
        check()
        assertEquals(emptyList(), site.asked)
    }

    @Test
    fun `an older list put back on the site is refused`() = runTest(dispatcher) {
        val old = checkNotNull(site.content[LIST])
        publish()
        check()
        publish(ramadan)
        site.content[LIST] = old
        setNow("2027-02-09T09:00")
        check()
        assertEquals(emptyList(), running())

        site.asked.clear()
        setNow("2027-02-09T12:00")
        check()
        assertEquals(emptyList(), site.asked)
    }

    @Test
    fun `of two events the one that ends first comes first`() = runTest(dispatcher) {
        publish(ramadan, testEvent("lebaran-2027", "2027-02-07", "2027-02-16"))
        check()

        assertEquals(listOf("lebaran-2027", "ramadan-2027"), running())
    }

    @Test
    fun `without the files, as after a restored backup, the day is not waited for`() = runTest(dispatcher) {
        settings.nextCheckMs = at("2027-02-09T08:00")

        check()

        assertEquals(listOf("ramadan-2027"), running())
    }

    @Test
    fun `a clock that was ahead does not stop the checks`() = runTest(dispatcher) {
        check()
        settings.nextCheckMs = at("2031-01-01T00:00")
        site.asked.clear()

        check()

        assertEquals(1, site.asked.size)
    }

    @Test
    fun `a full phone shows nothing and is asked again after an hour`() = runTest(dispatcher) {
        files.isFull = true
        check()
        assertEquals(emptyList(), running())

        files.isFull = false
        setNow("2027-02-08T10:00")
        check()
        assertEquals(listOf("ramadan-2027"), running())
    }

    @Test
    fun `the events come back after a restart and follow a check`() = runTest(dispatcher) {
        check()
        val restarted = newBook()
        assertEquals(listOf(ramadan), restarted.observe().first())

        val seen = mutableListOf<List<AppEvent>>()
        val job = launch { restarted.observe().toList(seen) }
        runCurrent()
        publish()
        setNow("2027-02-09T09:00")
        restarted.refresh()
        runCurrent()
        job.cancel()
        assertEquals(listOf(listOf(ramadan), emptyList()), seen)
    }

    private fun newBook() = EventBook(site, files, ::read, settings, calendar, logger)

    private fun read(file: ByteArray): EventList? {
        val (serial, ids) = file.decodeToString().split(' ')
        return if (ids == "?") null else EventList(serial.toLong(), ids.split(',').mapNotNull(published::get))
    }

    private fun publish(vararg events: AppEvent) {
        site.content.clear()
        published.clear()
        events.forEach { event ->
            published[event.id] = event
            event.images.forEach { (kind, image) -> site.content["events/${image.file}"] = testImage(event.id, kind) }
        }
        publishList(events.joinToString(",") { it.id })
    }

    private fun publishList(ids: String) {
        serial++
        site.content[LIST] = "$serial $ids".toByteArray()
    }

    private suspend fun running() = observe().first().map { it.id }

    private fun at(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()

    private fun setNow(time: String) = clock.setWallClock(at(time))

    private companion object {
        const val LIST = "events/events.signed"
    }
}
