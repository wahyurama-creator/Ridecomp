package com.ridecomp.core.engine.training

import com.ridecomp.core.model.TrainingGoalType
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A made-up but typical week for the goal step of onboarding (T10.16): the real [DailyPlanEngine] on an example form
 * per weekday, so the picture never promises days the plan would not give. An event shows its taper, the part that
 * sets it apart from endurance.
 */
public object SampleWeek {
    private val MONDAY: LocalDate = LocalDate.of(2026, 1, 5)

    /** Rest on Monday, then rested, hard, tired, rested, hard, rested. */
    private val FORM: Map<DayOfWeek, Double> = mapOf(
        DayOfWeek.WEDNESDAY to TrainingConfig.FORM_FRESH,
        DayOfWeek.THURSDAY to TrainingConfig.FORM_TIRED,
        DayOfWeek.SATURDAY to TrainingConfig.FORM_FRESH,
    )

    /** Monday to Sunday. */
    public fun of(goal: TrainingGoalType): List<DailyPlanDecision> = DayOfWeek.entries.map { day ->
        DailyPlanEngine.decide(
            date = MONDAY.plusDays(day.ordinal.toLong()),
            goal = goal,
            tsbYesterday = FORM[day] ?: 0.0,
            avgHistoryDurationS = null,
            daysUntilEvent = (DayOfWeek.entries.size - day.ordinal).toLong(),
        )
    }
}
