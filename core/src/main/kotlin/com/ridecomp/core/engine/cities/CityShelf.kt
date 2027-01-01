package com.ridecomp.core.engine.cities

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge

/** Where a badge of a city belongs, as long as the list on the phone has it (T39.10b). */
public data class CityPlace(
    val city: City,
    /** Null for the badge of the whole city. */
    val spot: CitySpot?,
    /** How many of the city's spots the rider has. */
    val earned: Int,
) {
    public val total: Int get() = city.spots.size
}

/** A city with the badges of its spots, in the order of the list, and the one for all of them. */
public data class CityShelf(val city: City, val spots: List<BadgeSlot>, val whole: BadgeSlot) {
    public val earned: Int get() = spots.count { it.isEarned }
    public val toGo: Int get() = spots.size - earned

    internal companion object {
        /** [earned]: the stored badges by their id. */
        fun of(city: City, earned: Map<String, EarnedBadge>): CityShelf {
            val count = city.spots.count { BadgeGroup.SPOT.id(it.id) in earned }
            fun slot(group: BadgeGroup, key: String, spot: CitySpot?) =
                BadgeSlot(group, key, earned[group.id(key)], place = CityPlace(city, spot, count))
            return CityShelf(
                city,
                spots = city.spots.map { slot(BadgeGroup.SPOT, it.id, it) },
                whole = slot(BadgeGroup.CITY, city.id, spot = null),
            )
        }
    }
}
