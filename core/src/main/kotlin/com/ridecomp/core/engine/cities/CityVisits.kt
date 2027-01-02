package com.ridecomp.core.engine.cities

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.events.EventText

/** The [cities] with what is known of each [rides], null for one not looked at yet. */
public class CityVisits(private val cities: List<City>, private val rides: Map<Long, RideSpots?>) {
    private val spots = rides.mapValues { it.value?.spots.orEmpty() }

    /** Until then a badge could go to a later ride than the first one that was there. */
    public val isEveryRideLookedAt: Boolean by lazy {
        val all = cities.flatMap { it.spots }
        rides.values.all { it != null && SpotMatcher.isLookedAt(it, all) }
    }

    /** The badge ids with the ride that completed them: for a spot the first one, for a city that of its last spot. */
    public fun earnedBy(rides: List<BadgeRide>): Map<String, BadgeRide> {
        val ordered = rides.filter { spots[it.id].orEmpty().isNotEmpty() }.sortedBy { it.startedAtMs }
        return cities.flatMap { city ->
            val found = city.spots.mapNotNull { spot ->
                ordered.firstOrNull { spot.id in spots.getValue(it.id) }?.let { BadgeGroup.SPOT.id(spot.id) to it }
            }
            val isWhole = found.size == city.spots.size
            if (isWhole) {
                found + (
                    BadgeGroup.CITY.id(city.id) to found.map {
                        it.second
                    }.maxBy { it.startedAtMs }
                    )
            } else {
                found
            }
        }.toMap()
    }

    /** What the badge [id] is called, null for one that is not of a city. */
    public fun titleOf(id: String): EventText? = titles[id]

    private val titles: Map<String, EventText> by lazy {
        cities.flatMap { city ->
            city.spots.map { BadgeGroup.SPOT.id(it.id) to it.title } +
                (BadgeGroup.CITY.id(city.id) to EventText(city.name, city.name))
        }.toMap()
    }
}
