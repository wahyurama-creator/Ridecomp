package com.ridecomp.platform.service

import android.content.Context
import android.content.Intent
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.safety.IncidentAction

/** What the pre-ride screen asked for; checked again when the ride starts. */
internal data class StartRequest(
    val profileId: Long?,
    val routeId: Long?,
    val withSession: Boolean,
    val workoutId: Long?,
    val ghostActivityId: Long?,
)

/** Explicit intents to [RecordingService] (never exported, SEC-PLT-02). Names in one place. */
internal object ServiceIntents {
    const val ACTION_START = "com.ridecomp.platform.action.START"
    const val ACTION_RESUME_RECOVERED = "com.ridecomp.platform.action.RESUME_RECOVERED"
    const val ACTION_PERFORM = "com.ridecomp.platform.action.PERFORM"
    const val ACTION_INCIDENT = "com.ridecomp.platform.action.INCIDENT"
    const val EXTRA_INCIDENT_ACTION = "com.ridecomp.platform.extra.INCIDENT_ACTION"
    const val EXTRA_ACTIVITY_ID = "com.ridecomp.platform.extra.ACTIVITY_ID"
    const val EXTRA_RIDE_ACTION = "com.ridecomp.platform.extra.RIDE_ACTION"
    const val EXTRA_PROFILE_ID = "com.ridecomp.platform.extra.PROFILE_ID"
    const val EXTRA_ROUTE_ID = "com.ridecomp.platform.extra.ROUTE_ID"
    const val EXTRA_WITH_SESSION = "com.ridecomp.platform.extra.WITH_SESSION"
    const val EXTRA_WORKOUT_ID = "com.ridecomp.platform.extra.WORKOUT_ID"
    const val EXTRA_GHOST_ID = "com.ridecomp.platform.extra.GHOST_ID"
    const val NO_ID = -1L

    fun start(context: Context, request: StartRequest): Intent = Intent(context, RecordingService::class.java)
        .setAction(ACTION_START)
        .putExtra(EXTRA_PROFILE_ID, request.profileId ?: NO_ID)
        .putExtra(EXTRA_ROUTE_ID, request.routeId ?: NO_ID)
        .putExtra(EXTRA_WITH_SESSION, request.withSession)
        .putExtra(EXTRA_WORKOUT_ID, request.workoutId ?: NO_ID)
        .putExtra(EXTRA_GHOST_ID, request.ghostActivityId ?: NO_ID)

    fun startRequest(intent: Intent) = StartRequest(
        profileId = intent.idExtra(EXTRA_PROFILE_ID),
        routeId = intent.idExtra(EXTRA_ROUTE_ID),
        withSession = intent.getBooleanExtra(EXTRA_WITH_SESSION, false),
        workoutId = intent.idExtra(EXTRA_WORKOUT_ID),
        ghostActivityId = intent.idExtra(EXTRA_GHOST_ID),
    )

    private fun Intent.idExtra(name: String): Long? = getLongExtra(name, NO_ID).takeIf { it != NO_ID }

    fun resumeRecovered(context: Context, activityId: Long): Intent = Intent(context, RecordingService::class.java)
        .setAction(ACTION_RESUME_RECOVERED)
        .putExtra(EXTRA_ACTIVITY_ID, activityId)

    fun perform(context: Context, action: RideAction): Intent = Intent(context, RecordingService::class.java)
        .setAction(ACTION_PERFORM)
        .putExtra(EXTRA_RIDE_ACTION, action.name)

    fun incident(context: Context, action: IncidentAction): Intent = Intent(context, RecordingService::class.java)
        .setAction(ACTION_INCIDENT)
        .putExtra(EXTRA_INCIDENT_ACTION, action.name)
}
