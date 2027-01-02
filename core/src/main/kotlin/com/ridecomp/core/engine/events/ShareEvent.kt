package com.ridecomp.core.engine.events

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.model.RideTotals
import java.time.LocalDate
import kotlin.math.ceil

/** An event for the share cards of a ride that belongs to it (T39.6b). */
public data class ShareEvent(
    val event: AppEvent,
    /** When the ride started that completed the challenge; null until then. */
    val doneAtMs: Long?,
    /** Rides or km still to go in the challenge. */
    val left: Int,
    /** Time, distance and climb of the event's rides, up to the one that completed it. */
    val totals: RideTotals,
    /** Its challenge can no longer be completed. */
    val isOver: Boolean,
)

/** [earnedAtMs] of the event's badge, which stays when its rides are deleted. */
public fun AppEvent.forSharing(
    rides: List<BadgeRide>,
    earnedAtMs: Long?,
    today: LocalDate,
    dateOf: (Long) -> LocalDate,
): ShareEvent {
    val progress = progress(rides, dateOf)
    val doneAtMs = earnedAtMs ?: progress.doneBy?.startedAtMs
    val own = rides.filter { dateOf(it.startedAtMs) in days && (doneAtMs == null || it.startedAtMs <= doneAtMs) }
    return ShareEvent(
        event = this,
        doneAtMs = doneAtMs,
        left = if (doneAtMs == null) ceil(challenge.target - progress.value).toInt() else 0,
        totals = RideTotals(
            movingS = own.sumOf { it.movingS },
            distanceM = own.sumOf { it.distanceM },
            ascentM = own.sumOf { it.ascentM },
        ),
        isOver = today > days.endInclusive,
    )
}
