package com.ridecomp.core.repository

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.MissionLog
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** The badges the rider has and the rides behind them (Phase 39). Implemented in :data (ARCH-03). */
public interface BadgeRepository {
    /** Every saved ride whose climb is final: a ride not analyzed yet still has the climb of the GPS (T27.3c). */
    public suspend fun rides(): List<BadgeRide>

    /** As [rides], but live and without the start positions: reading those costs too much to repeat. */
    public fun observeRides(): Flow<List<BadgeRide>>

    public suspend fun earned(): List<EarnedBadge>

    /** As [earned], live. */
    public fun observeEarned(): Flow<List<EarnedBadge>>

    /** A badge that is already there stays as it is. [pictures]: those of event badges, by badge id. */
    public suspend fun add(badges: List<EarnedBadge>, pictures: Map<String, ByteArray> = emptyMap())

    /** The picture of an event badge; null for every other. */
    public suspend fun picture(id: String): ByteArray?

    public suspend fun remove(ids: Set<String>)

    /** One opened before keeps its time. */
    public suspend fun markOpened(ids: Set<String>, atMs: Long)

    /** Whether the rides from before there were badges have been looked at. */
    public suspend fun isStarted(): Boolean

    /** [isSummaryDue]: those rides brought badges, which the rider is to be told of. */
    public suspend fun markStarted(isSummaryDue: Boolean)

    /** Whether the rider is still to be told of the badges from before. */
    public fun observeIsSummaryDue(): Flow<Boolean>

    /** The weekly missions (T39.7). */
    public fun observeMissions(): Flow<MissionLog>

    /** All of it at once, so the number done and the mission never disagree. */
    public suspend fun saveMissions(log: MissionLog)

    /** Whether the streak has been shown in the week of [monday]. */
    public suspend fun isStreakShown(monday: LocalDate): Boolean

    public suspend fun markStreakShown(monday: LocalDate)

    /** Whether the rider wants the streak reminder (T39.12); on until they switch it off. */
    public fun observeIsReminderOn(): Flow<Boolean>

    public suspend fun setReminderOn(isOn: Boolean)

    /** Monday of the last week whose streak card the rider closed on Home (T39.6a). */
    public fun observeClosedStreakWeek(): Flow<LocalDate?>

    public suspend fun closeStreakWeek(monday: LocalDate)
}
