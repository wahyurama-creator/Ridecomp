package com.ridecomp.core.testing

import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.EventImage
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.engine.events.EventStyle
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.events.EventTexts
import com.ridecomp.core.repository.EventRepository
import com.ridecomp.core.source.EventFiles
import com.ridecomp.core.source.SiteSource
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [EventRepository]. */
public class FakeEventRepository : EventRepository {
    public val isOn: MutableStateFlow<Boolean> = MutableStateFlow(true)
    public var nextCheckMs: Long? = null

    override fun observeIsOn(): Flow<Boolean> = isOn

    override suspend fun setOn(isOn: Boolean) {
        this.isOn.value = isOn
    }

    override suspend fun nextCheckMs(): Long? = nextCheckMs

    override suspend fun setNextCheckMs(atMs: Long) {
        nextCheckMs = atMs
    }
}

/** In-memory [EventFiles]; [isFull] refuses every write. */
public class FakeEventFiles : EventFiles {
    public val content: MutableMap<String, ByteArray> = linkedMapOf()
    public var isFull: Boolean = false

    override suspend fun names(): Set<String> = content.keys.toSet()

    override suspend fun read(name: String): ByteArray? = content[name]

    override suspend fun write(name: String, bytes: ByteArray): Boolean {
        if (!isFull) content[name] = bytes
        return !isFull
    }

    override suspend fun delete(name: String) {
        content.remove(name)
    }
}

/** A [SiteSource] with the files of [content]; a missing one cannot be read. */
public class FakeSiteSource : SiteSource {
    public val content: MutableMap<String, ByteArray> = linkedMapOf()

    /** Every path asked for, in order. */
    public val asked: MutableList<String> = mutableListOf()

    override suspend fun read(path: String, maxBytes: Int): ByteArray? {
        asked += path
        return content[path]?.takeIf { it.size <= maxBytes }
    }
}

/** An event with images of the right size that hold nothing. */
public fun testEvent(
    id: String,
    start: String,
    end: String,
    challenge: EventChallenge = EventChallenge(ChallengeKind.RIDES, target = 5),
): AppEvent = AppEvent(
    id = id,
    days = LocalDate.parse(start)..LocalDate.parse(end),
    texts = EventTexts(
        name = EventText("Ramadan", "Ramadan"),
        title = EventText("Ramadan 1448 H", "Ramadan 1448 H"),
        description = EventText("Selesaikan 5 ride selama Ramadan.", "Finish 5 rides during Ramadan."),
        cardTitle = EventText("Gowes Ramadan", "Ramadan ride"),
        cardSubtitle = null,
        badge = EventText("5 ride Ramadan", "5 Ramadan rides"),
    ),
    style = EventStyle(titleColor = -1, accentColor = -1, mutedColor = -1, hashtag = "#RideCompRamadan"),
    challenge = challenge,
    images = EventImageKind.entries.associateWith { kind ->
        EventImage("$id-${kind.name.lowercase()}.webp", sha256Of(testImage(id, kind)))
    },
)

/** The start of a lossless WebP of the size [kind] needs; [id] makes it different from that of other events. */
public fun testImage(id: String, kind: EventImageKind): ByteArray {
    val size = (kind.widthPx - 1) or ((kind.heightPx - 1) shl WEBP_SIZE_BITS)
    return "RIFF0000WEBPVP8L0000/".toByteArray() +
        ByteArray(Int.SIZE_BYTES) { (size shr (it * Byte.SIZE_BITS)).toByte() } +
        id.toByteArray()
}

public fun sha256Of(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

private const val WEBP_SIZE_BITS = 14
