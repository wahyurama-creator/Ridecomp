package com.ridecomp.ui.component

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.ridecomp.ui.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** "Hari ini", "Kemarin", the weekday within a week, then the date. */
@Composable
fun relativeDay(timeMs: Long, nowMs: Long): String {
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val day = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(day, Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate())
    return when {
        days == 0L -> stringResource(R.string.day_today)
        days == 1L -> stringResource(R.string.day_yesterday)
        days in 2 until DAYS_PER_WEEK -> day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        else -> DATE_FORMAT.withLocale(locale).format(day)
    }
}

/** "12 Des", with the year only when it is not this year's (T35.2). */
@Composable
fun shortDate(timeMs: Long, nowMs: Long): String {
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val day = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
    val isThisYear = day.year == Instant.ofEpochMilli(nowMs).atZone(zone).year
    val pattern = DateFormat.getBestDateTimePattern(locale, if (isThisYear) DAY_MONTH else DAY_MONTH_YEAR)
    return DateTimeFormatter.ofPattern(pattern, locale).format(day)
}

/** "Selasa, 9 Maret 2027". Android's own full style writes "09 Maret" in Indonesian. */
fun fullDate(day: LocalDate, locale: Locale): String =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, FULL_DATE), locale).format(day)

private const val DAY_MONTH = "dMMM"
private const val DAY_MONTH_YEAR = "dMMMyyyy"
private const val FULL_DATE = "EEEEdMMMMyyyy"
private const val DAYS_PER_WEEK = 7L
private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
