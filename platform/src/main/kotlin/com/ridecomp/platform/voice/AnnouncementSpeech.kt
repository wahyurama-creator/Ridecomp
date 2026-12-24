package com.ridecomp.platform.voice

import android.content.res.Resources
import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.engine.training.CoachAlert
import com.ridecomp.core.engine.training.WorkoutCue
import com.ridecomp.core.engine.training.WorkoutStatus
import com.ridecomp.core.engine.voice.Announcement
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.Intensity
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.platform.R
import kotlin.math.roundToInt

/** Spoken text of an [Announcement] in the app language (T7.1): short sentences, whole numbers. */
class AnnouncementSpeech(private val resources: Resources, private val units: UnitSystem) {
    private val format = UnitFormatter(units)
    private val isMetric get() = units == UnitSystem.METRIC

    fun text(announcement: Announcement): String = when (announcement) {
        is Announcement.Distance -> listOfNotNull(
            distance(announcement.distanceM),
            resources.getString(R.string.voice_time, duration(announcement.movingMs)),
            resources.getString(R.string.voice_avg_speed, format.speed(announcement.avgSpeedMps), speedUnit()),
            announcement.heartRateBpm?.let { resources.getString(R.string.voice_heart_rate, it) },
            announcement.avgPowerW?.let { resources.getQuantityString(R.plurals.voice_power, it, it) },
        ).joinToString(SENTENCE_GAP)
        is Announcement.LapDone -> listOfNotNull(
            resources.getString(R.string.voice_lap, announcement.number),
            resources.getString(R.string.voice_lap_time, duration(announcement.lap.movingS * Units.MS_PER_SECOND)),
            resources.getString(R.string.voice_avg_speed, format.speed(announcement.lap.avgSpeedMps), speedUnit()),
            announcement.lap.avgHeartRateBpm?.let { resources.getString(R.string.voice_heart_rate, it) },
        ).joinToString(SENTENCE_GAP)
        Announcement.DrinkReminder -> resources.getString(R.string.voice_drink)
        Announcement.EatReminder -> resources.getString(R.string.voice_eat)
        Announcement.LightReminder -> resources.getString(R.string.voice_light)
        Announcement.RainAlert -> resources.getString(R.string.voice_rain)
    }

    /** Session coach (T7.4b): too hard for an easy session, or the planned time is done. */
    fun coach(alert: CoachAlert, intensity: Intensity): String = when (alert) {
        CoachAlert.TOO_HARD -> resources.getString(R.string.voice_too_hard, intensity.zone)
        CoachAlert.SESSION_DONE -> resources.getString(R.string.voice_session_done)
    }

    /** Workout steps (T23.3a): "10 detik lagi: Recovery, 1 kilometer". */
    fun workout(cue: WorkoutCue, status: WorkoutStatus): String {
        val warning = duration(WorkoutConfig.STEP_WARNING_MS)
        val done = resources.getString(R.string.voice_workout_done)
        return when (cue) {
            WorkoutCue.STEP_SOON ->
                status.next
                    ?.let { resources.getString(R.string.voice_workout_soon, warning, step(it)) }
                    ?: resources.getString(R.string.voice_workout_soon_done, warning)
            WorkoutCue.STEP_STARTED -> status.step?.let(::step) ?: done
            WorkoutCue.FINISHED -> done
        }
    }

    private fun step(flat: FlatStep): String {
        val kind = when (flat.step.kind) {
            StepKind.WARMUP -> R.string.voice_step_warmup
            StepKind.WORK -> R.string.voice_step_work
            StepKind.RECOVERY -> R.string.voice_step_recovery
            StepKind.COOLDOWN -> R.string.voice_step_cooldown
        }
        val length = when (val end = flat.step.end) {
            is StepEnd.Time -> duration(end.durationS * Units.MS_PER_SECOND)
            is StepEnd.Distance -> plannedDistance(end.distanceM)
        }
        return resources.getString(R.string.voice_step, resources.getString(kind), length)
    }

    /** "300 meter", "1,5 kilometer", "0.5 miles". */
    private fun plannedDistance(distanceM: Double): String {
        val meters = distanceM.roundToInt()
        if (isMetric && meters < Units.METERS_PER_KM) {
            return resources.getQuantityString(R.plurals.voice_step_meters, meters, meters)
        }
        val text = format.plannedDistance(distanceM)
        val plural = if (isMetric) R.plurals.voice_step_kilometers else R.plurals.voice_step_miles
        return resources.getQuantityString(plural, if (text == ONE) 1 else MANY, text)
    }

    private fun distance(distanceM: Double): String {
        val whole = (distanceM / if (isMetric) Units.METERS_PER_KM else Units.METERS_PER_MILE).roundToInt()
        val plural = if (isMetric) R.plurals.voice_kilometers else R.plurals.voice_miles
        return resources.getQuantityString(plural, whole, whole)
    }

    private fun speedUnit(): String = resources.getString(if (isMetric) R.string.voice_kmh else R.string.voice_mph)

    /** "1 jam 5 menit", "1 jam", "25 menit 10 detik", "4 menit" (seconds only under an hour, no zero parts). */
    private fun duration(durationMs: Long): String {
        val totalS = durationMs / Units.MS_PER_SECOND
        val hours = (totalS / Units.SECONDS_PER_HOUR).toInt()
        val minutes = ((totalS % Units.SECONDS_PER_HOUR) / Units.SECONDS_PER_MINUTE).toInt()
        val seconds = (totalS % Units.SECONDS_PER_MINUTE).toInt()
        return buildList {
            if (hours > 0) add(resources.getQuantityString(R.plurals.voice_hours, hours, hours))
            if (minutes > 0) add(resources.getQuantityString(R.plurals.voice_minutes, minutes, minutes))
            if (hours == 0 &&
                (seconds > 0 || minutes == 0)
            ) {
                add(resources.getQuantityString(R.plurals.voice_seconds, seconds, seconds))
            }
        }.joinToString(WORD_GAP)
    }

    private companion object {
        const val SENTENCE_GAP = ". "
        const val WORD_GAP = " "
        const val ONE = "1"

        /** Any count spoken with the plural form ("0.5 kilometers"). */
        const val MANY = 2
    }
}
