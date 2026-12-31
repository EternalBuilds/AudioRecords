package io.github.eternalbuilds.audiorecords.ui

import android.content.Context
import android.text.format.DateFormat
import android.text.format.Formatter
import io.github.eternalbuilds.audiorecords.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun formatSize(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

/** 4:05, or 1:02:03 for an hour or more. */
fun formatDuration(ms: Long): String {
  val total = (ms + 500) / 1000
  val h = total / 3600
  val m = total % 3600 / 60
  val s = total % 60
  return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

// Building a formatter means looking up the locale's pattern, which is slow enough to drop frames
// when every row of a long list does it. Each one is built once per locale and kept.
private val formatters = java.util.concurrent.ConcurrentHashMap<String, DateTimeFormatter>()

private fun skeleton(skeleton: String): DateTimeFormatter {
  val locale = java.util.Locale.getDefault()
  return formatters.getOrPut("$locale|$skeleton") {
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
  }
}

private fun mediumDate(): DateTimeFormatter {
  val locale = java.util.Locale.getDefault()
  return formatters.getOrPut("$locale|medium") { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
}

/** In the phone's 12- or 24-hour setting. */
fun formatTime(context: Context, time: LocalTime): String =
    time.format(skeleton(if (DateFormat.is24HourFormat(context)) "Hm" else "hma"))

fun formatDate(date: LocalDate): String = date.format(mediumDate())

/** Today, Yesterday, or a date such as "Mon, 29 Dec 2026". */
fun formatDay(res: android.content.res.Resources, date: LocalDate, today: LocalDate = LocalDate.now()): String =
    when (date) {
      today -> res.getString(R.string.today)
      today.minusDays(1) -> res.getString(R.string.yesterday)
      else -> date.format(skeleton(if (date.year == today.year) "EEEdMMM" else "EEEdMMMyyyy"))
    }

/** Today, Yesterday, or a short date such as "29 Dec", with the year when it is not this year. */
fun formatShortDay(res: android.content.res.Resources, date: LocalDate, today: LocalDate = LocalDate.now()): String =
    when (date) {
      today -> res.getString(R.string.today)
      today.minusDays(1) -> res.getString(R.string.yesterday)
      else -> date.format(skeleton(if (date.year == today.year) "dMMM" else "dMMMyyyy"))
    }

/** The last part of a folder path, such as "Call" for "Recordings/Call/". */
fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/').ifEmpty { path.ifEmpty { "/" } }
