package com.ridecomp.core.usecase

import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.DailyPlanConfig
import com.ridecomp.core.engine.training.DailyPlanEngine
import com.ridecomp.core.engine.training.TrainingTrend
import com.ridecomp.core.repository.ActivityDayRepository
import com.ridecomp.core.repository.ActivityProfileRepository
import com.ridecomp.core.repository.DailyPlanRepository
import com.ridecomp.core.repository.TrainingGoalRepository
import com.ridecomp.core.repository.TrainingRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.first

/**
 * Regenerates today's and tomorrow's plan for every activity profile with an active [TrainingGoal]
 * (Fase 16 §6); tomorrow is a preview from today's fitness and fatigue, so it changes once today's ride is in.
 * Called from the same trigger as [RecomputeTrainingUseCase] (ride saved or deleted), not on a schedule
 * (BAT-05). Once today has a ride its plan stays: that ride lowers the form, and the target just ridden would
 * turn into a rest day (T16.12).
 */
public class GenerateDailyPlanUseCase(
    private val activityProfiles: ActivityProfileRepository,
    private val goals: TrainingGoalRepository,
    private val training: TrainingRepository,
    private val dailyPlans: DailyPlanRepository,
    private val activities: ActivityDayRepository,
    private val calendar: TrainingCalendar,
) {
    public suspend operator fun invoke() {
        val today = calendar.today()
        val tomorrow = today.plusDays(1)
        val sinceMs = calendar.startOfDayMs(today.minusWeeks(DailyPlanConfig.HISTORY_WEEKS))
        val totals = training.observeTotalsSince(sinceMs).first()
        val avgDurationS = if (totals.rides > 0) (totals.movingS / totals.rides).toInt() else null
        // The stored days may end before today; those since had no ride.
        val form = training.latestDayBefore(tomorrow)?.let { latest ->
            listOf(latest) + TrainingTrend.compute(latest.date.plusDays(1), tomorrow, latest, emptyMap())
        }.orEmpty().associate { it.date to it.tsb }

        activityProfiles.observeAll().first().forEach { profile ->
            val goal = goals.get(profile.id) ?: return@forEach
            val eventDate = goal.eventDateEpochMs?.let { calendar.dateOf(it) }
            val days = if (isRidden(profile.id, today)) listOf(tomorrow) else listOf(today, tomorrow)
            days.forEach { date ->
                val daysUntilEvent = eventDate?.let { ChronoUnit.DAYS.between(date, it) }
                val decision = DailyPlanEngine.decide(
                    date,
                    goal.goal,
                    form[date] ?: 0.0,
                    avgDurationS,
                    daysUntilEvent,
                )
                dailyPlans.save(
                    DailyPlan(
                        activityProfileId = profile.id,
                        date = date,
                        dayType = decision.dayType,
                        targetDurationS = decision.targetDurationS,
                        reason = decision.reason,
                        generatedAtMs = calendar.nowMs(),
                    ),
                )
            }
        }
    }

    private suspend fun isRidden(profileId: Long, today: LocalDate): Boolean {
        val from = calendar.startOfDayMs(today)
        val to = calendar.startOfDayMs(today.plusDays(1))
        return dailyPlans.get(profileId, today) != null && activities.finishedOnDate(profileId, from, to).isNotEmpty()
    }
}
