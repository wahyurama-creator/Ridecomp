package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.MissionConfig
import com.ridecomp.core.config.Units.METERS_PER_KM
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** What a weekly mission asks for; [key] is stored on users' phones and in their backups, so it never changes. */
public enum class MissionKind(public val key: String) {
    WEEK_KM("week_km"),
    LONGEST_KM("longest_km"),
    RIDES("rides"),
    ASCENT_M("ascent_m"),

    /** A ride at dawn, as for the badge: once. */
    DAWN("dawn"),
}

/** [target] in the unit of its kind: km, rides or metres of climbing. */
public data class Mission(val kind: MissionKind, val target: Int)

/** [value] in the unit of the mission, and the ride that completed it. */
public data class MissionProgress(val value: Double, val doneBy: BadgeRide?)

/** The mission the rider picked for the week of [monday]; [done] once it is completed, for good. */
public data class PickedMission(val monday: LocalDate, val mission: Mission, val done: MissionDone? = null)

/** [value]: how far the week was then, in the unit of the mission. */
public data class MissionDone(
    val rideId: Long,
    val value: Double,
    /** The rider has been told of it. */
    val isShown: Boolean = false,
)

/** What is kept of the missions: how many are [done], and the latest one [picked]. */
public data class MissionLog(val done: Int = 0, val picked: PickedMission? = null)

/** The running week: the missions to pick from, or how the picked one goes. */
public data class WeekMission(
    val monday: LocalDate,
    val offers: List<Mission>,
    val picked: PickedMission?,
    /** Of the picked one, in its unit; a dawn ride is only known once the mission is done. */
    val value: Double,
    /** After today; none on Sunday. */
    val daysToGo: Int,
) {
    internal companion object {
        fun of(log: MissionLog, rides: List<BadgeRide>, today: LocalDate, dateOf: (Long) -> LocalDate): WeekMission {
            val monday = mondayOf(today)
            val picked = log.picked?.takeIf { it.monday == monday }
            return WeekMission(
                monday = monday,
                offers = if (picked == null) missionOffers(rides, monday, dateOf) else emptyList(),
                picked = picked,
                value = picked?.run { done?.value ?: mission.progress(monday, rides, dateOf).value } ?: 0.0,
                daysToGo = ChronoUnit.DAYS.between(today, monday.plusWeeks(1)).toInt() - 1,
            )
        }
    }
}

/** How far the rides of the week of [monday] are; [dateOf] gives the local date of a time. */
internal fun Mission.progress(monday: LocalDate, rides: List<BadgeRide>, dateOf: (Long) -> LocalDate): MissionProgress {
    val week = rides.filter { mondayOf(dateOf(it.startedAtMs)) == monday }.sortedBy { it.startedAtMs }
    val reached = when (kind) {
        MissionKind.WEEK_KM -> week.totalKmTowards(target)
        MissionKind.LONGEST_KM -> week.longestKmTowards(target)
        MissionKind.RIDES -> week.ridesTowards(target)
        MissionKind.ASCENT_M -> Reached(week.sumOf { it.ascentM }, week.reaching(target.toDouble()) { it.ascentM })
        MissionKind.DAWN -> week.filter { it.isCounted && it.isAtDawn(dateOf(it.startedAtMs)) }
            .let { Reached(it.size.toDouble(), it.firstOrNull()) }
    }
    return MissionProgress(reached.value, reached.by)
}

/**
 * The missions of the week of [monday], each of another kind. The kinds take turns from week to week. Only the
 * weeks before count, so the offers stay the same all week.
 */
internal fun missionOffers(rides: List<BadgeRide>, monday: LocalDate, dateOf: (Long) -> LocalDate): List<Mission> {
    val possible = possibleMissions(rides, monday, dateOf)
    val week = (monday.toEpochDay() / DAYS_IN_WEEK).toInt()
    return List(MissionConfig.OFFERS) { possible[(week + it) % possible.size] }.sortedBy { it.kind }
}

/** One of each kind that suits the rider: a little above the habit of the last weeks. */
internal fun possibleMissions(rides: List<BadgeRide>, monday: LocalDate, dateOf: (Long) -> LocalDate): List<Mission> {
    val weeks = rides.groupBy { mondayOf(dateOf(it.startedAtMs)) }
        .filterKeys { it < monday && it >= monday.minusWeeks(MissionConfig.HABIT_WEEKS.toLong()) }
        .values.filter { week -> week.any { it.isCounted } }
    if (weeks.size < MissionConfig.MIN_HABIT_WEEKS) return LIGHT
    val weekKm = above(
        weeks.usual { week -> week.sumOf { it.distanceM } / METERS_PER_KM },
        MissionConfig.KM_STEP,
        MissionConfig.WEEK_KM,
    )
    val longestKm = above(
        weeks.usual { week -> week.maxOf { it.distanceM } / METERS_PER_KM },
        MissionConfig.KM_STEP,
        MissionConfig.LONGEST_KM,
    )
    val rideCount = weeks.usual { week -> week.count { it.isCounted }.toDouble() }.toInt() + 1
    val ascentM = weeks.usual { week -> week.sumOf { it.ascentM } }
    return listOfNotNull(
        Mission(MissionKind.WEEK_KM, weekKm),
        // The same distance in one ride would be the harder way to the same.
        Mission(MissionKind.LONGEST_KM, longestKm).takeIf { longestKm < weekKm },
        Mission(MissionKind.RIDES, rideCount.coerceIn(MissionConfig.RIDES)),
        Mission(MissionKind.ASCENT_M, above(ascentM, MissionConfig.ASCENT_STEP_M, MissionConfig.ASCENT_M))
            .takeIf { ascentM >= MissionConfig.MIN_HABIT_ASCENT_M },
        Mission(MissionKind.DAWN, 1),
    )
}

/** The middle one, the lower of two: one big week changes nothing. */
private fun List<List<BadgeRide>>.usual(value: (List<BadgeRide>) -> Double): Double =
    map(value).sorted()[(size - 1) / 2]

private fun above(habit: Double, step: Int, limits: IntRange): Int {
    val rounded = (habit * MissionConfig.GROWTH / step).roundToInt() * step
    return (if (rounded > habit) rounded else rounded + step).coerceIn(limits)
}

private val LIGHT = listOf(
    Mission(MissionKind.WEEK_KM, MissionConfig.LIGHT_WEEK_KM),
    Mission(MissionKind.LONGEST_KM, MissionConfig.LIGHT_LONGEST_KM),
    Mission(MissionKind.RIDES, MissionConfig.LIGHT_RIDES),
)

private const val DAYS_IN_WEEK = 7
