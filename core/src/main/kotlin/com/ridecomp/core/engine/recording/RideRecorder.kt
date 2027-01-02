package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.AdaptiveGpsConfig
import com.ridecomp.core.config.AutoPauseConfig
import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.geo.GpsRejection
import com.ridecomp.core.engine.ghost.Ghost
import com.ridecomp.core.engine.ghost.GhostFollower
import com.ridecomp.core.engine.ghost.GhostStatus
import com.ridecomp.core.engine.ghost.RouteTimeline
import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.metrics.ClimbRate
import com.ridecomp.core.engine.metrics.ElevationSnapshot
import com.ridecomp.core.engine.metrics.ElevationTracker
import com.ridecomp.core.engine.route.RouteClimb
import com.ridecomp.core.engine.route.RouteFollower
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.engine.route.RouteTurn
import com.ridecomp.core.engine.safety.IncidentState
import com.ridecomp.core.engine.segments.LiveSegment
import com.ridecomp.core.engine.segments.LiveSegmentFollower
import com.ridecomp.core.engine.segments.LiveSegmentState
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.engine.sensors.SensorSnapshot
import com.ridecomp.core.engine.sensors.WheelSizeCheck
import com.ridecomp.core.engine.training.TargetStatus
import com.ridecomp.core.engine.training.WorkoutCue
import com.ridecomp.core.engine.training.WorkoutGuide
import com.ridecomp.core.engine.training.WorkoutStatus
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.model.BatteryMode
import com.ridecomp.core.model.Lap
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.Workout
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.map

/** User actions on a ride. */
public enum class RideAction {
    START,
    PAUSE,
    RESUME,
    LAP,
    FINISH,
    SAVE,
    DISCARD,
    ACK_REMINDER,
    SNOOZE_REMINDER,

    /** "Continue" on the "Finish ride?" prompt: hide it and keep waiting for movement. */
    KEEP_RIDING,

    /** Closes the notice about saved sensors that did not connect, for the rest of the ride (T38.3f). */
    DISMISS_MISSING_SENSORS,
}

/** Everything the ride screen and notification show, refreshed at most once per second. */
public data class LiveRide(
    val status: RideStatus = RideStatus.IDLE,
    val nowMs: Long = 0,
    val startedAtMs: Long? = null,
    val elapsedMs: Long = 0,
    val movingMs: Long = 0,
    val distanceM: Double = 0.0,
    val speedMps: Double? = null,
    val avgSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val elevation: ElevationSnapshot = ElevationSnapshot(null, 0.0, 0.0, null),
    val lap: LapStatus? = null,
    val hasGpsFix: Boolean = false,
    val gpsAccuracyM: Double? = null,
    val batteryMode: BatteryMode = BatteryMode.NORMAL,
    /** Last phone battery reading (status strip, 13-UI-SCREENS §2); null before the first one. */
    val phoneBatteryPercent: Int? = null,
    /** GPS interval while riding, slower than 1 s when the battery would not last (T28.0). */
    val gpsIntervalMs: Long = GpsConfig.INTERVAL_MS,
    /** The interval changed moments ago: announce it. */
    val isGpsIntervalNew: Boolean = false,
    /** Start of the current manual or auto pause ("diam 1:42", 13-UI-SCREENS #14). */
    val pausedSinceMs: Long? = null,
    val reminder: ActiveReminder? = null,
    val isIdlePromptVisible: Boolean = false,
    /** Heart rate, cadence, power, estimates and sensor states (Phase 2). */
    val sensors: LiveSensors = LiveSensors(),
    /** Saved sensors that never connected, shown until they do or the rider closes the notice (T38.3f). */
    val missingSensors: List<SensorKind> = emptyList(),
    /** Why [missingSensors] cannot connect at all; set by the recording service. */
    val isBluetoothOff: Boolean = false,
    /** False for an Indoor ride: GPS state is not shown (12-FEATURE-SPECS §4). */
    val isGpsEnabled: Boolean = true,
    val profileId: Long? = null,
    /** Incident countdown / alert state, merged in by the recording service (T2.16). */
    val incident: IncidentState = IncidentState.None,
    /** Followed route (T3.6), null without a route or before the first fix. */
    val route: RouteProgress? = null,
    /** Live personal segment (T4.3); null without segments nearby. */
    val segment: LiveSegmentState? = null,
    /** Current position for the breadcrumb page (fresh fix only); stays in memory, never logged. */
    val latDeg: Double? = null,
    val lonDeg: Double? = null,
    val routeId: Long? = null,
    /** Today's planned session against the ride (T7.4b); set by the recording service, null without one. */
    val target: TargetStatus? = null,
    /** The workout this ride follows (T23.3a); null without one. */
    val workout: WorkoutStatus? = null,
    /** Race against an earlier ride on this route (T29.1a); null without one. */
    val ghost: GhostStatus? = null,
    /** A saved ride goes on (T37.3): it cannot be discarded, that would delete its old part too. */
    val isReopened: Boolean = false,
    /** The wheel circumference GPS measured, when it clearly differs from the one of the bike (T38.5). */
    val suggestedWheelMm: Int? = null,
)

/** Ride facts that do not change during the ride. */
public data class RideContext(
    val profileId: Long? = null,
    val isGpsEnabled: Boolean = true,
    val routeId: Long? = null,
    /** Points of the followed route; tracking starts when there are at least two. */
    val routePoints: List<RoutePoint> = emptyList(),
    val routeClimbs: List<RouteClimb> = emptyList(),
    val routeTurns: List<RouteTurn> = emptyList(),
    /** Personal segments with their records, for live segments (T4.3). */
    val segments: List<LiveSegment> = emptyList(),
    /** Workout to lead the rider through (T23.3a). */
    val workout: Workout? = null,
    /** See [LiveRide.isReopened]. */
    val isReopened: Boolean = false,
)

/**
 * The record of one second. [isHeld]: it repeats the last position of a slow GPS; the next fix tells where it was
 * ridden ([SampleSpreader]).
 */
public data class RecordedSecond(val sample: RideSample, val isHeld: Boolean = false)

/** Result of a tick or an action: new state plus what must be persisted. */
public data class RecorderOutput(
    val live: LiveRide,
    val events: List<RideEvent> = emptyList(),
    val laps: List<Lap> = emptyList(),
    /** Seconds to store, in order; usually the one of this tick while the timer runs. */
    val seconds: List<RecordedSecond> = emptyList(),
    val batteryChange: BatteryModeChange? = null,
    val workoutCue: WorkoutCue? = null,
    /** A lap saved before whose moving time auto-pause changed: save it again, it is not a new lap. */
    val correctedLap: Lap? = null,
    /** Set when a forecast is wanted (T26.2), see [RideRecorder.onForecast]. */
    val forecastRequest: ForecastRequest? = null,
)

/**
 * The recording pipeline (03-ARCHITECTURE §4, ARCH-08): pure domain logic driven by the
 * RecordingService. Inputs arrive through [onLocation]/[onAltitude]/[onBattery]; [tick] is called once
 * per second and produces one record per second (SampleMerger, §4.3) plus events and laps.
 *
 * Not thread-safe by design: confine to one coroutine (CONC-01).
 */
// RULE-EXCEPTION: already past detekt's LargeClass threshold before T21.3; this class aggregates every
// ride concern by design (03-ARCHITECTURE §4). Splitting it is a dedicated refactor, out of this task's
// scope — approved by the owner, tracked as technical debt (D-186, docs/phase/phase21-ride-assist/
// T21.3-pengingat-lampu/BUGS.md).
@Suppress("LargeClass")
public class RideRecorder(
    settings: RideSettings,
    private val altitudeSource: AltitudeSource,
    profile: RiderProfile = RiderProfile(),
    ageYears: Int? = null,
    private val context: RideContext = RideContext(),
) {
    private val route = RouteFollower(context.routePoints, context.routeClimbs, context.routeTurns)
    private val metrics = RideMetricsAccumulator(route.alongRoute)
    private val segments = LiveSegmentFollower(context.segments)
    private val ghost = GhostFollower()
    private val sensors = SensorRideMetrics(profile, ageYears)
    private val wheelSize = WheelSizeCheck(profile.wheelCircumferenceMm)
    private var sensorSnapshot = SensorSnapshot()
    private val missingSensors = MissingSensors()
    private val elevation = ElevationTracker(altitudeSource)
    private val climbRate = ClimbRate()
    private val workout = context.workout?.let { WorkoutGuide(it) }
    private val laps = LapTracker(settings.autoLapM) { workout?.isActive == true }
    private val autoPause = AutoPauseDetector(
        AutoPauseSettings(
            isEnabled = settings.isAutoPauseEnabled,
            speedThresholdMps = settings.autoPauseSpeedMps,
            delayS = settings.autoPauseDelayS,
            idlePromptMin = settings.idlePromptMin,
        ),
    )
    private val reminders = RideReminders(
        mapOf(ReminderType.DRINK to settings.drinkIntervalMin, ReminderType.EAT to settings.eatIntervalMin),
        reminderDistanceBasesM(settings),
        settings.isLightReminderEnabled,
        settings.lightReminderMinutesBefore,
        settings.isWeatherEnabled,
    )
    private var forecastRequest: ForecastRequest? = null
    private val battery = BatteryModePolicy(settings.isBatterySaverEnabled)
    private val adaptiveGps = AdaptiveGpsPolicy(
        targetHours = settings.longRideHours.takeIf { context.isGpsEnabled },
        isFollowingRoute = context.routePoints.isNotEmpty(),
    )
    private var gpsIntervalChangedAtMs: Long? = null

    /** False in the seconds between two fixes of a slow GPS: the old position says nothing new then (T28.0). */
    private var isPositionNew = true
    private var usedFixTimeMs: Long? = null
    private val pendingEvents = mutableListOf<RideEvent>()
    private val openSeconds = OpenSeconds()
    private val recordedSeconds = mutableListOf<RecordedSecond>()

    /** When the rider set off again, before the automatic resume is confirmed. */
    private var setOffMs: Long? = null
    private var pendingBatteryChange: BatteryModeChange? = null
    private var status = RideStatus.IDLE
    private var startedAtMs: Long? = null
    private var lastTickMs: Long? = null
    private var lastSampleSecond = Long.MIN_VALUE
    private var latestAltitudeM: Double? = null
    private var latestAltitudeTimeMs: Long? = null
    private var isIdlePromptDismissed = false
    private var correctedLap: Lap? = null

    private var pausedSinceMs: Long? = null
    private var phoneBatteryPercent: Int? = null
    private val idlePromptMs: Long = settings.idlePromptMin * Units.MS_PER_MINUTE
    private val resumeSpeedMps: Double = settings.autoPauseSpeedMps + AutoPauseConfig.RESUME_HYSTERESIS_MPS

    public val currentStatus: RideStatus get() = status

    /**
     * GPS interval to request now (BAT-03): 1 Hz while riding, or slower on a long ride (T28.0); 5 s after a manual
     * pause > 10 min or while auto-paused past the idle prompt time. Raised again on resume.
     */
    public fun desiredGpsIntervalMs(nowMs: Long): Long {
        val pausedForMs = pausedSinceMs?.let { nowMs - it } ?: 0L
        val isLongPause = when (status) {
            RideStatus.PAUSED -> pausedForMs >= GpsConfig.LOW_POWER_AFTER_PAUSE_MS
            RideStatus.AUTO_PAUSED -> pausedForMs >= idlePromptMs
            RideStatus.IDLE, RideStatus.RECORDING, RideStatus.FINISHED -> false
        }
        return if (isLongPause) GpsConfig.LOW_POWER_INTERVAL_MS else adaptiveGps.intervalMs
    }

    /**
     * Continues a ride interrupted by a crash/kill from its checkpoint, as [resumeAs] (03-ARCH §4.5). The
     * running lap starts where the last saved lap ended ([RecoveredTotals.lapStart]), not at the recovery.
     */
    public fun restore(
        startedAtMs: Long,
        totals: RecoveredTotals,
        resumeAs: RideStatus,
        nowMs: Long,
        logged: Set<RideEventType> = emptySet(),
    ) {
        this.startedAtMs = startedAtMs
        metrics.restore(totals)
        elevation.restore(totals.ascentM, totals.descentM)
        reminders.restore(totals.movingMs, totals.distanceM, logged)
        laps.start(totals.lapStart ?: progress(nowMs), startIndex = totals.lapIndex)
        workout?.restore(totals.lapIndex)
        status = resumeAs
        pausedSinceMs = nowMs.takeIf { resumeAs == RideStatus.PAUSED || resumeAs == RideStatus.AUTO_PAUSED }
        lastTickMs = nowMs
        pendingEvents += RideEvent(nowMs, RideEventType.GAP)
    }

    /** After [restore]: one stored second, so sensor totals and the running lap include it. */
    public fun replay(sample: RideSample, lapStartMs: Long) {
        sensors.restoreSecond(sample)
        if (sample.timeMs >= lapStartMs) laps.replaySecond(sample)
    }

    /** Sets the earlier ride to race, once it is read; [own] is this ride before a recovery (T29.1a). */
    public fun attachGhost(ghost: Ghost, own: RouteTimeline?) {
        this.ghost.attach(ghost, own)
    }

    /** Sets how the record of a segment was ridden, once it is read (T29.3). */
    public fun attachSegmentPace(segmentId: Long, pace: RouteTimeline) {
        segments.attachPace(segmentId, pace)
    }

    /** New GPS fix; returns why it was dropped, if it was (ERR-04). */
    public fun onLocation(fix: LocationFix): GpsRejection? =
        metrics.onFix(fix, elevation.isRising) { countingMode(it ?: metrics.currentSpeedMps(fix.timeMs)) }

    /** New sensor data from the BLE layer; connection changes are logged as events (T2.9). */
    public fun onSensor(reading: SensorReading) {
        sensors.onReading(reading)
        if (reading is SensorReading.Connection && startedAtMs != null) {
            val type = if (reading.isConnected) RideEventType.SENSOR_BACK else RideEventType.SENSOR_LOST
            pendingEvents += RideEvent(reading.receivedAtMs, type)
        }
    }

    /** The saved sensors, from the moment the BLE layer starts looking for them (T38.3f). */
    public fun expectSensors(sensors: List<SavedSensor>, nowMs: Long): Unit =
        // A smart trainer stays at home on an outdoor ride.
        missingSensors.expect(
            sensors.filter { !it.isTrainer || !context.isGpsEnabled }.flatMap { it.kinds }.toSet(),
            nowMs,
        )

    /** The forecast asked for with [RecorderOutput.forecastRequest]; the ride goes on without it. */
    public fun onForecast(forecast: WeatherForecast, nowMs: Long): Unit = reminders.rain.onForecast(forecast, nowMs)

    /** New barometric altitude (already converted from pressure). */
    public fun onAltitude(altitudeM: Double, timeMs: Long) {
        latestAltitudeM = altitudeM
        latestAltitudeTimeMs = timeMs
        climbRate.add(altitudeM, timeMs)
    }

    /** New battery reading (≤ every 30 s). The change is reported with the next tick. */
    public fun onBattery(batteryStatus: BatteryStatus, nowMs: Long) {
        phoneBatteryPercent = batteryStatus.percent
        battery.update(batteryStatus)?.let { change ->
            pendingBatteryChange = change
            if (startedAtMs != null) change.event?.let { pendingEvents += RideEvent(nowMs, it) }
        }
        val isOnBreak = pausedSinceMs?.let { nowMs - it >= AdaptiveGpsConfig.LONG_BREAK_MS } == true
        if (startedAtMs != null && adaptiveGps.update(batteryStatus, elapsedMs(nowMs), nowMs, isOnBreak)) {
            metrics.fixIntervalMs = adaptiveGps.intervalMs
            gpsIntervalChangedAtMs = nowMs
            pendingEvents += RideEvent(nowMs, RideEventType.GPS_RATE_CHANGED)
        }
    }

    /** Applies a user action. Invalid actions (e.g. finish while recording) are rejected, not thrown. */
    public fun handle(action: RideAction, nowMs: Long): Outcome<RecorderOutput, InvalidRideCommand> {
        val closed = mutableListOf<Lap>()
        val command = STATUS_COMMANDS[action]
        // Pausing by hand ends the wait: until now the ride went on, or it had not started again.
        if (command == RideCommand.PAUSE && status == RideStatus.RECORDING) openSeconds.ridden().forEach(::count)
        if (command == RideCommand.PAUSE && status == RideStatus.AUTO_PAUSED) discardSetOff()
        val result: Outcome<Unit, InvalidRideCommand> = when {
            command == null -> Outcome.Success(handleInRideAction(action, nowMs, closed))
            command == RideCommand.DISCARD && context.isReopened -> InvalidRideCommand(status, command).asFailure()
            else -> transition(command, nowMs, closed)
        }
        return result.map {
            RecorderOutput(live(nowMs), drainEvents(), closed.toList(), drainSeconds(), workoutCue = workout?.takeCue())
        }
    }

    /** Actions that do not change the ride status. */
    private fun handleInRideAction(action: RideAction, nowMs: Long, closed: MutableList<Lap>) {
        when (action) {
            RideAction.LAP -> laps.manualLap(progress(nowMs))?.let {
                closed += it
                pendingEvents += RideEvent(nowMs, RideEventType.LAP)
                workout?.onManualLap()
            }
            RideAction.ACK_REMINDER ->
                if (reminders.acknowledge(metrics.movingMs, metrics.distanceM)) {
                    pendingEvents += RideEvent(nowMs, RideEventType.REMINDER_ACK)
                }
            RideAction.SNOOZE_REMINDER -> reminders.snooze(metrics.movingMs, metrics.distanceM)
            RideAction.KEEP_RIDING -> isIdlePromptDismissed = true
            RideAction.DISMISS_MISSING_SENSORS -> missingSensors.dismiss()
            RideAction.START, RideAction.PAUSE, RideAction.RESUME, RideAction.FINISH, RideAction.SAVE,
            RideAction.DISCARD,
            -> Unit
        }
    }

    /** One pipeline step; call once per second while a ride exists. */
    public fun tick(nowMs: Long): RecorderOutput {
        val closed = mutableListOf<Lap>()
        val interval = lastTickMs?.let { nowMs - it } ?: 0L
        sensorSnapshot = sensors.snapshot(nowMs)
        sensors.onSecond(sensorSnapshot)
        metrics.updateWheel(sensorSnapshot.wheelSpeedMps, sensorSnapshot.wheelCount)
        val mode = countingMode(metrics.momentarySpeedMps(nowMs))
        val isGap = metrics.onTickInterval(interval, mode)
        if (status == RideStatus.AUTO_PAUSED) followSetOff(mode, if (isGap) nowMs else nowMs - interval)
        if (isGap && RideStateMachine.isActive(status)) pendingEvents += RideEvent(nowMs, RideEventType.GAP)
        lastTickMs = nowMs
        followFix()
        if (isPositionNew || metrics.isWheelSpeed) evaluateAutoPause(nowMs)
        updateGuidance(nowMs)
        val elevationSnapshot = updateElevation(nowMs)
        val seconds = if (isGap) 1.0 else interval.toDouble() / Units.MS_PER_SECOND
        takeSecond(nowMs, elevationSnapshot, mode, seconds)
        if (status == RideStatus.RECORDING) {
            closeDueLap(nowMs)?.let {
                closed += it
                pendingEvents += RideEvent(nowMs, RideEventType.LAP)
            }
        }
        if (RideStateMachine.isActive(status)) updateReminders(nowMs)
        return tickOutput(nowMs, closed.toList())
    }

    private fun followFix() {
        val fix = metrics.latestFix
        isPositionNew = !metrics.isSlowGps || fix?.timeMs != usedFixTimeMs
        if (fix != null && fix.timeMs != usedFixTimeMs) wheelSize.add(fix, sensorSnapshot.wheelCount)
        usedFixTimeMs = fix?.timeMs
    }

    /** During an automatic pause: remembers since when the rider moves again, or that it was a false start. */
    private fun followSetOff(mode: CountingMode, sinceMs: Long) {
        if (mode == CountingMode.TENTATIVE) {
            setOffMs = setOffMs ?: sinceMs
        } else {
            discardSetOff()
        }
    }

    private fun discardSetOff() {
        metrics.discardTentative()
        openSeconds.drop()
        setOffMs = null
    }

    /** While recording a second counts at once, unless it may be the start of a pause; setting off it has to wait. */
    private fun takeSecond(nowMs: Long, elevation: ElevationSnapshot, mode: CountingMode, seconds: Double) {
        val isRiding = status == RideStatus.RECORDING
        if (!isRiding && (status != RideStatus.AUTO_PAUSED || mode != CountingMode.TENTATIVE)) return
        val overdue = openSeconds.add(openSecond(nowMs, elevation, seconds))
        if (!isRiding) return
        overdue?.let(::count)
        openSeconds.ridden(untilMs = autoPause.slowSinceMs ?: nowMs).forEach(::count)
    }

    private fun openSecond(nowMs: Long, elevation: ElevationSnapshot, seconds: Double): OpenSecond {
        val speed = metrics.currentSpeedMps(nowMs)
        // Without a barometer the calmer grade of the screen: GPS heights jump too much for a climb rate.
        val grade = climbRate.gradePercent(nowMs, speed)?.times(this.elevation.barometerScale) ?: elevation.gradePercent
        val values = sensors.measure(sensorSnapshot, speed, grade, elevation.altitudeM, seconds)
        val record = buildSample(nowMs, elevation, values)?.let { RecordedSecond(it, isHeld = !isPositionNew) }
        return OpenSecond(nowMs, values, record)
    }

    /** This second was ridden: it goes into the averages, the lap and the stored ride. */
    private fun count(second: OpenSecond) {
        sensors.add(second.sensors)
        second.sensors.run { laps.onSensorSecond(heartRateBpm, cadenceRpm, powerW) }
        second.record?.let(recordedSeconds::add)
    }

    private fun updateReminders(nowMs: Long) {
        val fix = metrics.latestFix?.takeIf { metrics.isFixFresh(nowMs) }
        val isRiding = status == RideStatus.RECORDING
        // Before the reminders: a forecast that needs a newer one is not used until that was tried.
        forecastRequest = fix?.takeIf { isRiding }
            ?.let { reminders.rain.request(nowMs, WeatherArea.of(it.latDeg, it.lonDeg), phoneBatteryPercent) }
        reminders.onTick(nowMs, metrics.movingMs, metrics.distanceM, fix?.latDeg, fix?.lonDeg, isRiding)
            ?.let { pendingEvents += RideEvent(nowMs, it) }
    }

    /** Hands over everything this second produced, once. */
    private fun tickOutput(nowMs: Long, closed: List<Lap>) = RecorderOutput(
        live = live(nowMs),
        events = drainEvents(),
        laps = closed,
        seconds = drainSeconds(),
        batteryChange = pendingBatteryChange,
        workoutCue = workout?.takeCue(),
        correctedLap = correctedLap,
        forecastRequest = forecastRequest,
    ).also {
        forecastRequest = null
        pendingBatteryChange = null
        correctedLap = null
    }

    /** The auto lap or the workout step that ends this second (never both, see [LapTracker]). */
    private fun closeDueLap(nowMs: Long): Lap? {
        val now = progress(nowMs)
        val speed = metrics.currentSpeedMps(nowMs)
        val autoLap = laps.onTick(now, metrics.peakSpeedMps(nowMs))
        return autoLap ?: workout?.onSecond(now, laps.status(now), speed)?.let(laps::closeStep)
    }

    /** Route following, live segments and the ghost, from the fresh fix while riding. */
    private fun updateGuidance(nowMs: Long) {
        val isRiding = status == RideStatus.RECORDING || status == RideStatus.AUTO_PAUSED
        val freshFix = metrics.latestFix?.takeIf { isPositionNew && metrics.isFixFresh(nowMs) }
        val speed = metrics.currentSpeedMps(nowMs) ?: 0.0
        route.onSecond(isRiding, freshFix, nowMs, speed, metrics.averageSpeedMps())?.let {
            pendingEvents += RideEvent(nowMs, it)
        }
        segments.onSecond(isRiding, freshFix?.latDeg, freshFix?.lonDeg, nowMs)
        ghost.onSecond(isRiding, route.progress.takeIf { freshFix != null }, metrics.movingMs)
    }

    /** Totals for the activity checkpoint and the saved ride. */
    public fun totals(nowMs: Long): RideTotals {
        val elevationSnapshot = elevation.snapshot()
        return sensors.totals(
            RideTotals(
                elapsedS = elapsedMs(nowMs) / Units.MS_PER_SECOND,
                movingS = metrics.movingMs / Units.MS_PER_SECOND,
                distanceM = metrics.distanceM,
                ascentM = elevationSnapshot.ascentM,
                descentM = elevationSnapshot.descentM,
                avgSpeedMps = metrics.averageSpeedMps(),
                maxSpeedMps = metrics.maxSpeedMps,
            ),
        )
    }

    private fun transition(
        command: RideCommand,
        nowMs: Long,
        closed: MutableList<Lap>,
    ): Outcome<Unit, InvalidRideCommand> = RideStateMachine.apply(status, command).map { transition ->
        if (command == RideCommand.START) {
            startedAtMs = nowMs
            lastTickMs = nowMs
            laps.start(progress(nowMs))
            workout?.start()
        }
        if (command == RideCommand.FINISH) laps.finish(progress(nowMs))?.let(closed::add)
        if (command == RideCommand.PAUSE || command == RideCommand.RESUME) autoPause.reset()
        if (command == RideCommand.RESUME) metrics.resetGpsHistory()
        val wasPaused = status == RideStatus.PAUSED || status == RideStatus.AUTO_PAUSED
        status = transition.status
        val isPaused = status == RideStatus.PAUSED || status == RideStatus.AUTO_PAUSED
        pausedSinceMs = when {
            !isPaused -> null
            wasPaused -> pausedSinceMs
            else -> nowMs
        }
        transition.event?.let { pendingEvents += RideEvent(nowMs, it) }
    }

    private fun evaluateAutoPause(nowMs: Long) {
        val fix = metrics.latestFix?.takeIf { metrics.isFixFresh(nowMs) }
        val motion = MotionSample(
            timeMs = nowMs,
            speedMps = metrics.currentSpeedMps(nowMs),
            latDeg = fix?.latDeg,
            lonDeg = fix?.lonDeg,
            accuracyM = fix?.accuracyM,
            isFromWheelSensor = metrics.isWheelSpeed,
            momentarySpeedMps = metrics.momentarySpeedMps(nowMs),
            isRising = elevation.isRising,
        )
        val command = when (status) {
            RideStatus.RECORDING ->
                RideCommand.AUTO_PAUSE.takeIf { autoPause.onRecording(motion) == AutoPauseDecision.PAUSE }
            RideStatus.AUTO_PAUSED ->
                RideCommand.AUTO_RESUME.takeIf { autoPause.onAutoPaused(motion) == AutoPauseDecision.RESUME }
            RideStatus.IDLE, RideStatus.PAUSED, RideStatus.FINISHED -> null
        }
        when (command) {
            RideCommand.AUTO_PAUSE -> {
                // The rider stopped when the slow period began: the pause starts there, and the delay
                // seconds already counted as moving time are removed (L5: moving time must not grow).
                val stoppedAtMs = autoPause.lastStopStartedAtMs ?: nowMs
                metrics.removeMovingMs(nowMs - stoppedAtMs)
                correctedLap = laps.rewindTo(metrics.movingMs)
                isIdlePromptDismissed = false
                openSeconds.drop()
                setOffMs = null
                transition(command, stoppedAtMs, mutableListOf())
            }
            RideCommand.AUTO_RESUME -> {
                autoPause.creptFrom?.let { countCrept(it, nowMs) } ?: metrics.commitTentative()
                openSeconds.ridden().forEach(::count)
                transition(command, setOffMs ?: nowMs, mutableListOf())
                setOffMs = null
            }
            else -> Unit
        }
    }

    /** The rider went on from [start] so slowly that only the position could tell (T10.28). */
    private fun countCrept(start: LocationFix, nowMs: Long) {
        metrics.addCrept(start, nowMs)
        elevation.countPausedClimb()
        setOffMs = start.timeMs
    }

    /** How the current movement counts: see [CountingMode]. */
    private fun countingMode(speedMps: Double?): CountingMode = when (status) {
        RideStatus.RECORDING -> CountingMode.COUNT
        RideStatus.AUTO_PAUSED ->
            if (speedMps != null && speedMps > resumeSpeedMps) CountingMode.TENTATIVE else CountingMode.NONE
        RideStatus.IDLE, RideStatus.PAUSED, RideStatus.FINISHED -> CountingMode.NONE
    }

    private fun updateElevation(nowMs: Long): ElevationSnapshot {
        val fix = metrics.latestFix?.takeIf { metrics.isFixFresh(nowMs) }
        val barometric = latestAltitudeM?.takeIf { isFresh(latestAltitudeTimeMs, nowMs) }
        return elevation.add(
            // One source per ride (D-148): a GPS altitude in place of a late barometer reading would carry the
            // barometer's calibration offset and count as a climb each time the source switched.
            rawAltitudeM = if (altitudeSource == AltitudeSource.BAROMETER) barometric else fix?.altitudeM,
            gpsAltitudeM = fix?.altitudeM,
            distanceM = metrics.estimatedDistanceM(nowMs),
            isMoving = status == RideStatus.RECORDING,
            latDeg = fix?.latDeg,
        )
    }

    /** SampleMerger: one record per whole second (03-ARCHITECTURE §4.3). */
    private fun buildSample(nowMs: Long, elevation: ElevationSnapshot, sensors: SensorSecond): RideSample? {
        val second = nowMs / Units.MS_PER_SECOND
        if (second <= lastSampleSecond) return null
        lastSampleSecond = second
        val fix = metrics.latestFix?.takeIf { metrics.isFixFresh(nowMs) }
        return RideSample(
            timeMs = second * Units.MS_PER_SECOND,
            latDeg = fix?.latDeg,
            lonDeg = fix?.lonDeg,
            altitudeM = elevation.altitudeM,
            gpsAccuracyM = fix?.accuracyM,
            distanceM = metrics.ridingDistanceM,
            speedMps = metrics.currentSpeedMps(nowMs),
            heartRateBpm = sensors.heartRateBpm,
            cadenceRpm = sensors.cadenceRpm,
            powerW = sensors.powerW,
            estPowerW = sensors.estPowerW,
        )
    }

    private fun live(nowMs: Long): LiveRide {
        val fix = metrics.latestFix?.takeIf { metrics.isFixFresh(nowMs) }
        val ride = LiveRide(
            status = status,
            nowMs = nowMs,
            startedAtMs = startedAtMs,
            elapsedMs = elapsedMs(nowMs),
            movingMs = metrics.movingMs,
            distanceM = metrics.distanceM,
            speedMps = metrics.currentSpeedMps(nowMs),
            avgSpeedMps = metrics.averageSpeedMps(),
            maxSpeedMps = metrics.maxSpeedMps,
            elevation = elevation.snapshot(),
            lap = laps.status(progress(nowMs)),
            hasGpsFix = fix != null,
            gpsAccuracyM = fix?.accuracyM,
            batteryMode = battery.mode,
            phoneBatteryPercent = phoneBatteryPercent,
            gpsIntervalMs = adaptiveGps.intervalMs,
            isGpsIntervalNew = gpsIntervalChangedAtMs?.let { nowMs - it < AdaptiveGpsConfig.NOTICE_MS } == true,
            pausedSinceMs = pausedSinceMs,
            reminder = reminders.active,
            isIdlePromptVisible = isIdlePromptVisible(nowMs),
            sensors = sensors.live(sensorSnapshot),
            missingSensors = missingSensors.at(nowMs, sensorSnapshot),
            isGpsEnabled = context.isGpsEnabled,
            profileId = context.profileId,
            route = route.progress,
            segment = segments.state,
            ghost = ghost.status,
            routeId = context.routeId,
            latDeg = fix?.latDeg,
            lonDeg = fix?.lonDeg,
            isReopened = context.isReopened,
            suggestedWheelMm = wheelSize.suggestedMm,
        )
        return workout?.let { ride.copy(workout = it.status(ride)) } ?: ride
    }

    private fun isIdlePromptVisible(nowMs: Long) =
        status == RideStatus.AUTO_PAUSED && !isIdlePromptDismissed && autoPause.isIdlePromptDue(nowMs)

    private fun progress(nowMs: Long) =
        RideProgress(nowMs, metrics.distanceM, metrics.movingMs, elevation.snapshot().ascentM)

    private fun elapsedMs(nowMs: Long): Long = startedAtMs?.let { nowMs - it } ?: 0L

    private fun isFresh(timeMs: Long?, nowMs: Long): Boolean =
        timeMs != null && nowMs - timeMs <= RecordingConfig.SAMPLE_MAX_AGE_MS

    private fun drainEvents(): List<RideEvent> = pendingEvents.toList().also { pendingEvents.clear() }

    private fun drainSeconds(): List<RecordedSecond> = recordedSeconds.toList().also { recordedSeconds.clear() }

    private companion object {
        /** User actions that are ride status commands. */
        val STATUS_COMMANDS: Map<RideAction, RideCommand> = mapOf(
            RideAction.START to RideCommand.START,
            RideAction.PAUSE to RideCommand.PAUSE,
            RideAction.RESUME to RideCommand.RESUME,
            RideAction.FINISH to RideCommand.FINISH,
            RideAction.SAVE to RideCommand.SAVE,
            RideAction.DISCARD to RideCommand.DISCARD,
        )
    }
}

/** [RideSettings]' km reminder intervals in meters, for [RideReminders] (T21.1). */
private fun reminderDistanceBasesM(settings: RideSettings): Map<ReminderType, Double?> = mapOf(
    ReminderType.DRINK to settings.drinkIntervalKm,
    ReminderType.EAT to settings.eatIntervalKm,
).mapValues { it.value?.let { km -> km * Units.METERS_PER_KM } }
