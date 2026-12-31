package com.ridecomp.core.engine.metrics

import com.ridecomp.core.config.ElevationConfig
import com.ridecomp.core.util.RollingMedian
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The barometer measures climbs well but not the height itself; for GPS it is the other way round (T38.3c). The
 * height follows the mean of the GPS, slowly, because the weather moves the barometer by up to 20 m in a day.
 */
internal class BarometerCalibration {
    private val gpsMedian = RollingMedian(ElevationConfig.GPS_SMOOTHING_WINDOW_S)
    private var seconds = 0

    /** Real meters in one meter of the standard atmosphere: warm air is thinner, so its layers are higher. */
    var scale = 1.0
        private set

    /** What to add to a scaled barometer height to get the height above the sea; null until GPS gave one. */
    var offsetM: Double? = null
        private set

    /** True for the first GPS height: [scale] changed, so earlier heights do not compare with later ones. */
    fun add(gpsAltitudeM: Double, standardM: Double, latDeg: Double?): Boolean {
        val isFirst = seconds == 0
        if (isFirst && latDeg != null) scale = airScale(latDeg)
        seconds++
        gpsMedian.add(gpsAltitudeM - standardM * scale)
        val median = gpsMedian.medianOrNull() ?: return isFirst
        val current = offsetM?.takeIf { seconds > ElevationConfig.GPS_SMOOTHING_WINDOW_S } ?: median
        offsetM = current + (median - current) / min(seconds, ElevationConfig.CALIBRATION_S)
        return isFirst
    }

    /** From the mean yearly temperature at sea level of the latitude; never colder than the standard: rides are not. */
    private fun airScale(latDeg: Double): Double {
        val towardsPole = sin(Math.toRadians(latDeg)).pow(2)
        val temperatureK = ElevationConfig.EQUATOR_TEMPERATURE_K - ElevationConfig.POLE_COOLING_K * towardsPole
        return max(1.0, temperatureK / ElevationConfig.STANDARD_TEMPERATURE_K)
    }
}
