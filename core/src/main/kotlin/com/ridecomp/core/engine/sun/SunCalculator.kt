package com.ridecomp.core.engine.sun

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** Constants of the NOAA/Sunrise Equation approximation (named so the formula below has no magic numbers). */
private object SolarConstants {
    /** Solar zenith angle at sunset, including atmospheric refraction and the sun's apparent radius. */
    const val ZENITH_DEG = 90.833
    const val HOURS_PER_DAY = 24.0
    const val DEGREES_PER_HOUR = 15.0
    const val DEGREES_PER_QUADRANT = 90.0
    const val DEGREES_PER_CIRCLE = 360.0

    /** Sunrise/sunset local-hour offset used to start the approximation (06:00/18:00 local time). */
    const val SUNRISE_APPROX_LOCAL_HOUR = 6.0
    const val SUNSET_APPROX_LOCAL_HOUR = 18.0

    /** Mean anomaly: degrees per day and the epoch offset. */
    const val MEAN_ANOMALY_DEGREES_PER_DAY = 0.9856
    const val MEAN_ANOMALY_OFFSET_DEG = 3.289

    /** True longitude correction terms and epoch offset. */
    const val EQUATION_OF_CENTER_C1 = 1.916
    const val EQUATION_OF_CENTER_C2 = 0.020
    const val DOUBLE_ANGLE_FACTOR = 2.0
    const val TRUE_LONGITUDE_OFFSET_DEG = 282.634

    /** Obliquity-of-the-ecliptic factor used to convert ecliptic longitude to right ascension. */
    const val OBLIQUITY_FACTOR = 0.91764

    /** Sine of the obliquity of the ecliptic, used for the declination of the sun. */
    const val SIN_OBLIQUITY = 0.39782

    /** Correction terms from solar time to local mean time. */
    const val TIME_CORRECTION_FACTOR = 0.06571
    const val TIME_CORRECTION_OFFSET = 6.622

    const val NANOS_PER_HOUR = 3_600_000_000_000L
}

/** Which of the two daily events the shared formula computes (T21.3 adds sunrise for [SunCalculator]). */
private enum class SunEvent(val approxLocalHour: Double) {
    SUNRISE(SolarConstants.SUNRISE_APPROX_LOCAL_HOUR),
    SUNSET(SolarConstants.SUNSET_APPROX_LOCAL_HOUR),
}

/**
 * Offline sunrise/sunset calculation from a position and a calendar date (T21.2/T21.3, 12-FEATURE-SPECS).
 * Pure math, no Android dependency, no network. Uses the classic NOAA/Sunrise Equation approximation,
 * accurate to a few minutes almost everywhere; the polar regions where the sun does not rise or set that
 * day return null.
 */
public object SunCalculator {

    /**
     * UTC instant of sunset at [latDeg]/[lonDeg] on [date] (local calendar date at that position), or null
     * when the sun does not set that day (midnight sun or polar night).
     */
    public fun sunsetUtc(latDeg: Double, lonDeg: Double, date: LocalDate): ZonedDateTime? =
        eventUtc(SunEvent.SUNSET, latDeg, lonDeg, date)

    /**
     * The calendar date at [nowMs], approximated from [lonDeg] alone (not a real time zone) — the "local
     * calendar date at that position" [sunsetUtc] and [sunriseUtc] expect as their `date` (T21.3).
     */
    public fun localDateAt(nowMs: Long, lonDeg: Double): LocalDate =
        Instant.ofEpochMilli(nowMs).atZone(ZoneOffset.UTC).toLocalDateAt(lonDeg / SolarConstants.DEGREES_PER_HOUR)

    /**
     * UTC instant of sunrise at [latDeg]/[lonDeg] on [date] (local calendar date at that position), or null
     * when the sun does not rise that day (midnight sun or polar night). Used to tell a dark early morning
     * (before today's sunrise) apart from full daylight (T21.3).
     */
    public fun sunriseUtc(latDeg: Double, lonDeg: Double, date: LocalDate): ZonedDateTime? =
        eventUtc(SunEvent.SUNRISE, latDeg, lonDeg, date)

    private fun eventUtc(event: SunEvent, latDeg: Double, lonDeg: Double, date: LocalDate): ZonedDateTime? {
        val lngHour = lonDeg / SolarConstants.DEGREES_PER_HOUR
        val t = date.dayOfYear + ((event.approxLocalHour - lngHour) / SolarConstants.HOURS_PER_DAY)

        val meanAnomalyDeg = (SolarConstants.MEAN_ANOMALY_DEGREES_PER_DAY * t) - SolarConstants.MEAN_ANOMALY_OFFSET_DEG
        val trueLongitudeDeg = trueLongitudeDeg(meanAnomalyDeg)
        val rightAscensionHours = rightAscensionHours(trueLongitudeDeg)

        val sinDeclination = SolarConstants.SIN_OBLIQUITY * sinDeg(trueLongitudeDeg)
        val cosDeclination = cos(asin(sinDeclination))
        val cosLocalHour = (cosDeg(SolarConstants.ZENITH_DEG) - (sinDeclination * sinDeg(latDeg))) /
            (cosDeclination * cosDeg(latDeg))
        val risesOrSetsThatDay = cosLocalHour in -1.0..1.0
        if (!risesOrSetsThatDay) return null

        // Sunrise is on the other side of the sun's daily arc from sunset: the same angle, measured the
        // other way round the circle.
        val baseHourAngleDeg = acosDeg(cosLocalHour)
        val hourAngleDeg = if (event == SunEvent.SUNRISE) {
            SolarConstants.DEGREES_PER_CIRCLE - baseHourAngleDeg
        } else {
            baseHourAngleDeg
        }
        val localHourAngleHours = hourAngleDeg / SolarConstants.DEGREES_PER_HOUR
        val localMeanTimeHours = localHourAngleHours + rightAscensionHours -
            (SolarConstants.TIME_CORRECTION_FACTOR * t) - SolarConstants.TIME_CORRECTION_OFFSET
        // The formula gives a time of day: whole days in it come from the day number starting again at New Year.
        // The UTC hours after it may well lie on the day before or after, and that is a real day.
        val utcHours = localMeanTimeHours.mod(SolarConstants.HOURS_PER_DAY) - lngHour
        return date.atStartOfDay(ZoneOffset.UTC).plusNanos((utcHours * SolarConstants.NANOS_PER_HOUR).toLong())
    }

    /** This instant's calendar date at an approximate longitude-based offset (not a real time zone). */
    private fun ZonedDateTime.toLocalDateAt(lngHour: Double): LocalDate {
        val offsetNanos = (lngHour * SolarConstants.NANOS_PER_HOUR).toLong()
        return toInstant().plusNanos(offsetNanos).atZone(ZoneOffset.UTC).toLocalDate()
    }

    private fun trueLongitudeDeg(meanAnomalyDeg: Double): Double {
        val raw = meanAnomalyDeg +
            (SolarConstants.EQUATION_OF_CENTER_C1 * sinDeg(meanAnomalyDeg)) +
            (SolarConstants.EQUATION_OF_CENTER_C2 * sinDeg(SolarConstants.DOUBLE_ANGLE_FACTOR * meanAnomalyDeg)) +
            SolarConstants.TRUE_LONGITUDE_OFFSET_DEG
        return raw.normalizedDeg()
    }

    private fun rightAscensionHours(trueLongitudeDeg: Double): Double {
        var rightAscensionDeg = atanDeg(SolarConstants.OBLIQUITY_FACTOR * tanDeg(trueLongitudeDeg)).normalizedDeg()
        // Right ascension must be in the same quadrant as the true longitude (within 90 degrees of it).
        val quadrant = SolarConstants.DEGREES_PER_QUADRANT
        val longitudeQuadrant = floor(trueLongitudeDeg / quadrant) * quadrant
        val raQuadrant = floor(rightAscensionDeg / quadrant) * quadrant
        rightAscensionDeg += (longitudeQuadrant - raQuadrant)
        return rightAscensionDeg / SolarConstants.DEGREES_PER_HOUR
    }

    private fun Double.normalizedDeg(): Double {
        var value = this % SolarConstants.DEGREES_PER_CIRCLE
        if (value < 0) value += SolarConstants.DEGREES_PER_CIRCLE
        return value
    }

    private fun sinDeg(deg: Double): Double = sin(Math.toRadians(deg))
    private fun cosDeg(deg: Double): Double = cos(Math.toRadians(deg))
    private fun tanDeg(deg: Double): Double = tan(Math.toRadians(deg))
    private fun atanDeg(value: Double): Double = Math.toDegrees(atan(value))
    private fun acosDeg(value: Double): Double = Math.toDegrees(acos(value))
}
