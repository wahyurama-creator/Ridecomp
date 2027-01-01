package com.ridecomp.core.repository

import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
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

    /** A badge that is already there stays as it is. */
    public suspend fun add(badges: List<EarnedBadge>)

    public suspend fun remove(ids: Set<String>)

    /** Whether the rides from before there were badges have been looked at. */
    public suspend fun isStarted(): Boolean

    public suspend fun markStarted()
}
