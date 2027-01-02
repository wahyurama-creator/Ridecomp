package com.ridecomp.core.usecase

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.config.EventConfig
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.CityList
import com.ridecomp.core.engine.cities.CitySpot
import com.ridecomp.core.engine.cities.CityVisits
import com.ridecomp.core.engine.cities.RideSpots
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.cities.SpotMatcher
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.PlannerConfig
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.distanceM
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.CityRepository
import com.ridecomp.core.repository.EventRepository
import com.ridecomp.core.source.CityListReader
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideController
import com.ridecomp.core.source.SiteFiles
import com.ridecomp.core.source.SiteSource
import com.ridecomp.core.util.runCatchingCancellable
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The cities on this phone (T39.10): the site's list as it came. Single instance, so two checks never overlap. */
public class CityBook(
    private val site: SiteSource,
    private val files: SiteFiles,
    private val reader: CityListReader,
    private val settings: EventRepository,
    private val repository: CityRepository,
    private val calendar: TrainingCalendar,
) {
    private val mutex = Mutex()
    private val lists = MutableStateFlow(0)

    /** Those of [cities], again after a new list; empty without one. */
    public fun observe(): Flow<List<City>> = lists.map { cities().orEmpty() }

    /** Null without a list: before the first download, and after restoring a backup. */
    public suspend fun cities(): List<City>? = stored()?.cities

    /** Null without a list. */
    public suspend fun visits(): CityVisits? = cities()?.let { CityVisits(it, repository.rides()) }

    /**
     * Asks the site when it is time to, unless the rider switched off what comes from there. True when it had another
     * list.
     */
    public suspend fun refresh(): Boolean = mutex.withLock {
        if (!settings.observeIsOn().first()) return false
        val now = calendar.nowMs()
        val longestWait = if (CityConfig.LIST_FILE in files.names()) {
            CityConfig.CHECK_INTERVAL_MS
        } else {
            EventConfig.RETRY_MS
        }
        // A longer wait comes from a clock that was ahead.
        if ((repository.nextCheckMs() ?: 0) - now in 1..longestWait) return false
        val list = site.read(CityConfig.LIST_PATH, CityConfig.MAX_LIST_BYTES)
        val new = list?.let(reader::read)
        val old = stored()
        // An older list, put back by someone else, would bring back what was corrected since.
        val isNew = new != null && new.serial > (old?.serial ?: 0)
        val isDone = list != null && (!isNew || files.write(CityConfig.LIST_FILE, list))
        repository.setNextCheckMs(now + if (isDone) CityConfig.CHECK_INTERVAL_MS else EventConfig.RETRY_MS)
        (isNew && isDone).also { if (it) lists.update { count -> count + 1 } }
    }

    private suspend fun stored(): CityList? = files.read(CityConfig.LIST_FILE)?.let(reader::read)
}

/** Looks for cities while the home screen is open (BAT-05), never during a ride. */
public class CheckCitiesUseCase(
    private val book: CityBook,
    private val requests: AnalysisRequests,
    private val rides: RideController,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    public suspend operator fun invoke() {
        if (rides.liveRide.value.status != RideStatus.IDLE) return
        runCatchingCancellable { withContext(dispatchers.default) { if (book.refresh()) requests.wake() } }
            .onFailure { logger.warn(TAG, it) { "Cities not checked" } }
    }

    private companion object {
        const val TAG = "Cities"
    }
}

/**
 * Looks which spots the saved rides reached, newest first. Most rides need no more than their box; a track is read
 * only when there is a spot near it that it was not compared with. Stops when a ride begins and goes on the next time.
 */
public class FindRideSpotsUseCase(
    private val book: CityBook,
    private val repository: CityRepository,
    private val readTrack: ReadRideTrackUseCase,
    private val rides: RideController,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    /** At most the [max] newest rides. True when one of them was not looked at before. */
    public suspend operator fun invoke(max: Int = Int.MAX_VALUE): Boolean = withContext(dispatchers.default) {
        val spots = book.cities()?.flatMap { it.spots } ?: return@withContext false
        var hasLooked = false
        for ((rideId, known) in repository.rides().entries.take(max)) {
            if (rides.liveRide.value.status != RideStatus.IDLE) break
            if (look(rideId, known, spots)) hasLooked = true
        }
        hasLooked
    }

    private suspend fun look(rideId: Long, known: RideSpots?, spots: List<CitySpot>): Boolean {
        val bounds = if (known == null) repository.boundsOf(rideId) else known.bounds
        if (known != null && SpotMatcher.isLookedAt(known, spots)) return false
        val near = SpotMatcher.near(spots, bounds)
        // As in the analysis: a track that cannot be read must not hold up the other rides.
        val reached = runCatchingCancellable {
            if (near.isEmpty()) emptySet() else SpotMatcher.reached(near, readTrack(rideId))
        }.onFailure { error -> logger.error(TAG, error) { "Track of ride $rideId not read; no spots" } }
            .getOrDefault(emptySet())
        repository.save(RideSpots(rideId, bounds, reached, SpotMatcher.markOf(near)))
        return true
    }

    private companion object {
        const val TAG = "Cities"
    }
}

/** A route to a spot of a city. */
public data class SpotRoute(
    val plan: RoutePlan,
    /** False when the rider still has to say where it starts. */
    val hasStart: Boolean,
)

/**
 * From where the last ride began, when that is near, up the whole climb or to the place (T39.10b). GPS stays off, as
 * everywhere in the planner. Null when the spot is not on the list any more.
 */
public class PlanSpotRouteUseCase(private val book: CityBook, private val getStart: GetPlannerStartUseCase) {
    public suspend operator fun invoke(spotId: String): SpotRoute? {
        val spot = book.cities()?.flatMap { it.spots }?.find { it.id == spotId } ?: return null
        val way = spot.goal.way()
        val start = (getStart() as? PlannerStart.Place)?.at
            ?.takeIf { distanceM(it, way.first().tap) <= PlannerConfig.MAX_LEG_M }
        // Each point goes through the plan's own rules: the rider may live at the foot of the climb.
        val plan = (listOfNotNull(start).map { PlanPoint(it) } + way).fold(RoutePlan(), RoutePlan::add)
        return SpotRoute(plan, hasStart = start != null)
    }

    private fun SpotGoal.way(): List<PlanPoint> = when (this) {
        is SpotGoal.Climb -> listOfNotNull(line.first(), middle(), line.last()).map { PlanPoint(it) }
        // The middle of a square is not on a road.
        is SpotGoal.Place -> listOf(PlanPoint(at, maxOf(radiusM, PlannerConfig.MIN_TO_ROAD_M)))
    }

    /** The bend nearest to halfway: with it the route takes this road, and not another one to the same top. */
    private fun SpotGoal.Climb.middle(): TrailPoint? {
        val alongM = line.zipWithNext(::distanceM).runningFold(0.0, Double::plus)
        return (1 until line.lastIndex).minByOrNull { abs(alongM[it] - lengthM / 2) }?.let(line::get)
    }
}
