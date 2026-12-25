package com.ridecomp.platform.service

import com.ridecomp.core.engine.route.RouteAlert
import com.ridecomp.core.engine.segments.SegmentAlert
import com.ridecomp.core.model.RideEventType
import com.ridecomp.platform.device.AlertPattern

/** Vibration of a ride event; null = silent. */
internal fun alertFor(type: RideEventType): AlertPattern? = when (type) {
    RideEventType.AUTO_PAUSE, RideEventType.AUTO_RESUME -> AlertPattern.SHORT
    RideEventType.REMINDER_DRINK, RideEventType.REMINDER_EAT, RideEventType.REMINDER_LIGHT,
    RideEventType.REMINDER_RAIN,
    -> AlertPattern.DOUBLE
    RideEventType.BATTERY_MODE_SAVER, RideEventType.BATTERY_MODE_CRITICAL,
    RideEventType.BATTERY_MODE_EMERGENCY,
    -> AlertPattern.LONG
    RideEventType.SENSOR_LOST -> AlertPattern.DOUBLE
    RideEventType.SENSOR_BACK -> AlertPattern.SHORT
    RideEventType.OFF_ROUTE -> AlertPattern.LONG
    RideEventType.BACK_ON_ROUTE -> AlertPattern.DOUBLE
    RideEventType.START, RideEventType.PAUSE, RideEventType.RESUME, RideEventType.STOP, RideEventType.GAP,
    RideEventType.LAP, RideEventType.REMINDER_ACK, RideEventType.GPS_RATE_CHANGED, RideEventType.INCIDENT_DETECTED,
    RideEventType.INCIDENT_CANCELLED, RideEventType.SOS_SENT, RideEventType.SMS_FAILED,
    -> null
}

/** Live segment cues (§9.3): a new record buzzes twice. */
internal fun alertFor(alert: SegmentAlert): AlertPattern = when (alert) {
    SegmentAlert.STARTED, SegmentAlert.FINISHED -> AlertPattern.SHORT
    SegmentAlert.NEW_RECORD -> AlertPattern.DOUBLE
}

/** Turn and climb alerts (12-FEATURE-SPECS §6.2, §7.2): the near turn buzzes twice. */
internal fun alertFor(alert: RouteAlert): AlertPattern = when (alert) {
    RouteAlert.TURN_FAR, RouteAlert.CLIMB_AHEAD -> AlertPattern.SHORT
    RouteAlert.TURN_NEAR -> AlertPattern.DOUBLE
}
