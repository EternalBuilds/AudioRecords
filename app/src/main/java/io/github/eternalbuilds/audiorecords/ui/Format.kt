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

/** In the phone's 12- or 24-hour setting. */
fun formatTime(context: Context, time: LocalTime): String =
    time.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), if (DateFormat.is24HourFormat(context)) "Hm" else "hma")))

fun formatDate(date: LocalDate): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/** Today, Yesterday, or a date such as "Mon, 29 Dec 2026". */
fun formatDay(res: android.content.res.Resources, date: LocalDate, today: LocalDate = LocalDate.now()): String =
    when (date) {
      today -> res.getString(R.string.today)
      today.minusDays(1) -> res.getString(R.string.yesterday)
      else ->
          date.format(
              DateTimeFormatter.ofPattern(
                  DateFormat.getBestDateTimePattern(
                      java.util.Locale.getDefault(), if (date.year == today.year) "EEEdMMM" else "EEEdMMMyyyy")))
    }

/** The last part of a folder path, such as "Call" for "Recordings/Call/". */
fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/').ifEmpty { path.ifEmpty { "/" } }
