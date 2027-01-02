package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.config.AdaptiveGpsConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.ghost.Ghost
import com.ridecomp.core.engine.ghost.RouteTimeline
import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.route.RouteClimb
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteTurn
import com.ridecomp.core.engine.segments.LiveSegment
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.Workout
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.source.IdGenerator
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideNameProvider
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.onSuccess
import com.ridecomp.core.util.runCatchingCancellable

/** Everything that configures one ride. */
public data class RideSetup(
    val settings: RideSettings,
    val altitudeSource: AltitudeSource,
    val profile: RiderProfile = RiderProfile(),
    val ageYears: Int? = null,
    /** Activity profile of this ride (12-FEATURE-SPECS §4); stored on the activity. */
    val profileId: Long? = null,
    /** Bike ridden (T7.3); stored on the activity. */
    val bikeId: Long? = null,
    /** False for Indoor: no GPS, speed and distance from the wheel sensor. */
    val isGpsEnabled: Boolean = true,
    /** Followed route (T3.6); stored on the activity. */
    val routeId: Long? = null,
    val routePoints: List<RoutePoint> = emptyList(),
    val routeClimbs: List<RouteClimb> = emptyList(),
    val routeTurns: List<RouteTurn> = emptyList(),
    /** Personal segments for live segments (T4.3); empty for indoor rides. */
    val segments: List<LiveSegment> = emptyList(),
    /** Workout to follow (T23.3a); a copy is stored on the activity. */
    val workout: Workout? = null,
    /** Earlier ride to race (T29.1a); stored on the activity, read after the start ([RecordingSession.attachGhost]). */
    val ghostActivityId: Long? = null,
)

/** Why a session command could not run. */
public sealed interface SessionError {
    public data object NoActiveRide : SessionError

    public data object AlreadyRecording : SessionError

    public data class Rejected(val reason: InvalidRideCommand) : SessionError
}

/**
 * One ride from start to save/discard: drives [RideRecorder] and persists its output — events and laps
 * immediately, track points in 5 s batches followed by a checkpoint (03-ARCHITECTURE §4.5).
 *
 * Database failures are logged and retried on the next flush; they never stop the recording (STB-08,
 * ERR-04). Confine to one coroutine (CONC-01): the RecordingService calls everything from its scope.
 */
public class RecordingSession(
    private val repository: ActivityRepository,
    private val ids: IdGenerator,
    private val names: RideNameProvider,
    private val logger: Logger,
) {
    private var recorder: RideRecorder? = null
    private val buffer = TrackPointBuffer()
    private val spreader = SampleSpreader()

    /** Id of the ride being recorded, null when none. */
    public var activityId: Long? = null
        private set

    public val status: RideStatus get() = recorder?.currentStatus ?: RideStatus.IDLE

    /** Starts a new ride and creates its activity row. */
    public suspend fun start(setup: RideSetup, nowMs: Long): Outcome<RecorderOutput, SessionError> {
        if (recorder != null) return SessionError.AlreadyRecording.asFailure()
        val newRecorder = setup.newRecorder()
        val output = newRecorder.handle(RideAction.START, nowMs)
        return output.mapErrorToSession().onSuccess { started ->
            recorder = newRecorder
            activityId =
                repository.create(
                    NewActivity(
                        ids.newId(),
                        names.defaultName(nowMs),
                        nowMs,
                        setup.profileId,
                        setup.routeId,
                        setup.bikeId,
                        setup.workout,
                        setup.ghostActivityId,
                    ),
                )
            persist(started, nowMs)
        }
    }

    /** Continues a ride interrupted by a crash/kill, from its last checkpoint (03-ARCHITECTURE §4.5). */
    public suspend fun resume(activity: Activity, setup: RideSetup, resumeAs: RideStatus, nowMs: Long) {
        val restored = setup.newRecorder(activity.isReopened)
        val totals = activity.totals
        val events = repository.getEvents(activity.id)
        // The lap FINISH closed goes on with the ride: its row is replaced when it closes again, and a workout
        // stays in the step it was in.
        val laps = repository.getLaps(activity.id).let { all ->
            val lastEndMs = all.lastOrNull()?.endTimeMs
            val isFinishLap = events.any { it.type == RideEventType.STOP && it.timeMs == lastEndMs }
            if (isFinishLap) all.dropLast(1) else all
        }
        // The running lap began where the saved laps end (their sums), or at the ride start. Laps are saved at
        // once but totals only every few seconds, so never ahead of the totals.
        val lapStart = RideProgress(
            timeMs = laps.lastOrNull()?.endTimeMs ?: activity.startedAtMs,
            distanceM = laps.sumOf { it.distanceM }.coerceAtMost(totals.distanceM),
            movingMs = laps.sumOf { it.movingS }.coerceAtMost(totals.movingS) * Units.MS_PER_SECOND,
            ascentM = laps.sumOf { it.ascentM }.coerceAtMost(totals.ascentM),
        )
        restored.restore(
            startedAtMs = activity.startedAtMs,
            totals = RecoveredTotals(
                distanceM = totals.distanceM,
                movingMs = totals.movingS * Units.MS_PER_SECOND,
                maxSpeedMps = totals.maxSpeedMps,
                ascentM = totals.ascentM,
                descentM = totals.descentM,
                lapIndex = laps.size,
                lapStart = lapStart,
            ),
            resumeAs = resumeAs,
            nowMs = nowMs,
            logged = events.mapTo(mutableSetOf()) { it.type },
        )
        replayStoredSeconds(activity.id, restored, lapStart.timeMs)
        recorder = restored
        activityId = activity.id
    }

    /** Feeds the stored seconds back page by page (bounded memory, MEM-01): sensor totals and the lap. */
    private suspend fun replayStoredSeconds(activityId: Long, recorder: RideRecorder, lapStartMs: Long) {
        var afterMs = Long.MIN_VALUE
        var hasMore = true
        while (hasMore) {
            val page = repository.getSamples(activityId, afterMs, ActivityConfig.TRACK_CHUNK_SIZE)
            page.forEach { recorder.replay(it, lapStartMs) }
            afterMs = page.lastOrNull()?.timeMs ?: afterMs
            hasMore = page.size == ActivityConfig.TRACK_CHUNK_SIZE
        }
    }

    public fun onLocation(fix: LocationFix) {
        recorder?.onLocation(fix)?.let { rejection -> logger.debug(TAG) { "GPS fix dropped: $rejection" } }
    }

    /** Parsed BLE data (heart rate, speed/cadence, power, battery, connection). */
    public fun onSensor(reading: SensorReading) {
        recorder?.onSensor(reading)
    }

    /** The saved sensors the BLE layer looks for from now on (T38.3f). */
    public fun expectSensors(sensors: List<SavedSensor>, nowMs: Long) {
        recorder?.expectSensors(sensors, nowMs)
    }

    public fun onAltitude(altitudeM: Double, timeMs: Long) {
        recorder?.onAltitude(altitudeM, timeMs)
    }

    public fun onBattery(batteryStatus: BatteryStatus, nowMs: Long) {
        recorder?.onBattery(batteryStatus, nowMs)
    }

    /** Sets the ghost once it is read; [own] is this ride before a recovery, null for a new one (T29.1a). */
    public fun attachGhost(ghost: Ghost, own: RouteTimeline?) {
        recorder?.attachGhost(ghost, own)
    }

    /** Newer forecast for the rain alert (T26.2). */
    public fun onForecast(forecast: WeatherForecast, nowMs: Long) {
        recorder?.onForecast(forecast, nowMs)
    }

    /** Sets how the record of a segment was ridden, once it is read (T29.3). */
    public fun attachSegmentPace(segmentId: Long, pace: RouteTimeline) {
        recorder?.attachSegmentPace(segmentId, pace)
    }

    /** GPS interval the service should request now (BAT-03). */
    public fun desiredGpsIntervalMs(nowMs: Long, defaultMs: Long): Long =
        recorder?.desiredGpsIntervalMs(nowMs) ?: defaultMs

    /** One pipeline step (1 Hz). Returns null when no ride is active. */
    public suspend fun tick(nowMs: Long): RecorderOutput? {
        val output = recorder?.tick(nowMs) ?: return null
        persist(output, nowMs)
        return output
    }

    /** Applies a user action and persists the result; SAVE/DISCARD end the session. */
    public suspend fun perform(action: RideAction, nowMs: Long): Outcome<RecorderOutput, SessionError> {
        val active = recorder ?: return SessionError.NoActiveRide.asFailure()
        return active.handle(action, nowMs).mapErrorToSession().onSuccess { output ->
            persist(output, nowMs)
            when (action) {
                RideAction.FINISH -> flush(nowMs)
                RideAction.SAVE -> save(nowMs)
                RideAction.DISCARD -> discard()
                RideAction.START, RideAction.PAUSE, RideAction.RESUME, RideAction.LAP, RideAction.ACK_REMINDER,
                RideAction.SNOOZE_REMINDER, RideAction.KEEP_RIDING, RideAction.DISMISS_MISSING_SENSORS,
                -> Unit
            }
        }
    }

    /**
     * Battery ≤ 5 %: write now so the ride survives the phone dying (12-FEATURE-SPECS §3). With a slow GPS up to
     * [AdaptiveGpsConfig.MAX_HELD_SAMPLES] seconds still wait for a fix and are not included (D-240).
     */
    public suspend fun emergencyCheckpoint(nowMs: Long) {
        // The seconds that still wait for a fix follow with it: stored now they would be a jump in the ride.
        flush(nowMs)
    }

    /**
     * Whether a new session can continue this ride from the database with [resume] (T37.2): it is finished and its
     * last seconds are written, which is tried again here.
     */
    public suspend fun storeFinished(nowMs: Long): Boolean = status == RideStatus.FINISHED && flush(nowMs)

    private suspend fun persist(output: RecorderOutput, nowMs: Long) {
        val id = activityId ?: return
        output.seconds.forEach { spreader.add(it.sample, it.isHeld).forEach(buffer::add) }
        if (output.live.status != RideStatus.RECORDING) spreader.release().forEach(buffer::add)
        if (output.events.isNotEmpty()) safely("events") { repository.appendEvents(id, output.events) }
        val laps = listOfNotNull(output.correctedLap) + output.laps
        laps.forEach { lap -> safely("lap") { repository.saveLap(id, lap) } }
        // The totals go with a lap, so a recovered ride finds both at the same point.
        if (laps.isNotEmpty() || buffer.isFlushDue(nowMs)) flush(nowMs)
    }

    /** Writes pending points then the checkpoint. False on failure: points stay buffered for the next try. */
    private suspend fun flush(nowMs: Long): Boolean {
        val id = activityId
        val active = recorder
        if (id == null || active == null) return false
        val points = buffer.peekAll()
        return safely("flush") {
            if (points.isNotEmpty()) repository.appendSamples(id, points)
            buffer.onFlushed(points.size, nowMs)
            repository.checkpoint(id, active.currentStatus.toActivityStatus(), active.totals(nowMs), nowMs)
        }
    }

    private suspend fun save(nowMs: Long) {
        val id = activityId ?: return
        val active = recorder ?: return
        flush(nowMs)
        val name = repository.get(id)?.name ?: names.defaultName(nowMs)
        safely("finish") { repository.finish(id, name, active.totals(nowMs), nowMs) }
        end()
    }

    private suspend fun discard() {
        activityId?.let { id -> safely("delete") { repository.delete(id) } }
        end()
    }

    private fun end() {
        recorder = null
        activityId = null
        spreader.release()
        buffer.onFlushed(buffer.size, 0L)
    }

    private suspend fun safely(what: String, block: suspend () -> Unit): Boolean =
        runCatchingCancellable { block() }.onFailure { error ->
            logger.error(TAG, error) { "Database write failed ($what); will retry" }
        }.isSuccess

    private fun RideSetup.newRecorder(isReopened: Boolean = false) = RideRecorder(
        settings,
        altitudeSource,
        profile,
        ageYears,
        RideContext(
            profileId,
            isGpsEnabled,
            routeId,
            routePoints,
            routeClimbs,
            routeTurns,
            segments,
            workout,
            isReopened,
        ),
    )

    private fun RideStatus.toActivityStatus(): ActivityStatus = when (this) {
        RideStatus.RECORDING, RideStatus.AUTO_PAUSED -> ActivityStatus.RECORDING
        RideStatus.PAUSED, RideStatus.FINISHED, RideStatus.IDLE -> ActivityStatus.PAUSED
    }

    private fun Outcome<RecorderOutput, InvalidRideCommand>.mapErrorToSession(): Outcome<RecorderOutput, SessionError> =
        when (this) {
            is Outcome.Success -> this
            is Outcome.Failure -> SessionError.Rejected(error).asFailure()
        }

    private companion object {
        const val TAG = "RecordingSession"
    }
}
