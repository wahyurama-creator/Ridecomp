package com.ridecomp.feature.ride.model

import com.ridecomp.core.config.Units
import com.ridecomp.core.usecase.TrainingDashboard

/** How far today's rides are towards today's plan, in whole minutes (T16.12). */
data class TrainingTarget(val targetMin: Long, val riddenMin: Long) {
    val isReached: Boolean get() = targetMin in 1..riddenMin
    val leftMin: Long get() = (targetMin - riddenMin).coerceAtLeast(0)
    val fraction: Float get() = if (targetMin > 0) (riddenMin.toFloat() / targetMin).coerceAtMost(1f) else 0f
}

/** Null without a plan for today. */
fun TrainingDashboard.todayTarget(): TrainingTarget? = todayPlan?.let { plan ->
    TrainingTarget(
        targetMin = plan.targetDurationS / Units.SECONDS_PER_MINUTE,
        riddenMin = (review?.actualDurationS ?: 0) / Units.SECONDS_PER_MINUTE,
    )
}
