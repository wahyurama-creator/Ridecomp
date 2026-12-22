package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.ReminderConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.sun.SunCalculator
import com.ridecomp.core.model.RideEventType

/**
 * One-shot "turn your lights on" alert (T21.3, 12-FEATURE-SPECS): fires at most once per ride, when
 * either [minutesBefore] minutes before sunset, any time after it, or before that day's sunrise (still
 * dark from the night before). Off by default; needs a GPS fix to know the sun's position, so it stays
 * silent without one (e.g. indoor rides).
 */
public class LightReminder(private val isEnabled: Boolean, private val minutesBefore: Int) {
    private var hasFired: Boolean = false

    /** Seeds "already shown" after a crash/kill recovery, so it is not shown a second time this ride. */
    public fun restore(hasAlreadyFired: Boolean) {
        hasFired = hasAlreadyFired
    }

    /** Called once per second; true the one time the alert is due. */
    @Suppress("ReturnCount") // Early-out: disabled/fired, then no fix, then the real check.
    public fun onTick(nowMs: Long, latDeg: Double?, lonDeg: Double?): Boolean {
        if (!isEnabled || hasFired) return false
        if (latDeg == null || lonDeg == null) return false
        val isDue = isDue(nowMs, latDeg, lonDeg)
        if (isDue) hasFired = true
        return isDue
    }

    private fun isDue(nowMs: Long, latDeg: Double, lonDeg: Double): Boolean {
        // SunCalculator wants the local calendar date at this longitude (its own KDoc), not the UTC date.
        val today = SunCalculator.localDateAt(nowMs, lonDeg)
        val sunsetMs = SunCalculator.sunsetUtc(latDeg, lonDeg, today)?.toInstant()?.toEpochMilli()
        val approachingOrPastSunset = sunsetMs != null &&
            (sunsetMs - nowMs) / Units.MS_PER_MINUTE.toDouble() <= minutesBefore
        val sunriseMs = SunCalculator.sunriseUtc(latDeg, lonDeg, today)?.toInstant()?.toEpochMilli()
        val stillDarkFromLastNight = sunriseMs != null && nowMs < sunriseMs
        return approachingOrPastSunset || stillDarkFromLastNight
    }
}

/**
 * The recorder side of [LightReminder]: shows once, auto-dismisses, and can be acknowledged early. A
 * scheduled drink/eat reminder sharing the banner slot only hides it ([yieldSlot]) rather than losing it,
 * so a rider who never saw it still gets it once that slot frees up (T21.3).
 */
public class LightReminderGate(isEnabled: Boolean, minutesBefore: Int) {
    private val reminder = LightReminder(isEnabled, minutesBefore)
    private var isPending: Boolean = false
    private var shownAtMs: Long? = null

    public val active: ActiveReminder?
        get() = shownAtMs?.let { ActiveReminder(ReminderType.LIGHT, it) }

    /** Returns the event to log, the one time the alert first appears. Call only while nothing else owns the slot. */
    @Suppress("ReturnCount") // Early-out: still pending (and maybe just auto-dismissed), then not yet due.
    public fun onTick(nowMs: Long, latDeg: Double?, lonDeg: Double?): RideEventType? {
        if (isPending) {
            if (shownAtMs == null) shownAtMs = nowMs
            if (nowMs - requireNotNull(shownAtMs) >= ReminderConfig.AUTO_DISMISS_MS) dismiss()
            return null
        }
        if (!reminder.onTick(nowMs, latDeg, lonDeg)) return null
        isPending = true
        shownAtMs = nowMs
        return RideEventType.REMINDER_LIGHT
    }

    /** A scheduled reminder took the slot: hide the banner, but keep the alert pending for its turn later. */
    public fun yieldSlot() {
        shownAtMs = null
    }

    /** True when dismissed by the user (vs. already gone or never shown). */
    public fun acknowledge(): Boolean {
        val wasPending = isPending
        dismiss()
        return wasPending
    }

    /** After a crash/kill recovery: not shown again this ride if it already was (03-ARCH §4.5). */
    public fun restore(hasAlreadyFired: Boolean) {
        reminder.restore(hasAlreadyFired)
    }

    private fun dismiss() {
        isPending = false
        shownAtMs = null
    }
}
