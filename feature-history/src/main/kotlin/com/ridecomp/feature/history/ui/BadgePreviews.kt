package com.ridecomp.feature.history.ui

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.BadgeRules
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.FromSite
import com.ridecomp.core.engine.badges.NextBadge
import com.ridecomp.core.engine.badges.StoredBadges
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.CitySpot
import com.ridecomp.core.engine.cities.Emblem
import com.ridecomp.core.engine.cities.EmblemColor
import com.ridecomp.core.engine.cities.EmblemShape
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.map.TrailPoint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Suppress("MagicNumber")
internal fun previewNext(): NextBadge = NextBadge(BadgeSlot(BadgeGroup.STAMP, "pematangsiantar"), 0.71, 24)

/** A rider with some badges, for the previews. */
@Suppress("MagicNumber")
internal fun previewBadges(): BadgeOverview {
    val today = LocalDate.of(2027, 2, 11)
    fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
    val rides = List(23) { index ->
        val at = today.minusDays(index * 3L).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        BadgeRide(index.toLong(), at, 23_800.0 + index, 160.0, 3_600, 1, null, null)
    }
    val earned = BadgeRules.earned(rides, ::dateOf).map { (id, ride) ->
        EarnedBadge(id, ride.startedAtMs, ride.id, ride.startedAtMs, "Gowes Ngabuburit")
    }
    val gombel = EarnedBadge(
        BadgeGroup.SPOT.id("semarang.gombel"),
        rides[0].startedAtMs,
        rides[0].id,
        rides[0].startedAtMs,
        title = EventText("Tanjakan Gombel", "Gombel climb"),
    )
    val site = FromSite(cities = listOf(previewCity()))
    return BadgeOverview.of(rides, StoredBadges(earned + gombel), mapOf(1L to "Strattos"), today, ::dateOf, site)
}

@Suppress("MagicNumber")
private fun previewCity(): City {
    val foot = TrailPoint(latDeg = -7.0336, lonDeg = 110.4178)
    val emblem = Emblem(
        colors = listOf(0xFFF2894A, 0xFF8A3B1C, 0xFF3B1508, 0xFFFFE2B8, 0xFFC95A26)
            .zip(EmblemColor.entries) { argb, color -> color to argb.toInt() }.toMap(),
        shapes = listOf(
            EmblemShape("M16 62L64 31L84 42V50C84 70 69 83 50 90.4C31 83 17 72 16 62Z", EmblemColor.GROUND, null),
            EmblemShape("M27 78L59 34H66L55 88.5L50 90.4Q38 86 27 78Z", EmblemColor.INK, null),
            EmblemShape("M42 82L48 70M51 63L55 55M57 49L60 42", EmblemColor.LIGHT, strokeWidth = 2.2f),
        ),
    )
    fun spot(id: String, name: String, goal: SpotGoal) =
        CitySpot("semarang.$id", name, EventText("Tanjakan $name", "$name climb"), "Banyumanik", goal, emblem)
    val top = foot.copy(latDeg = foot.latDeg - 0.01)
    return City(
        "semarang",
        "Semarang",
        listOf(
            spot("gombel", "Gombel", SpotGoal.Climb(listOf(foot, top), gainM = 115.0)),
            spot("trangkil", "Trangkil", SpotGoal.Climb(listOf(foot, top), gainM = 115.0)),
            spot("tugu-muda", "Tugu Muda", SpotGoal.Place(foot, radiusM = 100.0)),
        ),
    )
}
