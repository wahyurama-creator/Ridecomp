package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.ReminderConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.model.RideEventType

public enum class ReminderType(public val event: RideEventType) {
    DRINK(RideEventType.REMINDER_DRINK),
    EAT(RideEventType.REMINDER_EAT),

    /** Shown once per ride near/after sunset (T21.3); not scheduled by [ReminderScheduler]. */
    LIGHT(RideEventType.REMINDER_LIGHT),

    /** Shown once per ride when rain is likely soon (T26.2); not scheduled either. */
    RAIN(RideEventType.REMINDER_RAIN),
}

/** One reminder's trigger basis: moving time, or distance ridden (12-FEATURE-SPECS §2, T21.1). */
public sealed interface ReminderBasis {
    public data class Time(public val intervalMs: Long) : ReminderBasis

    public data class Distance(public val intervalM: Double) : ReminderBasis
}

/** The banner currently shown (12-FEATURE-SPECS §2); [rain] only for [ReminderType.RAIN]. */
public data class ActiveReminder(val type: ReminderType, val shownAtMs: Long, val rain: RainAlert? = null)

/** Result of one tick: the banner to show (or null) and the reminder that just appeared, to log/vibrate. */
public data class ReminderTick(val active: ActiveReminder?, val shown: ReminderType?)

/**
 * Drink/eat reminders based on **moving time** or **distance ridden** (they do not run during
 * pauses either way: distance does not accumulate while paused) — computed inside the recording
 * pipeline, no AlarmManager (BAT-05). A type with a non-null entry in [distanceIntervalsM] uses
 * distance; otherwise it falls back to [intervalsMin]; neither set disables it.
 *
 * - "Done" resets the interval; "Snooze" re-reminds after 5 min of moving time (or
 *   [ReminderConfig.SNOOZE_DISTANCE_KM] for a distance-based reminder).
 * - No response: hidden after 10 s, re-reminded after 5 min/snooze distance, at most twice; then
 *   the normal interval continues.
 */
public class ReminderScheduler(
    intervalsMin: Map<ReminderType, Int?>,
    distanceIntervalsM: Map<ReminderType, Double?> = emptyMap(),
) {
    private val bases: Map<ReminderType, ReminderBasis> = ReminderType.entries.mapNotNull { type ->
        val km = distanceIntervalsM[type]
        val minutes = intervalsMin[type]
        val basis = when {
            km != null && km > 0 -> ReminderBasis.Distance(km)
            minutes != null && minutes > 0 -> ReminderBasis.Time(minutes * Units.MS_PER_MINUTE)
            else -> null
        }
        basis?.let { type to it }
    }.toMap()

    private val nextDueMoving: MutableMap<ReminderType, Long> = bases
        .mapNotNull { (type, basis) -> (basis as? ReminderBasis.Time)?.let { type to it.intervalMs } }
        .toMap()
        .toMutableMap()
    private val nextDueDistance: MutableMap<ReminderType, Double> = bases
        .mapNotNull { (type, basis) -> (basis as? ReminderBasis.Distance)?.let { type to it.intervalM } }
        .toMap()
        .toMutableMap()
    private val repeats: MutableMap<ReminderType, Int> = mutableMapOf()
    private var active: ActiveReminder? = null

    /** Restores schedule after recovery: reminders continue relative to the restored totals. */
    public fun restore(movingMs: Long, distanceM: Double = 0.0) {
        bases.forEach { (type, basis) ->
            when (basis) {
                is ReminderBasis.Time -> nextDueMoving[type] = movingMs + basis.intervalMs
                is ReminderBasis.Distance -> nextDueDistance[type] = distanceM + basis.intervalM
            }
        }
    }

    /** Called once per second with wall-clock [nowMs], the ride's moving time and distance so far. */
    public fun onTick(nowMs: Long, movingMs: Long, distanceM: Double = 0.0): ReminderTick {
        val current = active
        if (current != null && nowMs - current.shownAtMs >= ReminderConfig.AUTO_DISMISS_MS) {
            onNoResponse(current.type, movingMs, distanceM)
        }
        val due = if (active == null) firstDue(movingMs, distanceM) else null
        if (due != null) active = ActiveReminder(due, nowMs)
        return ReminderTick(active, due)
    }

    /** "Done": the rider drank/ate; the next reminder comes one full interval later. */
    public fun acknowledge(movingMs: Long, distanceM: Double = 0.0): ReminderType? = active?.type?.also { type ->
        schedule(type, movingMs, distanceM)
        repeats[type] = 0
        active = null
    }

    /** "Snooze 5 min" (or the snooze distance for a distance-based reminder). */
    public fun snooze(movingMs: Long, distanceM: Double = 0.0): ReminderType? = active?.type?.also { type ->
        scheduleSnooze(type, movingMs, distanceM)
        active = null
    }

    private fun onNoResponse(type: ReminderType, movingMs: Long, distanceM: Double) {
        val count = (repeats[type] ?: 0) + 1
        if (count > ReminderConfig.MAX_REPEATS) {
            repeats[type] = 0
            schedule(type, movingMs, distanceM)
        } else {
            repeats[type] = count
            scheduleSnooze(type, movingMs, distanceM)
        }
        active = null
    }

    private fun firstDue(movingMs: Long, distanceM: Double): ReminderType? =
        ReminderType.entries.firstOrNull { type -> isDue(type, movingMs, distanceM) }

    private fun isDue(type: ReminderType, movingMs: Long, distanceM: Double): Boolean = when (bases[type]) {
        is ReminderBasis.Time -> nextDueMoving[type]?.let { movingMs >= it } == true
        is ReminderBasis.Distance -> nextDueDistance[type]?.let { distanceM >= it } == true
        null -> false
    }

    private fun schedule(type: ReminderType, movingMs: Long, distanceM: Double) {
        when (val basis = bases[type]) {
            is ReminderBasis.Time -> nextDueMoving[type] = movingMs + basis.intervalMs
            is ReminderBasis.Distance -> nextDueDistance[type] = distanceM + basis.intervalM
            null -> Unit
        }
    }

    private fun scheduleSnooze(type: ReminderType, movingMs: Long, distanceM: Double) {
        when (bases[type]) {
            is ReminderBasis.Time -> nextDueMoving[type] = movingMs + SNOOZE_MS
            is ReminderBasis.Distance -> nextDueDistance[type] = distanceM + SNOOZE_DISTANCE_M
            null -> Unit
        }
    }

    private companion object {
        const val SNOOZE_MS: Long = ReminderConfig.SNOOZE_MIN * Units.MS_PER_MINUTE
        const val SNOOZE_DISTANCE_M: Double = ReminderConfig.SNOOZE_DISTANCE_KM * Units.METERS_PER_KM
    }
}

/**
 * The recorder side of [ReminderScheduler]: the reminder shown on the ride screen and the events to
 * log, plus the one-shot [LightReminderGate] (T21.3) and [RainWatch] (T26.2) sharing the same banner slot.
 */
public class RideReminders(
    intervalsMin: Map<ReminderType, Int?>,
    distanceIntervalsM: Map<ReminderType, Double?> = emptyMap(),
    isLightReminderEnabled: Boolean = false,
    lightReminderMinutesBefore: Int = ReminderConfig.LIGHT_MINUTES_BEFORE_SUNSET_DEFAULT,
    isRainAlertEnabled: Boolean = false,
) {
    /** Also takes the forecasts and says when one is wanted. */
    public val rain: RainWatch = RainWatch(isRainAlertEnabled)
    private val scheduler = ReminderScheduler(intervalsMin, distanceIntervalsM)
    private val light = LightReminderGate(isLightReminderEnabled, lightReminderMinutesBefore)

    public var active: ActiveReminder? = null
        private set

    /** After a crash/kill recovery: [logged] are the ride's events so far, for the alerts shown once. */
    public fun restore(movingMs: Long, distanceM: Double = 0.0, logged: Set<RideEventType> = emptySet()) {
        scheduler.restore(movingMs, distanceM)
        light.restore(RideEventType.REMINDER_LIGHT in logged)
        rain.restore(RideEventType.REMINDER_RAIN in logged)
    }

    /**
     * The event of a reminder shown this second, if any. A drink/eat reminder owns the one banner slot
     * while it is up (T21.1 behaviour unchanged) and the light alert is hidden for as long as that
     * lasts — including any already shown but not yet dismissed, so it cannot resurface unseen once
     * the drink/eat banner clears. It is only evaluated the rest of the time. Rain comes after both.
     */
    public fun onTick(
        nowMs: Long,
        movingMs: Long,
        distanceM: Double = 0.0,
        latDeg: Double? = null,
        lonDeg: Double? = null,
        isRiding: Boolean = true,
    ): RideEventType? {
        val tick = scheduler.onTick(nowMs, movingMs, distanceM)
        if (tick.active != null) {
            light.yieldSlot()
            rain.yieldSlot()
            active = tick.active
            return tick.shown?.event
        }
        val shown = light.onTick(nowMs, latDeg, lonDeg)
        active = light.active
        if (active != null) rain.yieldSlot()
        return if (active != null) shown else onRainTick(nowMs, latDeg, lonDeg, isRiding)
    }

    private fun onRainTick(nowMs: Long, latDeg: Double?, lonDeg: Double?, isRiding: Boolean): RideEventType? {
        val area = if (latDeg != null && lonDeg != null) WeatherArea.of(latDeg, lonDeg) else null
        val shown = if (isRiding) rain.onTick(nowMs, area) else null
        if (!isRiding) rain.hold(nowMs)
        active = rain.active
        return shown
    }

    /** True when a shown reminder was acknowledged (logged as REMINDER_ACK). */
    public fun acknowledge(movingMs: Long, distanceM: Double = 0.0): Boolean {
        val acknowledgedScheduled = scheduler.acknowledge(movingMs, distanceM) != null
        val acknowledgedLight = !acknowledgedScheduled && light.acknowledge()
        val acknowledgedRain = !acknowledgedScheduled && !acknowledgedLight && rain.acknowledge()
        active = null
        return acknowledgedScheduled || acknowledgedLight || acknowledgedRain
    }

    public fun snooze(movingMs: Long, distanceM: Double = 0.0) {
        scheduler.snooze(movingMs, distanceM)
        light.yieldSlot()
        rain.yieldSlot()
        active = null
    }
}
