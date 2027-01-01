package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.config.Units.METERS_PER_KM
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

public enum class BadgeTier { BRONZE, SILVER, GOLD }

/** A place in the collection: a badge the rider has, or one still to get. */
public data class BadgeSlot(val group: BadgeGroup, val key: String, val earned: EarnedBadge? = null) {
    public val isEarned: Boolean get() = earned != null

    /** What [BadgeShelf.value] must reach; null where there is nothing to count. */
    public val target: Int?
        get() = when (group) {
            BadgeGroup.LONGEST_RIDE, BadgeGroup.ASCENT, BadgeGroup.RIDES, BadgeGroup.STREAK -> key.toIntOrNull()
            BadgeGroup.BIKE -> BadgeConfig.BIKE_KM
            BadgeGroup.MONTH, BadgeGroup.MOMENT, BadgeGroup.SECRET, BadgeGroup.STAMP, BadgeGroup.PASSPORT -> null
        }

    /** Null for a badge with colours of its own, and for a month without a challenge reached. */
    public val tier: BadgeTier?
        get() = when (group) {
            BadgeGroup.LONGEST_RIDE -> tierFrom(BadgeConfig.LONGEST_RIDE_TIERS)
            BadgeGroup.ASCENT -> tierFrom(BadgeConfig.TOTAL_ASCENT_TIERS)
            BadgeGroup.RIDES -> tierFrom(BadgeConfig.RIDE_COUNT_TIERS)
            BadgeGroup.STREAK -> tierFrom(BadgeConfig.STREAK_TIERS)
            BadgeGroup.MONTH -> BadgeTier.entries.getOrNull(challenges - 1)
            BadgeGroup.PASSPORT -> BadgeTier.GOLD
            BadgeGroup.MOMENT, BadgeGroup.BIKE, BadgeGroup.SECRET, BadgeGroup.STAMP -> null
        }

    /** The month of a monthly badge. */
    public val month: YearMonth?
        get() = if (group == BadgeGroup.MONTH) YearMonth.parse(key.substringBefore(MONTH_SEPARATOR)) else null

    /** Of that month, reached: 0 to 3. */
    public val challenges: Int
        get() = if (group == BadgeGroup.MONTH) key.substringAfter(MONTH_SEPARATOR).toInt() else 0

    private fun tierFrom(starts: Pair<Int, Int>): BadgeTier = when {
        (target ?: 0) >= starts.second -> BadgeTier.GOLD
        (target ?: 0) >= starts.first -> BadgeTier.SILVER
        else -> BadgeTier.BRONZE
    }

    internal companion object {
        const val MONTH_SEPARATOR = ':'

        private val MONTH_KEY = Regex("""\d{4}-(0[1-9]|1[0-2])$MONTH_SEPARATOR[1-3]""")

        /** Null for a kind this version does not know, and for a month that is none: a restored file may hold any. */
        fun of(badge: EarnedBadge): BadgeSlot? = BadgeGroup.split(badge.id)
            ?.takeUnless { (group, key) -> group == BadgeGroup.MONTH && !MONTH_KEY.matches(key) }
            ?.let { (group, key) -> BadgeSlot(group, key, badge) }
    }
}

/** A month is one badge to the rider, with the most it reached. */
internal fun List<BadgeSlot>.withMonthsOnce(): List<BadgeSlot> {
    val months = filter { it.group == BadgeGroup.MONTH }.groupBy { it.month }
        .values.map { tiers -> tiers.maxBy { it.challenges } }.toSet()
    return filter { it.group != BadgeGroup.MONTH || it in months }
}

/** The badges of one kind. */
public data class BadgeShelf(
    val group: BadgeGroup,
    val slots: List<BadgeSlot>,
    /**
     * How far the rider is towards [next]: km, metres of climbing, rides, weeks, or the challenges reached this
     * month. Null where there is nothing to count.
     */
    val value: Double? = null,
) {
    val next: BadgeSlot? get() = slots.firstOrNull { !it.isEarned }
}

/** The weekly streak with what its page shows around it. */
public data class StreakOverview(
    val streak: WeekStreak,
    val today: LocalDate,
    /** Of the running week. */
    val rideDays: Set<DayOfWeek>,
    val recentWeeks: List<MarkedWeek>,
    /** Weeks of the next streak badge; null when the rider has them all. */
    val nextTarget: Int?,
)

/** The whole collection. */
public data class BadgeOverview(
    /** Newest first. A month is one badge, with the most it reached; passport stamps are in [stamps]. */
    val earned: List<BadgeSlot>,
    val shelves: List<BadgeShelf>,
    /** Ids of the cities. */
    val stamps: Set<String>,
    val passport: PassportProgress,
    val streak: StreakOverview,
    /** By the key of a bike badge; blank for the bike without a name, missing for a deleted one. */
    val bikeNames: Map<String, String>,
) {
    public companion object {
        /** [bikes]: the names of the rider's bikes by id. */
        public fun of(
            rides: List<BadgeRide>,
            earned: List<EarnedBadge>,
            bikes: Map<Long, String>,
            today: LocalDate,
            dateOf: (Long) -> LocalDate,
        ): BadgeOverview = Collection(rides, earned, bikes, today, dateOf).overview()
    }
}

private class Collection(
    private val rides: List<BadgeRide>,
    earned: List<EarnedBadge>,
    private val bikes: Map<Long, String>,
    private val today: LocalDate,
    private val dateOf: (Long) -> LocalDate,
) {
    private val counted = rides.filter { it.isCounted }
    private val rideDates = counted.map { dateOf(it.startedAtMs) }
    private val streak = WeekStreak.of(rideDates, today)

    private val owned: Map<BadgeGroup, List<BadgeSlot>> = earned
        .mapNotNull(BadgeSlot::of)
        .withMonthsOnce()
        .groupBy { it.group }

    /** Oldest first. */
    private val months: List<BadgeSlot> = owned[BadgeGroup.MONTH].orEmpty().sortedBy { it.key }

    fun overview(): BadgeOverview = BadgeOverview(
        earned = (owned - BadgeGroup.STAMP).values.flatten().sortedByDescending { it.earned?.earnedAtMs },
        shelves = listOfNotNull(
            shelf(BadgeGroup.LONGEST_RIDE, BadgeConfig.LONGEST_RIDE_KM, longestKm()),
            shelf(BadgeGroup.ASCENT, BadgeConfig.TOTAL_ASCENT_M, rides.sumOf { it.ascentM }),
            shelf(BadgeGroup.RIDES, BadgeConfig.RIDE_COUNT, counted.size.toDouble()),
            shelf(BadgeGroup.STREAK, BadgeConfig.STREAK_WEEKS, streak.weeks.toDouble()),
            monthShelf(),
            shelf(BadgeGroup.MOMENT, MomentBadge.entries.map { it.key }, value = null),
            bikeShelf(),
            shelf(BadgeGroup.SECRET, SecretBadge.entries.map { it.key }, value = null),
        ),
        stamps = owned[BadgeGroup.STAMP].orEmpty().map { it.key }.toSet(),
        passport = PassportRoute.progress(rides.sumOf { it.distanceM }),
        streak = StreakOverview(
            streak = streak,
            today = today,
            rideDays = rideDates.filter { mondayOf(it) == mondayOf(today) }.map { it.dayOfWeek }.toSet(),
            recentWeeks = markedWeeks(rideDates, today, BadgeConfig.RECENT_WEEKS),
            nextTarget = BadgeConfig.STREAK_WEEKS.firstOrNull { it > streak.weeks && !isOwned(BadgeGroup.STREAK, it) },
        ),
        bikeNames = bikes.mapKeys { it.key.toString() },
    )

    private fun isOwned(group: BadgeGroup, key: Any): Boolean = owned[group].orEmpty().any { it.key == key.toString() }

    private fun shelf(group: BadgeGroup, keys: List<Any>, value: Double?): BadgeShelf = BadgeShelf(
        group,
        keys.map { key ->
            owned[group].orEmpty().firstOrNull { it.key == key.toString() } ?: BadgeSlot(group, key.toString())
        },
        value,
    )

    private fun longestKm(): Double = (rides.maxOfOrNull { it.hundredthsKm } ?: 0).toDouble() / HUNDREDTHS_PER_KM

    /** Every month with a badge, and the running one. */
    private fun monthShelf(): BadgeShelf {
        val month = YearMonth.from(today)
        val running = months.filter { it.month == month }.ifEmpty {
            listOf(BadgeSlot(BadgeGroup.MONTH, "$month${BadgeSlot.MONTH_SEPARATOR}0"))
        }
        val reached = challengesReached(
            rides.filter { YearMonth.from(dateOf(it.startedAtMs)) == month }.sortedBy { it.startedAtMs },
        )
        return BadgeShelf(BadgeGroup.MONTH, months.filter { it.month != month } + running, reached.size.toDouble())
    }

    /** The bikes with a badge and the one nearest to it; null when there is neither. */
    private fun bikeShelf(): BadgeShelf? {
        val km = rides.groupBy { it.bikeId }.mapValues { (_, rides) -> rides.sumOf { it.distanceM } / METERS_PER_KM }
        val nearest = bikes.keys.filterNot { isOwned(BadgeGroup.BIKE, it) }.maxByOrNull { km[it] ?: 0.0 }
        val slots = owned[BadgeGroup.BIKE].orEmpty() +
            listOfNotNull(nearest?.let { BadgeSlot(BadgeGroup.BIKE, it.toString()) })
        return BadgeShelf(BadgeGroup.BIKE, slots, nearest?.let { km[it] ?: 0.0 }).takeIf { slots.isNotEmpty() }
    }
}
