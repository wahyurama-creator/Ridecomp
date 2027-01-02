package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.config.MonthlyChallengeConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.sun.SunCalculator
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/** A badge id with the ride that completed it. */
private typealias Found = Pair<String, BadgeRide>

/** Which badges the saved rides earn (Phase 39 plan). Missions and events are not rules over all rides. */
public object BadgeRules {
    /** Every badge [rides] earn with the ride that completed it; [dateOf] gives the local date of a time. */
    public fun earned(rides: List<BadgeRide>, dateOf: (Long) -> LocalDate): Map<String, BadgeRide> =
        RideHistory(rides.sortedBy { it.startedAtMs }, dateOf).run {
            (longestRide() + totals() + streaks() + months() + moments() + bikes() + secrets()).toMap()
        }
}

/**
 * [all] rides, oldest first. Totals take every ride, as the totals on screen do; only what counts rides leaves
 * the short ones out.
 */
private class RideHistory(private val all: List<BadgeRide>, private val dateOf: (Long) -> LocalDate) {
    private val counted = all.filter { it.isCounted }
    private val BadgeRide.date: LocalDate get() = dateOf(startedAtMs)

    fun longestRide(): List<Found> = BadgeConfig.LONGEST_RIDE_KM.mapNotNull { km ->
        all.firstOrNull { it.hundredthsKm >= km * HUNDREDTHS_PER_KM }.earns(BadgeGroup.LONGEST_RIDE.id(km))
    }

    fun totals(): List<Found> {
        val merauke = PassportRoute.cities.last()
        return BadgeConfig.TOTAL_ASCENT_M.mapNotNull { m ->
            all.reaching(m.toDouble()) { it.ascentM }.earns(BadgeGroup.ASCENT.id(m))
        } + BadgeConfig.RIDE_COUNT.mapNotNull { rides ->
            counted.getOrNull(rides - 1).earns(BadgeGroup.RIDES.id(rides))
        } + PassportRoute.cities.drop(1).mapNotNull { city ->
            all.reaching(city.atM) { it.distanceM }.earns(BadgeGroup.STAMP.id(city.id))
        } + listOfNotNull(all.reaching(merauke.atM) { it.distanceM }.earns(BadgeGroup.PASSPORT.id(merauke.id)))
    }

    fun streaks(): List<Found> {
        val weeks = streakWeeks(counted.map { it.date })
        return BadgeConfig.STREAK_WEEKS.mapNotNull { target ->
            val week = weeks.firstOrNull { it.weeks == target }
            week?.let { counted.first { ride -> mondayOf(ride.date) == week.monday } }
                .earns(BadgeGroup.STREAK.id(target))
        }
    }

    fun months(): List<Found> = all.groupBy { YearMonth.from(it.date) }.flatMap { (month, rides) ->
        challengesReached(rides).mapIndexed { index, ride -> BadgeGroup.MONTH.id("$month:${index + 1}") to ride }
    }

    fun moments(): List<Found> {
        val first = counted.firstOrNull() ?: return emptyList()
        val anniversary = first.date.plusYears(1)
        return listOfNotNull(
            counted.firstOrNull { it.isAtDawn(it.date) }.earns(BadgeGroup.MOMENT.id(MomentBadge.DAWN.key)),
            counted.firstOrNull { it.isAtNight(it.date) }.earns(BadgeGroup.MOMENT.id(MomentBadge.NIGHT.key)),
            counted.firstOrNull { it.date.dayOfYear == 1 }.earns(BadgeGroup.MOMENT.id(MomentBadge.NEW_YEAR.key)),
            counted.firstOrNull { it.date >= anniversary }.earns(BadgeGroup.MOMENT.id(MomentBadge.ONE_YEAR.key)),
        )
    }

    fun bikes(): List<Found> = all.filter { it.bikeId != null }.groupBy { it.bikeId }.mapNotNull { (bikeId, rides) ->
        rides.reaching(BadgeConfig.BIKE_KM * Units.METERS_PER_KM) { it.distanceM }
            .earns(BadgeGroup.BIKE.id(bikeId.toString()))
    }

    fun secrets(): List<Found> = listOfNotNull(
        counted.firstOrNull { it.hundredthsKm in BadgeConfig.MARATHON_HUNDREDTHS }
            .earns(BadgeGroup.SECRET.id(SecretBadge.MARATHON.key)),
        counted.groupBy { it.date }.values.mapNotNull { it.getOrNull(BadgeConfig.RIDES_IN_ONE_DAY - 1) }
            .minByOrNull { it.startedAtMs }.earns(BadgeGroup.SECRET.id(SecretBadge.THREE_RIDES.key)),
        counted.firstOrNull { it.hundredthsKm / HUNDREDTHS_PER_TENTH in BadgeConfig.TWIN_TENTHS }
            .earns(BadgeGroup.SECRET.id(SecretBadge.TWIN.key)),
    )

    private fun BadgeRide?.earns(id: String): Found? = this?.let { id to it }

    private companion object {
        const val HUNDREDTHS_PER_TENTH = 10
    }
}

/** [date]: the local day the ride started on, whose sunrise and sunset count. */
internal fun BadgeRide.isAtDawn(date: LocalDate): Boolean {
    val sunrise = sun(date, SunCalculator::sunriseUtc) ?: return false
    val start = Instant.ofEpochMilli(startedAtMs)
    return start < sunrise && start >= sunrise - Duration.ofHours(BadgeConfig.DAWN_HOURS_BEFORE_SUNRISE)
}

/** From sunset to midnight. */
private fun BadgeRide.isAtNight(date: LocalDate): Boolean =
    sun(date, SunCalculator::sunsetUtc)?.let { Instant.ofEpochMilli(startedAtMs) >= it } ?: false

/** Null for a ride too short for a moment, without GPS, or where the sun does not rise or set that day. */
private fun BadgeRide.sun(date: LocalDate, event: (Double, Double, LocalDate) -> ZonedDateTime?): Instant? {
    if (distanceM < BadgeConfig.MOMENT_MIN_RIDE_M || startLatDeg == null || startLonDeg == null) return null
    return event(startLatDeg, startLonDeg, date)?.toInstant()
}

/** How far rides are towards a target, and the ride that reached it. */
internal data class Reached(val value: Double, val by: BadgeRide?)

/** The rides that count, as for the other badges (D-382). */
internal fun List<BadgeRide>.ridesTowards(target: Int): Reached =
    filter { it.isCounted }.let { Reached(it.size.toDouble(), it.getOrNull(target - 1)) }

internal fun List<BadgeRide>.totalKmTowards(target: Int): Reached =
    Reached(sumOf { it.distanceM } / Units.METERS_PER_KM, reaching(target * Units.METERS_PER_KM) { it.distanceM })

/** In one ride. */
internal fun List<BadgeRide>.longestKmTowards(target: Int): Reached = Reached(
    (maxOfOrNull { it.hundredthsKm } ?: 0).toDouble() / HUNDREDTHS_PER_KM,
    firstOrNull { it.hundredthsKm >= target * HUNDREDTHS_PER_KM },
)

/** The ride that reached each monthly challenge, among the [rides] of one month, oldest first. */
internal fun challengesReached(rides: List<BadgeRide>): List<BadgeRide> = listOfNotNull(
    rides.reaching(MonthlyChallengeConfig.DISTANCE_TARGET_M) { it.distanceM },
    rides.reaching(MonthlyChallengeConfig.ASCENT_TARGET_M) { it.ascentM },
    rides.getOrNull(MonthlyChallengeConfig.RIDE_COUNT_TARGET - 1),
).sortedBy { it.startedAtMs }

/** The ride that brought the sum of [value] to [target]. */
internal fun List<BadgeRide>.reaching(target: Double, value: (BadgeRide) -> Double): BadgeRide? {
    var sum = 0.0
    return firstOrNull { ride ->
        sum += value(ride)
        sum >= target
    }
}

/** As the app shows a ride, so "10.00 km" on screen is 10 km here. */
internal val BadgeRide.hundredthsKm: Int
    get() = (distanceM / Units.METERS_PER_KM * HUNDREDTHS_PER_KM).roundToInt()

internal const val HUNDREDTHS_PER_KM: Int = 100
