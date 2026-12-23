package com.ridecomp.feature.history.model

import androidx.compose.runtime.Immutable
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.RidePart
import com.ridecomp.core.util.UnitFormatter

/** What the tables of the comparison show (mockup 9.7). */
enum class ComparisonMetric { TIME, SPEED, HEART_RATE }

/** How this ride did against the other one; heart rate is neither better nor worse. */
enum class Verdict { FASTER, SLOWER, NEUTRAL }

/** One row of a table: both values and their difference, ready to show. */
@Immutable
data class ComparisonCells(val own: String, val other: String, val delta: String, val verdict: Verdict)

/** The difference is taken between the values as shown, so "2:20" against "2:16" never says "+0:05". */
fun compareParts(own: RidePart, other: RidePart, metric: ComparisonMetric, formatter: UnitFormatter): ComparisonCells =
    when (metric) {
        ComparisonMetric.TIME -> formatter.compareTimes(own.timeMs, other.timeMs)
        ComparisonMetric.SPEED -> formatter.compareSpeeds(own.speedMps, other.speedMps)
        ComparisonMetric.HEART_RATE -> formatter.compareHeartRates(own.heartRateBpm, other.heartRateBpm)
    }

private fun UnitFormatter.compareTimes(ownMs: Long, otherMs: Long): ComparisonCells {
    val deltaMs = shownDeltaMs(ownMs, otherMs)
    return ComparisonCells(
        own = duration(ownMs),
        other = duration(otherMs),
        delta = deltaText(deltaMs),
        verdict = verdict(deltaMs.compareTo(0L)),
    )
}

private fun UnitFormatter.compareSpeeds(ownMps: Double?, otherMps: Double?): ComparisonCells {
    val tenths = difference(ownMps, otherMps) { a, b -> speedTenths(a) - speedTenths(b) }
    return ComparisonCells(
        own = speed(ownMps),
        other = speed(otherMps),
        delta = when (tenths) {
            null -> UnitFormatter.NO_VALUE
            0 -> speed(0.0)
            else -> signedTenths(tenths)
        },
        // More speed is less time.
        verdict = verdict(-(tenths ?: 0)),
    )
}

private fun UnitFormatter.compareHeartRates(ownBpm: Int?, otherBpm: Int?) = ComparisonCells(
    own = integer(ownBpm),
    other = integer(otherBpm),
    delta = when (val bpm = difference(ownBpm, otherBpm) { a, b -> a - b }) {
        null -> UnitFormatter.NO_VALUE
        0 -> integer(0)
        else -> signedInteger(bpm)
    },
    verdict = Verdict.NEUTRAL,
)

/** "+0:04" slower, "−0:04" faster, "0:00" without a sign. */
fun UnitFormatter.deltaText(deltaMs: Long): String = if (deltaMs == 0L) duration(0L) else signedDuration(deltaMs)

/** Difference of two times in whole seconds, as they are shown; negative = this ride was faster. */
fun shownDeltaMs(ownMs: Long, otherMs: Long): Long =
    (ownMs / Units.MS_PER_SECOND - otherMs / Units.MS_PER_SECOND) * Units.MS_PER_SECOND

private fun verdict(sign: Int): Verdict = when {
    sign < 0 -> Verdict.FASTER
    sign > 0 -> Verdict.SLOWER
    else -> Verdict.NEUTRAL
}

private inline fun <T : Any> difference(own: T?, other: T?, minus: (T, T) -> Int): Int? =
    if (own != null && other != null) minus(own, other) else null
