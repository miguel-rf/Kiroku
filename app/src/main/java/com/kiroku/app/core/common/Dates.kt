package com.kiroku.app.core.common

import java.text.DateFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

/** The calendar day of a moment, written the way MangaUpdates writes release days. */
fun releaseDayAt(epochMillis: Long): String = releaseDayFormat().format(Date(epochMillis))

fun isReleaseDay(text: String): Boolean = parseReleaseDay(text) != null

/**
 * A release day such as "2026-12-20" in the user's own date format. The value
 * is a calendar day without a time, so no time zone may move it to another day.
 * Text in any other form is returned as it is.
 */
fun formatReleaseDay(
    day: String,
    locale: Locale = Locale.getDefault(),
): String {
    val date = parseReleaseDay(day) ?: return day
    return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).apply { timeZone = UTC }.format(date)
}

/** The day of a moment in the user's own date format and time zone. */
fun formatDate(
    epochSeconds: Long,
    locale: Locale = Locale.getDefault(),
): String = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(epochSeconds * MILLIS_PER_SECOND))

private fun parseReleaseDay(text: String): Date? {
    // The length keeps out days such as 2026-1-5, whose text would not sort by date.
    if (text.length != RELEASE_DAY_PATTERN.length) return null
    val position = ParsePosition(0)
    return releaseDayFormat().parse(text, position)?.takeIf { position.index == text.length }
}

private fun releaseDayFormat(): SimpleDateFormat = SimpleDateFormat(RELEASE_DAY_PATTERN, Locale.ROOT).apply {
    timeZone = UTC
    isLenient = false
}

private const val MILLIS_PER_SECOND = 1_000L
private const val RELEASE_DAY_PATTERN = "yyyy-MM-dd"
private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
