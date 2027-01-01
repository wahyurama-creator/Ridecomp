package com.ridecomp.core.engine.events

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.HUNDREDTHS_PER_KM
import com.ridecomp.core.engine.badges.hundredthsKm
import com.ridecomp.core.engine.badges.reaching
import java.time.LocalDate

/** How far the rider is in the challenge of [event]: [value] in rides or km, and the ride that completed it. */
public data class EventProgress(val event: AppEvent, val value: Double, val doneBy: BadgeRide?)

/** Only rides that started on a day of the event count; [dateOf] gives the local date of a time. */
public fun AppEvent.progress(rides: List<BadgeRide>, dateOf: (Long) -> LocalDate): EventProgress {
    val own = rides.filter { dateOf(it.startedAtMs) in days }.sortedBy { it.startedAtMs }
    val target = challenge.target
    // As for the other badges (D-382): only what counts rides leaves the short ones out.
    return when (challenge.kind) {
        ChallengeKind.RIDES -> own.filter { it.isCounted }.let { counted ->
            EventProgress(this, counted.size.toDouble(), counted.getOrNull(target - 1))
        }
        ChallengeKind.TOTAL_KM -> EventProgress(
            this,
            own.sumOf { it.distanceM } / Units.METERS_PER_KM,
            own.reaching(target * Units.METERS_PER_KM) { it.distanceM },
        )
        ChallengeKind.LONGEST_KM -> EventProgress(
            this,
            (own.maxOfOrNull { it.hundredthsKm } ?: 0).toDouble() / HUNDREDTHS_PER_KM,
            own.firstOrNull { it.hundredthsKm >= target * HUNDREDTHS_PER_KM },
        )
    }
}
