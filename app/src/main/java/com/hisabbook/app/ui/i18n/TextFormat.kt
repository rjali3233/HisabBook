package com.hisabbook.app.ui.i18n

import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Wraps text (phone numbers, amounts) in a left-to-right isolate so it keeps its own direction
 * inside Urdu (RTL) paragraphs without reversing any characters.
 */
fun String.isolateLtr(): String = "\u2066$this\u2069"

fun formatDateTime(millis: Long, locale: Locale): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(millis))

fun formatDate(millis: Long, locale: Locale): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(millis))

fun formatTime(millis: Long, locale: Locale): String =
    DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(millis))

/** "18 December 2026" in the user's language. */
fun formatLongDate(millis: Long, locale: Locale): String =
    DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(millis))

/** Short label for chart axes: "18 Dec" / "Dec 2026" depending on [monthOnly]. */
fun formatChartDate(date: java.time.LocalDate, monthOnly: Boolean, locale: Locale): String {
    val pattern = if (monthOnly) "MMM yy" else "d MMM"
    return java.time.format.DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

/** A calendar day with no time zone involved, in the user's language ("18 December 2026"). */
fun formatLocalDate(date: java.time.LocalDate, locale: Locale): String =
    java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG).withLocale(locale).format(date)

/** A wall-clock time ("10:30 AM"). */
fun formatLocalTime(time: java.time.LocalTime, locale: Locale): String =
    java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(locale).format(time)
