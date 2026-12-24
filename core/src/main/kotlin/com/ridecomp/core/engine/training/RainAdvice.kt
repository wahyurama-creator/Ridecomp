package com.ridecomp.core.engine.training

import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.weather.WeatherOutlook

/** What likely rain means for today's planned ride (T26.3, D-251). The plan itself never changes. */
public sealed interface RainAdvice {
    /** Leaving by [leaveByMs], the whole ride fits before the rain. */
    public data class LeaveBy(val rainAtMs: Long, val leaveByMs: Long) : RainAdvice

    /** The rain comes before the ride could end. */
    public data class TooLate(val rainAtMs: Long) : RainAdvice

    public data object RainingNow : RainAdvice

    public companion object {
        /** Null when rain is not likely, or nothing is known. */
        public fun of(outlook: WeatherOutlook?, rideS: Int, nowMs: Long): RainAdvice? {
            if (outlook !is WeatherOutlook.Rain) return null
            val rainAtMs = outlook.hour.startMs
            val leaveByMs = rainAtMs - rideS * Units.MS_PER_SECOND
            return when {
                outlook.isNow -> RainingNow
                leaveByMs > nowMs -> LeaveBy(rainAtMs, leaveByMs)
                else -> TooLate(rainAtMs)
            }
        }
    }
}

/** Seconds of today's ride that is still to come; null on a rest day, or once the day has a [review]. */
public fun plannedRideS(plan: DailyPlan?, review: TrainingDayReview?): Int? =
    plan?.takeIf { it.dayType != TrainingDayType.REST && review == null }?.targetDurationS
