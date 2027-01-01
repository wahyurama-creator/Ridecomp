package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.Mission
import java.time.LocalDate

/** A mission that a ride completed (T39.7), with [value] in its unit. */
public data class MissionReward(
    val mission: Mission,
    val value: Double,
    /** Missions done so far, this one included. */
    val done: Int,
    /** Missions of the next badge; null when the rider has them all. */
    val next: Int?,
)

/** The rider's mission for the week of a Monday; it stands until the next one. */
public class PickMissionUseCase(private val book: BadgeBook) {
    public suspend operator fun invoke(monday: LocalDate, mission: Mission) {
        book.pickMission(monday, mission)
    }
}
