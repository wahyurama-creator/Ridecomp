package com.ridecomp.core.usecase

import com.ridecomp.core.config.MonthlyChallengeConfig
import com.ridecomp.core.model.ChallengeProgress
import com.ridecomp.core.model.ChallengeType
import com.ridecomp.core.model.PeriodTotals

/** The month's progress toward each fixed challenge target (T22.4). Pure: [totals] is already the
 * current calendar month's sum ([ObserveMonthTotalsUseCase]), so no repository call is needed here. */
public fun monthlyChallengeProgress(totals: PeriodTotals): List<ChallengeProgress> = listOf(
    ChallengeProgress(ChallengeType.DISTANCE, totals.distanceM, MonthlyChallengeConfig.DISTANCE_TARGET_M),
    ChallengeProgress(ChallengeType.ASCENT, totals.ascentM, MonthlyChallengeConfig.ASCENT_TARGET_M),
    ChallengeProgress(
        ChallengeType.RIDE_COUNT,
        totals.rides.toDouble(),
        MonthlyChallengeConfig.RIDE_COUNT_TARGET.toDouble(),
    ),
)
