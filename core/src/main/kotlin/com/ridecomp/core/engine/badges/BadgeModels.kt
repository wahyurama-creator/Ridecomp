package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.events.EventText

/** A kind of badge; its [id]s are stored on users' phones and in their backups, so a prefix never changes. */
public enum class BadgeGroup(private val prefix: String) {
    LONGEST_RIDE("longest"),
    ASCENT("ascent"),
    RIDES("rides"),
    STREAK("streak"),

    /** One per month and tier, "month:2026-12:1": one, two or all three monthly challenges reached. */
    MONTH("month"),

    /** By the number of weekly missions done. */
    MISSION("mission"),
    MOMENT("moment"),

    /** By the id of the bike. */
    BIKE("bike"),
    SECRET("secret"),

    /** A city of the passport. */
    STAMP("stamp"),

    /** The whole way of the passport. */
    PASSPORT("passport"),

    /** The challenge of a seasonal event, by the id of the event. */
    EVENT("event"),

    /** A spot of a city, by the id of the spot, "spot:semarang.gombel". */
    SPOT("spot"),

    /** Every spot of a city, by the id of the city. */
    CITY("city"),
    ;

    public fun id(key: Any): String = "$prefix:$key"

    public companion object {
        /** The group and key of a stored badge [id]; null for a kind this version does not know. */
        public fun split(id: String): Pair<BadgeGroup, String>? =
            entries.firstOrNull { id.startsWith(it.id("")) }?.let { it to id.removePrefix(it.id("")) }
    }
}

/** When a ride was made; [key] is part of a stored badge id. */
public enum class MomentBadge(public val key: String) {
    DAWN("dawn"),
    NIGHT("night"),
    NEW_YEAR("new_year"),
    ONE_YEAR("one_year"),
}

/** Shown as "?" until the rider has it; [key] is part of a stored badge id. */
public enum class SecretBadge(public val key: String) {
    MARATHON("marathon"),
    THREE_RIDES("three_rides"),
    TWIN("twin"),
}

/** What the badge rules need from a saved ride; the start is where its GPS first knew the position. */
public data class BadgeRide(
    val id: Long,
    val startedAtMs: Long,
    val distanceM: Double,
    val ascentM: Double,
    val movingS: Long,
    val bikeId: Long?,
    val startLatDeg: Double?,
    val startLonDeg: Double?,
) {
    val isCounted: Boolean get() = isCountedRide(distanceM, movingS)
}

/** Long enough for the number of rides, the streak, the moments and the secrets. */
internal fun isCountedRide(distanceM: Double, movingS: Long): Boolean =
    distanceM >= BadgeConfig.MIN_RIDE_M || movingS >= BadgeConfig.MIN_RIDE_MOVING_S

/** A badge the rider has; [openedAtMs] is null until they have seen it. */
public data class EarnedBadge(
    val id: String,
    val earnedAtMs: Long,
    val rideId: Long?,
    val openedAtMs: Long?,
    /** Null when the ride is gone. */
    val rideName: String? = null,
    /** Of an event or a city, whose list may be gone from the phone. */
    val title: EventText? = null,
)
