package com.ridecomp.app.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.config.MapStutterConfig
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapFrameMeter
import com.ridecomp.core.engine.map.MapStutterMeter
import com.ridecomp.core.engine.map.MapStutterOffer
import com.ridecomp.core.source.Logger
import com.ridecomp.core.usecase.KeepMapDetailUseCase
import com.ridecomp.core.usecase.ObserveMapStutterOfferUseCase
import com.ridecomp.core.usecase.OfferedOnce
import com.ridecomp.core.usecase.ReportMapStutterUseCase
import com.ridecomp.core.usecase.SetMapDetailUseCase
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.map.MapLabelLevel
import com.ridecomp.ui.map.MapMotionListener
import com.ridecomp.ui.map.MapMotionWatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Watches how smoothly the maps move and offers a lighter level when one stutters (T27.7). In `:app`, because the maps
 * do not know `:core` (D-06). Holds no map: each map holds its listener and lets go of it.
 */
class MapStutterViewModel(
    observeOffer: ObserveMapStutterOfferUseCase,
    private val report: ReportMapStutterUseCase,
    private val setDetail: SetMapDetailUseCase,
    private val keepDetail: KeepMapDetailUseCase,
    private val once: OfferedOnce,
    private val logger: Logger,
) : ViewModel(),
    MapMotionWatch {
    private val meter = MapStutterMeter()

    /** The levels of the maps on screen now. */
    private val shown = MutableStateFlow(emptyList<MapDetail>())

    /** The level of the card on screen: that card stays until it is answered or its map closes. */
    private var onScreen: MapDetail? = null

    /** Forgotten at once when nobody looks: an old offer must not flash up over a ride started meanwhile. */
    val offer: StateFlow<MapStutterOffer?> = observeOffer(shown).map(::notYetShown).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
        null,
    )

    override val settleMs: Long = MapStutterConfig.SETTLE_MS

    override fun onShown(level: MapLabelLevel): MapMotionListener {
        val detail = level.toDetail()
        shown.update { it + detail }
        val frames = MapFrameMeter { motion -> if (meter.add(detail, motion)) store { report(detail) } }
        return object : MapMotionListener {
            override fun onMoveStarted() = frames.moveStarted()

            override fun onFrame(atNanos: Long) = frames.frameDrawn(atNanos)

            override fun onMoveEnded() = frames.moveEnded()

            override fun onHidden() = shown.update { it - detail }
        }
    }

    private fun notYetShown(offer: MapStutterOffer?): MapStutterOffer? {
        if (offer == null) onScreen = null
        return offer?.takeIf { it.from == onScreen || it.from !in once.levels }
    }

    /** The card is really on screen, so an offer held back by a ride does not count. */
    fun onOfferShown(offer: MapStutterOffer) {
        once.levels += offer.from
        onScreen = offer.from
    }

    /** Saved as the rider's own choice, so automatic goes off; the open map follows the setting. */
    fun onSwitch(offer: MapStutterOffer) = store { setDetail(MapDetailChoice.of(offer.to)) }

    fun onKeep(offer: MapStutterOffer) = store { keepDetail(offer.from) }

    private fun store(action: suspend () -> Unit) {
        viewModelScope.launch {
            runCatchingCancellable { action() }.onFailure { logger.error(TAG, it) { "Map stutter not saved" } }
        }
    }

    private companion object {
        const val TAG = "MapStutter"
    }
}
