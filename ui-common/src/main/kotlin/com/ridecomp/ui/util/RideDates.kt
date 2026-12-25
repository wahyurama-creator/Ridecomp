package com.ridecomp.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// The formatters keep the language they were made in; the rider can change it while the app is open.

/** "Sat, 12 Dec 2026": which earlier ride is meant. */
fun rideDate(startedAtMs: Long): String = DATE_FORMAT.withLocale(Locale.getDefault()).format(startedAtMs.toLocal())

/** "12 Dec" where there is little room. */
fun rideShortDate(startedAtMs: Long): String =
    SHORT_DATE_FORMAT.withLocale(Locale.getDefault()).format(startedAtMs.toLocal())

/** "15:00". */
fun clockTime(timeMs: Long): String = TIME_FORMAT.format(timeMs.toLocal())

private fun Long.toLocal() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val SHORT_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
