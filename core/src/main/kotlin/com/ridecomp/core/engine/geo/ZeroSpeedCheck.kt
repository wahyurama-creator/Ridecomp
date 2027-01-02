package com.ridecomp.core.engine.geo

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.model.LocationFix

/**
 * Finds a receiver that reports speed 0 while the rider moves (D-278). Its zeros are dropped, so speed and distance
 * come from the positions, as on a phone that reports no speed.
 *
 * Moving is what [SteadyMove] says over [GpsConfig.ZERO_SPEED_WINDOW_MS]. Once a receiver reported a real speed, its
 * zeros are trusted for the rest of the ride.
 *
 * Stateful, holds only the fixes of that window. Confine to one coroutine (CONC-01).
 */
internal class ZeroSpeedCheck {
    private val zeros = SteadyMove(GpsConfig.ZERO_SPEED_WINDOW_MS, GpsConfig.ZERO_SPEED_MIN_MOVE_M)
    private var isWrong = false
    private var hasRealSpeed = false

    /** Where the movement began, only with the fix that revealed it. */
    var movingSince: LocationFix? = null
        private set

    /** [fix], without its speed when that is a wrong 0. */
    fun check(fix: LocationFix): LocationFix {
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
