package com.kiroku.app.core.common

import java.text.DateFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

/**
 * A release day such as "2026-12-20" in the user's own date format. The value
 * is a calendar day without a time, so no time zone may move it to another day.
 * Text in any other form is returned as it is.
 */
fun formatReleaseDay(
    day: String,
    locale: Locale = Locale.getDefault(),
): String {
    val utc = TimeZone.getTimeZone("UTC")
    val parser =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = utc
            isLenient = false
        }
    val position = ParsePosition(0)
    val date = parser.parse(day, position)?.takeIf { position.index == day.length } ?: return day
    return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).apply { timeZone = utc }.format(date)
}
