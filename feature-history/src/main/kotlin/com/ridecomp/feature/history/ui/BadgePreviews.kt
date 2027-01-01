package com.ridecomp.feature.history.ui

import com.ridecomp.core.engine.badges.BadgeOverview
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.BadgeRules
import com.ridecomp.core.engine.badges.EarnedBadge
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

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
    return BadgeOverview.of(rides, earned, mapOf(1L to "Strattos"), today, ::dateOf)
}
