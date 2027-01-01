package com.ridecomp.core.engine.cities

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.events.isPlain
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.TrailPoint
import kotlin.math.cos

/** A city and the spots that riders know there, each with a badge (T39.10). */
public data class City(val id: String, val name: String, val spots: List<CitySpot>)

/** What the site lists; a list made later has a higher [serial]. */
public data class CityList(val serial: Long, val cities: List<City>)

public data class CitySpot(
    /** The id of the city, a dot and its own: "semarang.gombel". Part of a stored badge id, so it never changes. */
    val id: String,
    /** Short: "Gombel". */
    val name: String,
    /** What the badge is called: "Tanjakan Gombel". */
    val title: EventText,
    /** Where it is, for who does not know it: "Candisari". */
    val area: String,
    val goal: SpotGoal,
    val emblem: Emblem,
) {
    /** Where a ride has to come for it. Kept, as every ride is compared with it. */
    internal val bounds: MapBounds by lazy {
        when (goal) {
            is SpotGoal.Climb -> goal.line.box(CityConfig.CLIMB_RADIUS_M)
            is SpotGoal.Place -> listOf(goal.at).box(goal.radiusM)
        }
    }

    /** Its part of [SpotMatcher.markOf]. */
    internal val mark: Int by lazy {
        when (goal) {
            is SpotGoal.Climb -> listOf(id, goal.line.map { listOf(it.latDeg, it.lonDeg) })
            is SpotGoal.Place -> listOf(id, goal.at.latDeg, goal.at.lonDeg, goal.radiusM)
        }.hashCode()
    }

    /** The box around these points and [marginM] on every side. */
    private fun List<TrailPoint>.box(marginM: Double): MapBounds {
        val latMargin = marginM / M_PER_DEG
        val lonMargin = latMargin / cos(Math.toRadians(first().latDeg))
        return MapBounds(
            minLon = minOf { it.lonDeg } - lonMargin,
            minLat = minOf { it.latDeg } - latMargin,
            maxLon = maxOf { it.lonDeg } + lonMargin,
            maxLat = maxOf { it.latDeg } + latMargin,
        )
    }

    private companion object {
        /** A little less than any degree of latitude has, so the box is never too small. */
        const val M_PER_DEG = 110_500.0
    }
}

/** What a ride has to do for the badge. Time never counts: that would ask for speed on public roads (D-380). */
public sealed interface SpotGoal {
    /** Up the road of [line], from its foot to its top. */
    public data class Climb(val line: List<TrailPoint>, val gainM: Double) : SpotGoal {
        public val lengthM: Double
            get() = line.zipWithNext { a, b -> GeoMath.distanceM(a.latDeg, a.lonDeg, b.latDeg, b.lonDeg) }.sum()
        public val gradePercent: Double get() = gainM / lengthM * Units.PERCENT
    }

    /** Past [at]. */
    public data class Place(val at: TrailPoint, val radiusM: Double) : SpotGoal
}

/** The colours of an emblem; one that is still to get has greys of the app in their place. */
public enum class EmblemColor { SKY, GROUND, INK, LIGHT, ACCENT }

/** The picture on the shield, in a field of 100 by 100; [colors] are ARGB. */
public data class Emblem(val colors: Map<EmblemColor, Int>, val shapes: List<EmblemShape>)

/** [path] as in SVG; filled, or a line of [strokeWidth]. */
public data class EmblemShape(val path: String, val color: EmblemColor, val strokeWidth: Float?)

/** Why the app cannot use this city, null when it can. Its content comes from the network (SEC-IN). */
public fun City.problem(): String? = when {
    !ID.matches(id) -> "id is not 3 to 40 of a-z, 0-9 and -"
    !name.isPlain(CityConfig.MAX_NAME_CHARS) -> "$id: its name is empty or too long"
    spots.size !in 1..CityConfig.MAX_SPOTS -> "$id has not 1 to ${CityConfig.MAX_SPOTS} spots"
    spots.distinctBy { it.id }.size < spots.size -> "$id: a spot is there twice"
    else -> spots.firstNotNullOfOrNull { spot -> spot.problem(cityId = id)?.let { "${spot.id}: $it" } }
}

private fun CitySpot.problem(cityId: String): String? = when {
    !ID.matches(id.removePrefix("$cityId.")) || id == cityId || !id.startsWith("$cityId.") ->
        "id is not $cityId. with 3 to 40 of a-z, 0-9 and -"
    !name.isPlain(CityConfig.MAX_NAME_CHARS) -> "its name is empty or too long"
    listOf(title.id, title.en, area).any { !it.isPlain(CityConfig.MAX_TEXT_CHARS) } ->
        "its title or area is empty or too long"
    else -> goal.problem() ?: emblem.problem()
}

private fun SpotGoal.problem(): String? = when (this) {
    is SpotGoal.Climb -> problem()
    is SpotGoal.Place -> when {
        !GeoMath.isValidCoordinate(at.latDeg, at.lonDeg) -> "there is no such position"
        radiusM !in CityConfig.MIN_RADIUS_M..CityConfig.MAX_RADIUS_M -> "a radius of $radiusM m"
        else -> null
    }
}

private fun SpotGoal.Climb.problem(): String? = when {
    line.size !in 2..CityConfig.MAX_LINE_POINTS -> "a line of ${line.size} points"
    !line.all { GeoMath.isValidCoordinate(it.latDeg, it.lonDeg) } -> "there is no such position"
    lengthM !in CityConfig.MIN_CLIMB_M..CityConfig.MAX_CLIMB_M -> "a climb of ${lengthM.toInt()} m"
    !(gradePercent > 0 && gradePercent <= CityConfig.MAX_GRADE_PERCENT) -> "a climb of $gradePercent %"
    else -> null
}

private fun Emblem.problem(): String? = when {
    colors.keys != EmblemColor.entries.toSet() -> "its emblem has not every colour"
    shapes.size !in 1..CityConfig.MAX_SHAPES -> "an emblem of ${shapes.size} shapes"
    !shapes.all { it.path.length <= CityConfig.MAX_PATH_CHARS && PATH.matches(it.path) } ->
        "a shape of its emblem is too long or no path"
    !shapes.all { it.strokeWidth == null || (it.strokeWidth > 0 && it.strokeWidth <= CityConfig.MAX_STROKE) } ->
        "a line of its emblem is too thin or too thick"
    else -> null
}

private val ID = Regex("[a-z0-9][a-z0-9-]{2,39}")
private val PATH = Regex("M[MmLlHhVvCcSsQqTtAaZz0-9 ,.-]+")
