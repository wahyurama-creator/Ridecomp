package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.engine.map.MapStutterOffer
import com.ridecomp.core.engine.map.MapStutterRule
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.RideController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Which levels stuttered on this phone (T27.7). */
public class ObserveMapStutterUseCase(private val settings: SettingsRepository) {
    public operator fun invoke(): Flow<MapStutter> = settings.observeMapStutter()
}

/** A level was seen to stutter. */
public class ReportMapStutterUseCase(private val settings: SettingsRepository) {
    public suspend operator fun invoke(detail: MapDetail): Unit = settings.changeMapStutter { it.found(detail) }
}

/** The rider keeps a level although it stutters. */
public class KeepMapDetailUseCase(private val settings: SettingsRepository) {
    public suspend operator fun invoke(detail: MapDetail): Unit = settings.changeMapStutter { it.keep(detail) }
}

/**
 * The levels whose unanswered offer was on screen since the app started. One for the whole app: an activity can come
 * back in the same run. Main thread only.
 */
public class OfferedOnce {
    public val levels: MutableSet<MapDetail> = mutableSetOf()
}

/**
 * The offer to make now, null for none. Only over a map of the level that stuttered ([shown]), and never while a ride
 * is recorded, paused or waiting to be saved: what stuttered then is offered at the next map after it.
 */
public class ObserveMapStutterOfferUseCase(
    private val settings: SettingsRepository,
    private val rides: RideController,
    private val once: OfferedOnce,
) {
    public operator fun invoke(shown: Flow<List<MapDetail>>): Flow<MapStutterOffer?> = combine(
        settings.observeMapStutter(),
        rides.liveRide.map { it.status }.distinctUntilChanged(),
        shown,
    ) { stutter, ride, levels ->
        // Answered, on the card or on the "Detail peta" page: a later finding is a new question.
        once.levels.retainAll { it == stutter.asking }
        val from = stutter.asking?.takeIf { ride == RideStatus.IDLE && it in levels }
        from?.let(MapStutterRule::lighterThan)?.let { MapStutterOffer(from, it) }
    }.distinctUntilChanged()
}
