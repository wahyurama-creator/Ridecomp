package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.BadgeConfig

/** A kind of badge; its [id]s are stored on users' phones and in their backups, so a prefix never changes. */
public enum class BadgeGroup(private val prefix: String) {
    LONGEST_RIDE("longest"),
    ASCENT("ascent"),
    RIDES("rides"),
    STREAK("streak"),

    /** One per month and tier, "month:2026-12:1": one, two or all three monthly challenges reached. */
    MONTH("month"),
    MOMENT("moment"),

    /** By the id of the bike. */
    BIKE("bike"),
    SECRET("secret"),

    /** A city of the passport. */
    STAMP("stamp"),

    /** The whole way of the passport. */
    PASSPORT("passport"),
    ;

    public fun id(key: Any): String = "$prefix:$key"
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
    /** Long enough for the number of rides, the streak, the moments and the secrets. */
    val isCounted: Boolean
        get() = distanceM >= BadgeConfig.MIN_RIDE_M || movingS >= BadgeConfig.MIN_RIDE_MOVING_S
}

/** A badge the rider has; [openedAtMs] is null until they have seen it. */
public data class EarnedBadge(val id: String, val earnedAtMs: Long, val rideId: Long?, val openedAtMs: Long?)
