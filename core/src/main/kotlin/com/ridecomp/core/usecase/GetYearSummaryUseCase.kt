package com.ridecomp.core.usecase

import com.ridecomp.core.model.MonthTotals
import com.ridecomp.core.model.RideHighlight
import com.ridecomp.core.model.YearSummary
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.repository.BestEffortRepository
import com.ridecomp.core.source.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** "Year in Ride" recap: totals, best month and longest ride of a calendar year (T22.3). */
public class GetYearSummaryUseCase(
    private val activities: ActivityYearRepository,
    private val bestEfforts: BestEffortRepository,
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    public suspend operator fun invoke(year: Int = currentYear()): YearSummary {
        val zoneId = zone()
        val startMs = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val rides = activities.finishedBetween(startMs, endMs)

        val months = rides.groupBy { Instant.ofEpochMilli(it.startedAtMs).atZone(zoneId).monthValue }
            .map { (month, monthRides) ->
                MonthTotals(
                    month = month,
                    distanceM = monthRides.sumOf { it.totals.distanceM },
                    movingS = monthRides.sumOf { it.totals.movingS },
                    ascentM = monthRides.sumOf { it.totals.ascentM },
                )
            }

        val longestRide = rides.maxByOrNull { it.totals.distanceM }?.let {
            RideHighlight(it.id, it.name, it.startedAtMs, it.totals.distanceM)
        }

        return YearSummary(
            year = year,
            rideCount = rides.size,
            totalDistanceM = rides.sumOf { it.totals.distanceM },
            totalMovingS = rides.sumOf { it.totals.movingS },
            totalAscentM = rides.sumOf { it.totals.ascentM },
            months = months,
            bestMonth = months.maxByOrNull { it.distanceM },
            longestRide = longestRide,
            prCount = bestEfforts.countRecordsBetween(startMs, endMs),
        )
    }

    private fun currentYear(): Int = Instant.ofEpochMilli(clock.nowMs()).atZone(zone()).year
}
