package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.config.Units.METERS_PER_KM
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.CityPlace
import com.ridecomp.core.engine.cities.CityShelf
import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.EventProgress
import com.ridecomp.core.engine.events.progress
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil

public enum class BadgeTier { BRONZE, SILVER, GOLD }

/** A place in the collection: a badge the rider has, or one still to get. */
public data class BadgeSlot(
    val group: BadgeGroup,
    val key: String,
    val earned: EarnedBadge? = null,
    /** Of an event that goes on and whose badge the rider does not have yet. */
    val event: EventProgress? = null,
    /** Of a city, while the list on the phone has it; the badge itself stays without. */
    val place: CityPlace? = null,
) {
    public val isEarned: Boolean get() = earned != null

    /** The rider has it but has not seen it yet. */
    public val isUnopened: Boolean get() = earned != null && earned.openedAtMs == null

    /** The stored ids that are seen with this badge: a month stands for the levels below it too. */
    public val ids: Set<String>
        get() = when (group) {
            BadgeGroup.MONTH -> (1..challenges).map { group.id("$month$MONTH_SEPARATOR$it") }.toSet()
            BadgeGroup.LONGEST_RIDE, BadgeGroup.ASCENT, BadgeGroup.RIDES, BadgeGroup.STREAK, BadgeGroup.MISSION,
            BadgeGroup.MOMENT, BadgeGroup.BIKE, BadgeGroup.SECRET, BadgeGroup.STAMP, BadgeGroup.PASSPORT,
            BadgeGroup.EVENT, BadgeGroup.SPOT, BadgeGroup.CITY,
            -> setOf(group.id(key))
        }

    /** What [BadgeShelf.value] must reach; null where there is nothing to count. */
    public val target: Int?
        get() = when (group) {
            BadgeGroup.LONGEST_RIDE, BadgeGroup.ASCENT, BadgeGroup.RIDES, BadgeGroup.STREAK, BadgeGroup.MISSION,
            -> key.toIntOrNull()
            BadgeGroup.BIKE -> BadgeConfig.BIKE_KM
            BadgeGroup.EVENT -> event?.event?.challenge?.target
            BadgeGroup.MONTH, BadgeGroup.MOMENT, BadgeGroup.SECRET, BadgeGroup.STAMP, BadgeGroup.PASSPORT,
            BadgeGroup.SPOT, BadgeGroup.CITY,
            -> null
        }

    /** Null for a badge with colours of its own, and for a month without a challenge reached. */
    public val tier: BadgeTier?
        get() = when (group) {
            BadgeGroup.LONGEST_RIDE -> tierFrom(BadgeConfig.LONGEST_RIDE_TIERS)
            BadgeGroup.ASCENT -> tierFrom(BadgeConfig.TOTAL_ASCENT_TIERS)
            BadgeGroup.RIDES -> tierFrom(BadgeConfig.RIDE_COUNT_TIERS)
            BadgeGroup.STREAK -> tierFrom(BadgeConfig.STREAK_TIERS)
            BadgeGroup.MISSION -> tierFrom(BadgeConfig.MISSION_TIERS)
            BadgeGroup.MONTH -> BadgeTier.entries.getOrNull(challenges - 1)
            BadgeGroup.PASSPORT, BadgeGroup.CITY -> BadgeTier.GOLD
            BadgeGroup.MOMENT, BadgeGroup.BIKE, BadgeGroup.SECRET, BadgeGroup.STAMP, BadgeGroup.EVENT,
            BadgeGroup.SPOT,
            -> null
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

        /** What the site names; the list with the name may be gone from the phone. */
        private val NAMED = setOf(BadgeGroup.EVENT, BadgeGroup.SPOT, BadgeGroup.CITY)

        private val MONTH_KEY = Regex("""\d{4}-(0[1-9]|1[0-2])$MONTH_SEPARATOR[1-3]""")

        /**
         * Null for a kind this version does not know, for a month that is none and for an event or a city without a
         * name: a restored file may hold any.
         */
        fun of(badge: EarnedBadge): BadgeSlot? = BadgeGroup.split(badge.id)
            ?.takeUnless { (group, key) -> group == BadgeGroup.MONTH && !MONTH_KEY.matches(key) }
            ?.takeUnless { (group, _) -> group in NAMED && badge.title == null }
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
     * How far the rider is towards [next]: km, metres of climbing, rides, weeks, missions, or the challenges
     * reached this month. Null where there is nothing to count.
     */
    val value: Double? = null,
) {
    val next: BadgeSlot? get() = slots.firstOrNull { !it.isEarned }

    /** How far the rider is towards [slot]: each event has its own count. */
    public fun valueFor(slot: BadgeSlot): Double? = slot.event?.value ?: value
}

/** A badge or stamp still to get: [share] of it is done, and [toGo] is left in its own unit, at least 1. */
public data class NextBadge(val slot: BadgeSlot, val share: Double, val toGo: Int)

/** The weekly streak with what its page shows around it. */
public data class StreakOverview(
    val streak: WeekStreak,
    val today: LocalDate,
    /** Of the running week. */
    val rideDays: Set<DayOfWeek>,
    val recentWeeks: List<MarkedWeek>,
    /** Weeks of the next streak badge; null when the rider has them all. */
    val nextTarget: Int?,
    /** The first ride that counts of the running week. */
    val firstRideId: Long?,
) {
    /** Of the running week. */
    public val monday: LocalDate get() = mondayOf(today)
}

/** What the project's site brought: the events of today, the first to end in front, and the cities. */
public data class FromSite(val events: List<AppEvent> = emptyList(), val cities: List<City> = emptyList())

/** What is stored besides the rides. */
public data class StoredBadges(val earned: List<EarnedBadge> = emptyList(), val missions: MissionLog = MissionLog())

/** The whole collection. */
public data class BadgeOverview(
    /** Newest first. A month is one badge, with the most it reached; passport stamps are in [stamps]. */
    val earned: List<BadgeSlot>,
    val shelves: List<BadgeShelf>,
    /** Ids of the cities. */
    val stamps: Set<String>,
    val passport: PassportProgress,
    val streak: StreakOverview,
    val mission: WeekMission,
    /** Not seen yet, oldest first, with the stamps. */
    val unopened: List<BadgeSlot>,
    /** The nearest target, from [BadgeConfig.ALMOST_THERE_SHARE] of it on. */
    val almostThere: NextBadge?,
    /** The newest ride. */
    val lastRideId: Long?,
    /** By the key of a bike badge; blank for the bike without a name, missing for a deleted one. */
    val bikeNames: Map<String, String>,
    /** The one with the most badges first. */
    val cities: List<CityShelf>,
    /** Badges of cities or spots that the list on the phone does not have, newest first. */
    val unlisted: List<BadgeSlot>,
) {
    public companion object {
        /** [bikes]: the names of the rider's bikes by id. */
        public fun of(
            rides: List<BadgeRide>,
            stored: StoredBadges,
            bikes: Map<Long, String>,
            today: LocalDate,
            dateOf: (Long) -> LocalDate,
            site: FromSite = FromSite(),
        ): BadgeOverview = Collection(rides, stored, bikes, today, dateOf, site).overview()
    }
}

private class Collection(
    private val rides: List<BadgeRide>,
    private val stored: StoredBadges,
    private val bikes: Map<Long, String>,
    private val today: LocalDate,
    private val dateOf: (Long) -> LocalDate,
    private val site: FromSite,
) {
    private val counted = rides.filter { it.isCounted }
    private val rideDates = counted.map { dateOf(it.startedAtMs) }
    private val streak = WeekStreak.of(rideDates, today)

    private val cities = stored.earned.associateBy { it.id }
        .let { badges -> site.cities.map { CityShelf.of(it, badges) } }
        .sortedByDescending { it.earned }
    private val ofCities = cities.flatMap { it.spots + it.whole }.associateBy { it.group to it.key }

    private val owned: Map<BadgeGroup, List<BadgeSlot>> = stored.earned
        .mapNotNull(BadgeSlot::of)
        .map { slot -> ofCities[slot.group to slot.key] ?: slot }
        .withMonthsOnce()
        .groupBy { it.group }

    private val unlisted = (owned[BadgeGroup.SPOT].orEmpty() + owned[BadgeGroup.CITY].orEmpty())
        .filter { it.place == null }
        .sortedByDescending { it.earned?.earnedAtMs }

    /** Oldest first. */
    private val months: List<BadgeSlot> = owned[BadgeGroup.MONTH].orEmpty().sortedBy { it.key }

    private val shelves = listOfNotNull(
        shelf(BadgeGroup.LONGEST_RIDE, BadgeConfig.LONGEST_RIDE_KM, longestKm()),
        shelf(BadgeGroup.ASCENT, BadgeConfig.TOTAL_ASCENT_M, rides.sumOf { it.ascentM }),
        shelf(BadgeGroup.RIDES, BadgeConfig.RIDE_COUNT, counted.size.toDouble()),
        shelf(BadgeGroup.STREAK, BadgeConfig.STREAK_WEEKS, streak.weeks.toDouble()),
        monthShelf(),
        shelf(BadgeGroup.MISSION, BadgeConfig.MISSIONS, stored.missions.done.toDouble()),
        shelf(BadgeGroup.MOMENT, MomentBadge.entries.map { it.key }, value = null),
        cityShelf(),
        bikeShelf(),
        shelf(BadgeGroup.SECRET, SecretBadge.entries.map { it.key }, value = null),
        eventShelf(),
    )
    private val passport = PassportRoute.progress(rides.sumOf { it.distanceM })

    fun overview(): BadgeOverview = BadgeOverview(
        earned = (owned - BadgeGroup.STAMP).values.flatten().sortedByDescending { it.earned?.earnedAtMs },
        shelves = shelves,
        stamps = owned[BadgeGroup.STAMP].orEmpty().map { it.key }.toSet(),
        passport = passport,
        streak = streakOverview(),
        mission = WeekMission.of(stored.missions, rides, today, dateOf),
        // That of a whole city after that of its last spot, which the same ride brought.
        unopened = owned.values.flatten().filter { it.isUnopened }
            .sortedWith(compareBy({ it.earned?.earnedAtMs }, { it.group == BadgeGroup.CITY })),
        almostThere = almostThere(),
        lastRideId = rides.maxByOrNull { it.startedAtMs }?.id,
        bikeNames = bikes.mapKeys { it.key.toString() },
        cities = cities,
        unlisted = unlisted,
    )

    private fun streakOverview(): StreakOverview {
        val thisWeek = counted.filter { mondayOf(dateOf(it.startedAtMs)) == mondayOf(today) }
        return StreakOverview(
            streak = streak,
            today = today,
            rideDays = thisWeek.map { dateOf(it.startedAtMs).dayOfWeek }.toSet(),
            recentWeeks = markedWeeks(rideDates, today, BadgeConfig.RECENT_WEEKS),
            nextTarget = BadgeConfig.STREAK_WEEKS.firstOrNull { it > streak.weeks && !isOwned(BadgeGroup.STREAK, it) },
            firstRideId = thisWeek.minByOrNull { it.startedAtMs }?.id,
        )
    }

    /** A target already reached is left out: its badge comes in a moment. */
    private fun almostThere(): NextBadge? {
        val badges = shelves.flatMap { shelf ->
            // Events do not build on each other, so each of them can be the nearest.
            val open = if (shelf.group == BadgeGroup.EVENT) shelf.slots.filter { !it.isEarned } else listOf(shelf.next)
            open.mapNotNull { slot ->
                val target = slot?.target ?: return@mapNotNull null
                shelf.valueFor(slot)?.let { NextBadge(slot, it / target, ceil(target - it).toInt()) }
            }
        }
        val stamp = passport.next?.let {
            NextBadge(BadgeSlot(BadgeGroup.STAMP, it.id), passport.legShare, passport.toGoKm)
        }
        return (badges + listOfNotNull(stamp))
            .filter { it.share >= BadgeConfig.ALMOST_THERE_SHARE && it.share < 1 }
            .maxByOrNull { it.share }
    }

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

    /** The badges of past events and the events of today; null when there is neither. */
    private fun eventShelf(): BadgeShelf? {
        val running = site.events.filterNot { isOwned(BadgeGroup.EVENT, it.id) }
            .map { BadgeSlot(BadgeGroup.EVENT, it.id, event = it.progress(rides, dateOf)) }
        val slots = owned[BadgeGroup.EVENT].orEmpty().sortedBy { it.earned?.earnedAtMs } + running
        return BadgeShelf(BadgeGroup.EVENT, slots).takeIf { slots.isNotEmpty() }
    }

    /** The first city, with what the rider has of it in front; null without cities or badges of them. */
    private fun cityShelf(): BadgeShelf? {
        val slots = cities.firstOrNull()?.spots?.sortedByDescending { it.isEarned } ?: unlisted
        return BadgeShelf(BadgeGroup.SPOT, slots).takeIf { slots.isNotEmpty() }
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
