package com.ridecomp.feature.ride.model

import androidx.compose.runtime.Immutable
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.GhostPhase
import com.ridecomp.core.engine.ghost.GhostStatus
import com.ridecomp.core.usecase.GhostCandidate
import com.ridecomp.core.util.UnitFormatter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The ghosts of the chosen route on the pre-ride check (T29.1b); without [candidates] nothing is shown (D-225). */
@Immutable
data class GhostChoice(
    /** Fastest first. */
    val candidates: ImmutableList<GhostCandidate> = persistentListOf(),
    val chosen: GhostCandidate? = null,
    val isOn: Boolean = true,
) {
    val isFastest: Boolean get() = chosen != null && chosen == candidates.firstOrNull()
}

/** How the rider does against the ghost, as shown: less than a second apart is level. */
enum class GhostLead { AHEAD, LEVEL, BEHIND }

/** Null while there is nothing to compare: before the route, or paused off the route. */
fun GhostStatus.lead(): GhostLead? {
    val delta = deltaMs?.takeIf { phase == GhostPhase.RACING || phase == GhostPhase.FINISHED }
    return when {
        delta == null -> null
        abs(delta) < Units.MS_PER_SECOND -> GhostLead.LEVEL
        delta < 0 -> GhostLead.AHEAD
        else -> GhostLead.BEHIND
    }
}

/** "−0:12" ahead, "+0:24" behind, "0:00" level, "--" while there is nothing to compare. */
fun GhostStatus.deltaText(formatter: UnitFormatter): String {
    val delta = deltaMs
    return when (lead()) {
        null -> UnitFormatter.NO_VALUE
        GhostLead.LEVEL -> formatter.duration(0L)
        GhostLead.AHEAD, GhostLead.BEHIND -> delta?.let(formatter::signedDuration) ?: UnitFormatter.NO_VALUE
    }
}

/** Meters to the ghost along the route while racing; null when it is at the rider's side or not moving. */
fun GhostStatus.shownGapM(): Double? = gapM?.takeIf { phase == GhostPhase.RACING && abs(it) >= 1.0 }

/** "90 m", from one kilometer on "1.20 km" (feet and miles alike). */
fun UnitFormatter.gap(distanceM: Double): String = abs(distanceM).let {
    if (it < Units.METERS_PER_KM) "${shortDistance(it)} $elevationUnit" else "${distance(it)} $distanceUnit"
}

/** "Sat, 12 Dec 2026": the ride a ghost comes from. */
fun ghostDate(startedAtMs: Long): String = DATE_FORMAT.format(startedAtMs.toLocal())

/** "12 Dec" where there is little room. */
fun ghostShortDate(startedAtMs: Long): String = SHORT_DATE_FORMAT.format(startedAtMs.toLocal())

private fun Long.toLocal() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val SHORT_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
