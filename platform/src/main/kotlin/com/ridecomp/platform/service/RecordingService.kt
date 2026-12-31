package com.ridecomp.platform.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import com.ridecomp.core.config.BatteryModeConfig
import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.metrics.BarometricAltitude
import com.ridecomp.core.engine.recording.BatteryModePolicy
import com.ridecomp.core.engine.recording.RecorderOutput
import com.ridecomp.core.engine.recording.RecordingSession
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.recording.RideSetup
import com.ridecomp.core.engine.recording.TickSchedule
import com.ridecomp.core.engine.safety.IncidentAction
import com.ridecomp.core.engine.sensors.ErgConfig
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.PlanSession
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.ageYears
import com.ridecomp.core.model.withBike
import com.ridecomp.core.model.withProfile
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.core.util.onSuccess
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.platform.locale.AppLocale
import com.ridecomp.platform.voice.RideVoiceCoach
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "RecordingService"

/**
 * Foreground service that owns the whole recording pipeline (03-ARCHITECTURE §4.1). It only wires
 * Android lifecycle and sources to the domain [RecordingSession] (ARCH-08).
 *
 * Resources (09 §1): GPS/barometer flows, wakelock and the foreground state exist only while a ride exists
 * and are released on save/discard and in [onDestroy] (BAT-01). All session calls run on one confined
 * dispatcher under [sessionLock] (CONC-01).
 */
class RecordingService : LifecycleService() {
    /** Notification texts in the chosen app language (D-88). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private val deps: RecordingDependencies by lazy {
        (application as RecordingDependenciesProvider).recordingDependencies
    }
    private val notification by lazy { RecordingNotification(this) }
    private val wakeLock by lazy { WakeLockHolder(this) }
    private val sessionLock = Mutex()
    private val gpsIntervalMs = MutableStateFlow(GpsConfig.INTERVAL_MS)
    private var serviceScope: CoroutineScope? = null
    private var session: RecordingSession? = null
    private val pipelineJobs = mutableListOf<Job>()
    private var pressureJob: Job? = null
    private var formatter = UnitFormatter(UnitSystem.METRIC)
    private var lastBatteryReadMs: Long? = null
    private var isGpsEnabled = true
    private val widget by lazy { ThrottledRideWidget(deps.rideWidget, deps.clock) }

    /** Voice announcements (T7.1) and the planned-session coach (T7.4b). */
    private val voiceCoach by lazy { RideVoiceCoach(this, deps.logger, deps.alertPlayer) }
    private val incidents by lazy {
        IncidentSupervisor(deps) { state ->
            deps.stateHolder.updateIncident(state)
            notification.update(deps.stateHolder.liveRide.value, formatter)
        }
    }

    private val references by lazy { RideReferenceLoader(deps, ::whileActive) }
    private val weather by lazy { RideWeatherLoader(deps, ::whileActive) }

    override fun onCreate() {
        super.onCreate()
        notification.createChannel()
        @OptIn(ExperimentalCoroutinesApi::class)
        val confined = deps.dispatchers.default.limitedParallelism(1)
        serviceScope = CoroutineScope(SupervisorJob() + confined)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        // STB-03: foreground first, before any other work.
        val scope = serviceScope
        val ride = notification.build(deps.stateHolder.liveRide.value, formatter)
        if (!enterForeground(ride, deps.logger) || scope == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch { handle(intent) }
        return START_STICKY
    }

    override fun onDestroy() {
        stopPipeline()
        deps.alertPlayer.cancel()
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    private suspend fun handle(intent: Intent?) {
        when (intent?.action) {
            ServiceIntents.ACTION_START -> startRide(ServiceIntents.startRequest(intent))
            ServiceIntents.ACTION_RESUME_RECOVERED ->
                resumeRide(intent.getLongExtra(ServiceIntents.EXTRA_ACTIVITY_ID, ServiceIntents.NO_ID), null)
            ServiceIntents.ACTION_PERFORM -> intent.getStringExtra(ServiceIntents.EXTRA_RIDE_ACTION)
                ?.let { name -> RideAction.entries.firstOrNull { it.name == name } }
                ?.let { perform(it) }
            ServiceIntents.ACTION_INCIDENT -> intent.getStringExtra(ServiceIntents.EXTRA_INCIDENT_ACTION)
                ?.let { name -> IncidentAction.entries.firstOrNull { it.name == name } }
                ?.let { incidents.onAction(it, session?.activityId) }
            // Restarted by the system after the process was killed (START_STICKY): recover automatically.
            null -> deps.activityRepository.findRecoverable()?.let { resumeRide(it.id, it.status) } ?: stopRide()
            else -> deps.logger.warn(TAG) { "Unknown service action ignored" }
        }
        if (session == null) stopRide()
    }

    private suspend fun startRide(request: StartRequest) = sessionLock.withLock {
        if (session != null) return@withLock
        val settings = deps.settingsRepository.getRideSettings()
        // Deleted meanwhile: the ride still starts, without guidance.
        val workout = request.workoutId?.let { deps.getWorkout(it) }
        val start = deps.resolveRideStart(request.profileId, request.routeId, request.ghostActivityId)
        val setup = rideSetup(settings, start.profileId, start.routeId)
            .withGuides(workout, start.ghostActivityId)
        formatter = UnitFormatter(settings.unitSystem)
        // One coach at a time: a workout brings its own targets (D-211).
        startRideAids(settings, setup, deps.rideSession.forNewRide(request.withSession && workout == null))
        val newSession = deps.newSession()
        newSession.start(setup, deps.clock.nowMs()).onSuccess { output ->
            session = newSession
            publish(output)
            voiceCoach.onWorkout(output)
            startPipeline()
            serviceScope?.let { references.load(it, newSession, setup, recovered = null) }
        }
    }

    /**
     * Recovers a ride after a crash or a system restart, or continues the one on the summary page (T37.2). That one
     * stays in [session] until it is read back, so it can still be saved when reading fails.
     */
    private suspend fun resumeRide(activityId: Long, storedStatus: ActivityStatus?) = sessionLock.withLock {
        val current = session
        val isFree = current == null ||
            (current.activityId == activityId && current.storeFinished(deps.clock.nowMs()))
        if (!isFree) return@withLock
        runCatchingCancellable { restoreRide(activityId, storedStatus) }
            .onFailure { deps.logger.error(TAG, it) { "Ride not restored" } }
    }

    /** As RECORDING after a system restart of a recording ride, else PAUSED (user decides). */
    private suspend fun restoreRide(activityId: Long, storedStatus: ActivityStatus?) {
        val activity = deps.activityRepository.get(activityId) ?: return
        val settings = deps.settingsRepository.getRideSettings()
        formatter = UnitFormatter(settings.unitSystem)
        val setup = rideSetup(settings, activity.profileId, activity.routeId)
            .withGuides(activity.workout, activity.ghostActivityId)
        startRideAids(settings, setup, deps.rideSession.forRecoveredRide())
        val resumeAs = if (storedStatus == ActivityStatus.RECORDING) RideStatus.RECORDING else RideStatus.PAUSED
        val restored = deps.newSession()
        restored.resume(
            activity,
            setup,
            resumeAs,
            deps.clock.nowMs(),
        )
        session = restored
        restored.tick(deps.clock.nowMs())?.let(::publish)
        startPipeline()
        serviceScope?.let { references.load(it, restored, setup, recovered = activity) }
    }

    /** Workout and ghost of the ride. Without GPS there is no position to race with. */
    private fun RideSetup.withGuides(workout: Workout?, ghostActivityId: Long?): RideSetup =
        copy(workout = workout, ghostActivityId = ghostActivityId.takeIf { isGpsEnabled })

    private suspend fun perform(action: RideAction) {
        val savedActivityId = session?.activityId.takeIf { action == RideAction.SAVE }
        val isEnding = sessionLock.withLock {
            val active = session ?: return@withLock false
            active.perform(action, deps.clock.nowMs()).onSuccess { output ->
                publish(output)
                voiceCoach.onWorkout(output)
            }
            val ends = active.activityId == null
            if (ends) session = null
            ends
        }
        val isFinished = session?.status == RideStatus.FINISHED
        if (isEnding || isFinished) incidents.close()
        // Before stopRide(): stopSelf() there leads to onDestroy() cancelling this scope (T22.2).
        // deps.checkComponentServiceDue() itself never throws past a failed check (see its impl),
        // so stopRide() below always runs.
        if (isEnding && savedActivityId != null) deps.checkComponentServiceDue(savedActivityId)
        when {
            isEnding -> stopRide()
            // Ride over (summary screen): GPS, sensors and wakelock off now; stay foreground until save/discard.
            isFinished -> stopPipeline()
        }
    }

    private suspend fun whileActive(target: RecordingSession, block: (RecordingSession) -> Unit) =
        sessionLock.withLock { if (session === target) block(target) }

    private fun startPipeline() {
        val scope = serviceScope ?: return
        wakeLock.acquireOrRenew(deps.clock.nowMs())
        pipelineJobs += scope.launch { tickLoop() }
        pipelineJobs += scope.launch { collectSensors() }
        pipelineJobs += incidents.start(scope)
        // Indoor (GPS off): no location and no barometer, whose drift would invent climbing.
        if (isGpsEnabled) {
            pipelineJobs += scope.launch { collectLocation() }
            startPressure()
        }
    }

    private suspend fun tickLoop() {
        while (currentCoroutineContext().isActive) {
            delay(TickSchedule.delayMs(deps.clock.nowMs()))
            val now = deps.clock.nowMs()
            sessionLock.withLock {
                val active = session ?: return@withLock
                readBatteryIfDue(active, now)
                active.tick(now)?.let { output ->
                    handleOutput(active, output, now)
                    publish(output)
                    serviceScope?.let { scope ->
                        incidents.onSecond(scope, output.live, active.activityId)
                        output.forecastRequest?.let { weather.load(scope, active, it) }
                    }
                }
                gpsIntervalMs.value = active.desiredGpsIntervalMs(now, GpsConfig.INTERVAL_MS)
            }
            wakeLock.acquireOrRenew(now)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun collectLocation() {
        gpsIntervalMs
            .flatMapLatest { interval -> deps.locationSource.fixes(interval) }
            .retryWhen { cause, _ ->
                // STB-04/05: permission revoked or GPS off — keep recording, retry later.
                deps.logger.warn(TAG, cause) { "Location unavailable, retrying" }
                delay(SOURCE_RETRY_MS)
                true
            }
            .collect { fix ->
                incidents.lastFix = fix
                sessionLock.withLock { session?.onLocation(fix) }
            }
    }

    /**
     * Paired auto-connect sensors (T2.3). The connector reconnects by itself; a failure here (Bluetooth
     * permission revoked, adapter gone) never stops the ride (STB-04): it is retried later.
     */
    private suspend fun collectSensors() {
        val sensors = deps.sensorRepository.getAutoConnect()
        if (sensors.isEmpty()) return
        sessionLock.withLock { session?.expectSensors(sensors, deps.clock.nowMs()) }
        deps.sensorConnector.readings(sensors)
            .retryWhen { cause, _ ->
                deps.logger.warn(TAG, cause) { "Sensors unavailable, retrying" }
                delay(SOURCE_RETRY_MS)
                true
            }
            .collect { reading ->
                sessionLock.withLock { session?.onSensor(reading) }
                if (reading is SensorReading.Battery) {
                    reading.address?.let { deps.sensorRepository.updateBattery(it, reading.percent) }
                }
            }
    }

    private fun startPressure() {
        val scope = serviceScope ?: return
        if (!deps.pressureSource.hasBarometer || pressureJob != null) return
        pressureJob = scope.launch {
            deps.pressureSource.readings().collect { reading ->
                val altitudeM = BarometricAltitude.altitudeM(reading.pressureHpa) ?: return@collect
                sessionLock.withLock { session?.onAltitude(altitudeM, reading.timeMs) }
            }
        }
    }

    private suspend fun readBatteryIfDue(active: RecordingSession, now: Long) {
        val last = lastBatteryReadMs
        if (last != null && now - last < BatteryModeConfig.READ_INTERVAL_MS) return
        lastBatteryReadMs = now
        deps.batteryLevelSource.read()?.let { active.onBattery(it, now) }
    }

    private suspend fun handleOutput(active: RecordingSession, output: RecorderOutput, now: Long) {
        voiceCoach.onOutput(output)
        output.events.forEach { event -> alertFor(event.type)?.let(deps.alertPlayer::play) }
        // Off route: vibration and a beep (N-04), heard with the phone in a pocket or bag.
        if (output.events.any { it.type == RideEventType.OFF_ROUTE }) deps.alertPlayer.beep()
        output.live.route?.alert?.let { deps.alertPlayer.play(alertFor(it)) }
        output.live.segment?.alert?.let { deps.alertPlayer.play(alertFor(it)) }
        voiceCoach.onWorkout(output)
        val change = output.batteryChange ?: return
        if (!BatteryModePolicy.isBarometerAllowed(change.mode)) {
            pressureJob?.cancel()
            pressureJob = null
        }
        if (change.shouldWriteEmergencyFit) {
            active.emergencyCheckpoint(now)
            active.activityId?.let { id -> deps.exportFit(id, isEmergency = true) }
        }
    }

    private fun publish(output: RecorderOutput) {
        val live = output.live.copy(
            incident = deps.incidentManager.state.value,
            target = voiceCoach.target,
            isBluetoothOff = output.live.missingSensors.isNotEmpty() && !deps.bleScanner.isBluetoothEnabled(),
        )
        deps.stateHolder.publish(live, session?.activityId)
        notification.update(live, formatter)
        widget.onRideUpdate(live)
    }

    private fun stopPipeline() {
        voiceCoach.shutdown()
        // The trainer is free again once the ride is over (T9.1).
        deps.trainerControl.setTarget(null)
        pipelineJobs.forEach { it.cancel() }
        pipelineJobs.clear()
        weather.cancel()
        pressureJob?.cancel()
        pressureJob = null
        wakeLock.release()
    }

    /** No ride left: release everything and leave the foreground (BAT-01). */
    private fun stopRide() {
        stopPipeline()
        deps.stateHolder.reset()
        widget.now()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * General settings and rider with the activity profile (12-FEATURE-SPECS §4) and the picked bike's
     * weight and wheel size (D-89) applied.
     */
    private suspend fun rideSetup(settings: RideSettings, profileId: Long?, routeId: Long?): RideSetup {
        val bike = deps.getSelectedBike()
        val rider = deps.profileRepository.get().let { profile -> bike?.let(profile::withBike) ?: profile }
        val activityProfile = deps.getRideProfile(profileId)
        isGpsEnabled = activityProfile?.isGpsEnabled != false
        // Indoor rides have no position to follow a route with.
        val followedId = routeId?.takeIf { isGpsEnabled }
        val guidance = followedId?.let { deps.getRouteGuidance(it) }
        return RideSetup(
            settings = activityProfile?.let(settings::withProfile) ?: settings,
            altitudeSource = altitudeSource(),
            profile = activityProfile?.let(rider::withProfile) ?: rider,
            ageYears = rider.ageYears(deps.clock.nowMs()),
            profileId = activityProfile?.id,
            bikeId = bike?.id,
            isGpsEnabled = isGpsEnabled,
            routeId = routeId,
            routePoints = followedId?.let { deps.routeRepository.getPoints(it) }.orEmpty(),
            routeClimbs = guidance?.climbs.orEmpty(),
            routeTurns = guidance?.turns.orEmpty(),
            // Indoor rides have no position to cross a segment with.
            segments = if (isGpsEnabled) deps.getLiveSegments() else emptyList(),
        )
    }

    /**
     * Voice and session coach (T7.1, T7.4b), and the smart trainer's first ERG target: today's session
     * zone with FTP, else a gentle default the rider adjusts (T9.1).
     */
    private fun startRideAids(settings: RideSettings, setup: RideSetup, planned: PlanSession?) {
        voiceCoach.setUp(settings, setup, planned)
        deps.trainerControl.setTarget(ErgConfig.startWatts(planned, setup.profile.ftpW) ?: ErgConfig.DEFAULT_W)
    }

    private fun altitudeSource(): AltitudeSource =
        if (deps.pressureSource.hasBarometer) AltitudeSource.BAROMETER else AltitudeSource.GPS

    private companion object {
        const val SOURCE_RETRY_MS = 5L * Units.MS_PER_SECOND
    }
}

/**
 * False without the location permission. Taken away while recording, the system kills the app and starts the
 * service again (STB-04): the ride then waits on the home page. Every page asks for it before a ride starts.
 */
private fun Service.enterForeground(ride: Notification, logger: Logger): Boolean {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
    return try {
        ServiceCompat.startForeground(this, RecordingNotification.NOTIFICATION_ID, ride, type)
        true
    } catch (e: SecurityException) {
        logger.error(TAG, e) { "Recording not started" }
        false
    }
}
