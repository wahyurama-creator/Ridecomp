package com.ridecomp.core.usecase

import com.ridecomp.core.config.EventConfig
import com.ridecomp.core.engine.backup.toHex
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.EventImage
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.EventList
import com.ridecomp.core.engine.events.ShareEvent
import com.ridecomp.core.engine.events.forSharing
import com.ridecomp.core.engine.events.webpSize
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.repository.EventRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.EventFiles
import com.ridecomp.core.source.EventListReader
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideController
import com.ridecomp.core.source.SiteSource
import com.ridecomp.core.util.runCatchingCancellable
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The seasonal events on this phone (T39.5): the site's list as it came, and the images under their SHA-256. Single
 * instance, so two checks never overlap.
 */
public class EventBook(
    private val site: SiteSource,
    private val files: EventFiles,
    private val reader: EventListReader,
    private val settings: EventRepository,
    private val calendar: TrainingCalendar,
    private val logger: Logger,
) {
    private val mutex = Mutex()
    private val checks = MutableStateFlow(0)

    /** The downloaded events that have all their images, of any date; none while switched off. */
    public fun observe(): Flow<List<AppEvent>> = combine(settings.observeIsOn(), checks) { isOn, _ ->
        val names = files.names()
        stored().takeIf { isOn }?.events.orEmpty().filter { event -> event.images.values.all { it.sha256 in names } }
    }

    /** An image of a downloaded event. */
    public suspend fun picture(eventId: String, kind: EventImageKind): ByteArray? =
        stored()?.events?.find { it.id == eventId }?.images?.get(kind)?.let { files.read(it.sha256) }

    /**
     * Asks the site when it is time to and the events are on; what it cannot get now stays as it is on the phone.
     * False when it did not ask.
     */
    public suspend fun refresh(): Boolean = mutex.withLock {
        if (!settings.observeIsOn().first()) return false
        val now = calendar.nowMs()
        // Without a list, as after a restored backup, only the wait after a failure counts.
        val longestWait = if (EventConfig.LIST_FILE in files.names()) {
            EventConfig.CHECK_INTERVAL_MS
        } else {
            EventConfig.RETRY_MS
        }
        // A longer wait comes from a clock that was ahead.
        if ((settings.nextCheckMs() ?: 0) - now in 1..longestWait) return false
        val isDone = download()
        deleteOldImages()
        settings.setNextCheckMs(now + if (isDone) EventConfig.CHECK_INTERVAL_MS else EventConfig.RETRY_MS)
        checks.update { it + 1 }
        true
    }

    /** False when something did not come or could not be stored; a wrong file is no reason to ask sooner. */
    private suspend fun download(): Boolean {
        val path = EventConfig.LIST_PATH
        val list = site.read(path, EventConfig.MAX_LIST_BYTES) ?: return false
        val new = reader.read(list)
        // An older list, put back by someone else, would bring back what was corrected since.
        return new == null || new.serial < (stored()?.serial ?: 0) || store(list, new.events)
    }

    /** The images first, so that a changed event does not go away for a moment. */
    private suspend fun store(list: ByteArray, events: List<AppEvent>): Boolean {
        val names = files.names()
        val areImagesHere = events.filter { it.needsImages() }
            .flatMap { it.images.entries }
            .filter { (_, image) -> image.sha256 !in names }
            .map { (kind, image) -> downloadImage(kind, image) }
            .all { it }
        return files.write(EventConfig.LIST_FILE, list) && areImagesHere
    }

    private suspend fun downloadImage(kind: EventImageKind, image: EventImage): Boolean {
        val bytes = site.read(EventConfig.FOLDER + image.file, kind.maxBytes) ?: return false
        val sha256 = MessageDigest.getInstance(SHA_256).digest(bytes).toHex()
        val isRight = sha256 == image.sha256 && webpSize(bytes) == kind.widthPx to kind.heightPx
        if (!isRight) logger.warn(TAG) { "${image.file} is not the image of the list" }
        return !isRight || files.write(image.sha256, bytes)
    }

    private suspend fun deleteOldImages() {
        val kept = stored()?.events.orEmpty().filter { it.needsImages() }.flatMap { it.images.values }.map { it.sha256 }
        (files.names() - kept.toSet() - EventConfig.LIST_FILE).forEach { files.delete(it) }
    }

    private suspend fun stored(): EventList? = files.read(EventConfig.LIST_FILE)?.let(reader::read)

    private fun AppEvent.needsImages(): Boolean {
        val today = calendar.today()
        return today >= days.start.minusDays(EventConfig.DOWNLOAD_AHEAD_DAYS) &&
            today <= days.endInclusive.plusDays(EventConfig.KEEP_DAYS)
    }

    private companion object {
        const val TAG = "Events"
        const val SHA_256 = "SHA-256"
    }
}

/** Looks for events while the home screen is open (BAT-05), never during a ride. */
public class CheckEventsUseCase(
    private val book: EventBook,
    private val badges: BadgeBook,
    private val rides: RideController,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    public suspend operator fun invoke() {
        if (rides.liveRide.value.status != RideStatus.IDLE) return
        runCatchingCancellable { withContext(dispatchers.default) { if (book.refresh()) badges.updateEvents() } }
            .onFailure { logger.warn(TAG, it) { "Events not checked" } }
    }

    private companion object {
        const val TAG = "Events"
    }
}

private val ENDING_FIRST: Comparator<AppEvent> =
    compareBy({ it.days.endInclusive }, { it.days.start }, { it.id })

/** The events of today that can be shown, the one that ends first in front; none when switched off. */
public class ObserveEventsUseCase(
    private val book: EventBook,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    public operator fun invoke(): Flow<List<AppEvent>> = book.observe().map { events ->
        val today = calendar.today()
        events.filter { today in it.days }.sortedWith(ENDING_FIRST)
    }.flowOn(dispatchers.default)
}

/**
 * The events a ride started in, for its share cards, the one that ends first in front; as long as their images are
 * kept. Which those are is looked up once: the page may still be open when they go.
 */
public class ObserveShareEventsUseCase(
    private val activities: ActivityRepository,
    private val book: EventBook,
    private val badges: BadgeRepository,
    private val calendar: TrainingCalendar,
    private val dispatchers: DispatcherProvider,
) {
    public operator fun invoke(activityId: Long): Flow<List<ShareEvent>> = flow {
        val date = activities.get(activityId)?.let { calendar.dateOf(it.startedAtMs) }
        val today = calendar.today()
        val events = book.observe().first()
            .filter { date != null && date in it.days && today <= it.days.endInclusive.plusDays(EventConfig.KEEP_DAYS) }
            .sortedWith(ENDING_FIRST)
        val shared = combine(badges.observeRides(), badges.observeEarned()) { rides, earned ->
            val earnedAtMs = earned.associate { it.id to it.earnedAtMs }
            events.map { it.forSharing(rides, earnedAtMs[BadgeGroup.EVENT.id(it.id)], today, calendar::dateOf) }
        }
        emitAll(if (events.isEmpty()) flowOf(emptyList()) else shared)
    }.distinctUntilChanged().flowOn(dispatchers.default)
}

/** An image of an event, null when it is not there; that of a badge the rider has outlives the event. */
public class GetEventPictureUseCase(private val badges: BadgeRepository, private val events: EventBook) {
    public suspend operator fun invoke(eventId: String, kind: EventImageKind): ByteArray? =
        badges.picture(BadgeGroup.EVENT.id(eventId)).takeIf { kind == EventImageKind.BADGE }
            ?: events.picture(eventId, kind)
}

public class ObserveEventsOnUseCase(private val settings: EventRepository) {
    public operator fun invoke(): Flow<Boolean> = settings.observeIsOn()
}

/** Off: no events are shown, and the site is not asked any more. */
public class SetEventsOnUseCase(private val settings: EventRepository) {
    public suspend operator fun invoke(isOn: Boolean) {
        settings.setOn(isOn)
    }
}
