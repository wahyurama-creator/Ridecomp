package com.ridecomp.core.engine.events

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.longestKmTowards
import com.ridecomp.core.engine.badges.ridesTowards
import com.ridecomp.core.engine.badges.totalKmTowards
import java.time.LocalDate

/** How far the rider is in the challenge of [event]: [value] in rides or km, and the ride that completed it. */
public data class EventProgress(val event: AppEvent, val value: Double, val doneBy: BadgeRide?)

/** Only rides that started on a day of the event count; [dateOf] gives the local date of a time. */
public fun AppEvent.progress(rides: List<BadgeRide>, dateOf: (Long) -> LocalDate): EventProgress {
    val own = rides.filter { dateOf(it.startedAtMs) in days }.sortedBy { it.startedAtMs }
    val target = challenge.target
    val reached = when (challenge.kind) {
        ChallengeKind.RIDES -> own.ridesTowards(target)
        ChallengeKind.TOTAL_KM -> own.totalKmTowards(target)
        ChallengeKind.LONGEST_KM -> own.longestKmTowards(target)
    }
    return EventProgress(this, reached.value, reached.by)
}
