package com.ridecomp.platform.service

import com.ridecomp.core.engine.recording.ForecastRequest
import com.ridecomp.core.engine.recording.RecordingSession
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Asks for the forecast beside the ride when the recorder wants one (T26.2, D-248): one request at a time, ended by
 * [cancel] together with the GPS. [whileActive] runs its block only if the session is still the current one.
 */
internal class RideWeatherLoader(
    private val deps: RecordingDependencies,
    private val whileActive: suspend (RecordingSession, (RecordingSession) -> Unit) -> Unit,
) {
    private var job: Job? = null

    fun load(scope: CoroutineScope, target: RecordingSession, request: ForecastRequest) {
        if (job?.isActive == true) return
        job = scope.launch {
            runCatchingCancellable {
                deps.getRideForecast(request)?.let { forecast ->
                    whileActive(target) { it.onForecast(forecast, deps.clock.nowMs()) }
                }
            }.onFailure { error -> deps.logger.error(TAG, error) { "Forecast not loaded; riding without it" } }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val TAG = "RideWeatherLoader"
    }
}
