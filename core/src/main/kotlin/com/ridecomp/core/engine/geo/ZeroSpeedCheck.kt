package com.ridecomp.core.engine.geo

import com.ridecomp.core.config.AutoPauseConfig
import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.model.LocationFix

/**
 * Finds a receiver that reports speed 0 while the rider moves (D-278). Its zeros are dropped, so speed and distance
 * come from the positions, as on a phone that reports no speed.
 *
 * Moving is what [SteadyMove] says over [GpsConfig.ZERO_SPEED_WINDOW_MS]. Once a receiver reported a real speed, its
 * zeros are trusted for the rest of the ride, except on a climb: there some phones report (almost) 0 at walking pace
 * (D-446). Speeds that explain the way until now are right: then the rider has stopped.
 *
 * Stateful, holds only the fixes of that window. Confine to one coroutine (CONC-01).
 */
internal class ZeroSpeedCheck {
    private val zeros = SteadyMove(GpsConfig.ZERO_SPEED_WINDOW_MS, GpsConfig.ZERO_SPEED_MIN_MOVE_M)
    private val lately = SteadyMove(AutoPauseConfig.CREEP_DELAY_MS, AutoPauseConfig.MIN_RESUME_DISPLACEMENT_M)
    private var isWrong = false
    private var hasRealSpeed = false

    /** The position went steadily on in the last half minute, whatever the receiver reports. */
    var isGoingOn = false
        private set

    /** Where the movement began, only with the fix that revealed it. */
    var movingSince: LocationFix? = null
        private set

    /** [fix], without its speed when that is a wrong 0. [isRising]: the barometer says the rider climbs. */
    fun check(fix: LocationFix, isRising: Boolean = false): LocationFix {
        isGoingOn = lately.isMoving(fix)
        val isUnderreported = isGoingOn && !lately.isReported(fix)
        lately.add(fix)
        val checked = checkZeros(fix)
        val isTooSlow = fix.speedMps?.let { it < GpsConfig.STATIONARY_SPEED_MPS } == true
        return if (isTooSlow && isRising && isUnderreported) fix.copy(speedMps = null) else checked
    }

    private fun checkZeros(fix: LocationFix): LocationFix {
        val wasWrong = isWrong
        if (fix.speedMps != null && fix.speedMps > 0) hasRealSpeed = true
        isWrong = fix.speedMps == 0.0 && !hasRealSpeed && zeros.isMoving(fix)
        movingSince = if (isWrong && !wasWrong) zeros.start else null
        // After a real speed or a stop only later movement counts.
        if (fix.speedMps != 0.0 || (wasWrong && !isWrong)) zeros.clear()
        if (fix.speedMps == 0.0) zeros.add(fix)
        return if (isWrong) fix.copy(speedMps = null) else fix
    }
}
