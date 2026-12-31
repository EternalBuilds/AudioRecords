package io.github.eternalbuilds.audiorecords.data

import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.serialization.Serializable

/** How the list is ordered. */
@Serializable
enum class Sort {
  NEWEST,
  OLDEST,
  NAME_AZ,
  NAME_ZA,
  LARGEST,
  LONGEST,
}

/** The list's filters. An empty filter shows everything. */
data class Filter(
    val text: String = "",
    /** Inclusive; either end may be open. */
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
    /**
     * A time of day, inclusive. When [fromTime] is after [toTime] the range goes past midnight,
     * so 22:00 to 06:00 is the night.
     */
    val fromTime: LocalTime? = null,
    val toTime: LocalTime? = null,
    /** Folders to show, by [FolderSource.key]; empty means all of them. */
    val folders: Set<String> = emptySet(),
) {
  val hasDate: Boolean
    get() = fromDate != null || toDate != null

  val hasTime: Boolean
    get() = fromTime != null && toTime != null

  val isEmpty: Boolean
    get() = text.isBlank() && !hasDate && !hasTime && folders.isEmpty()
}

fun Filter.matches(audio: Audio): Boolean {
  if (folders.isNotEmpty() && audio.folderKey !in folders) return false
  val date = audio.dateTime.toLocalDate()
  if (fromDate != null && date < fromDate) return false
  if (toDate != null && date > toDate) return false
  if (hasTime) {
    val t = audio.dateTime.toLocalTime()
    val from = fromTime!!
    val to = toTime!!
    val inside = if (from <= to) t >= from && t <= to else t >= from || t <= to
    if (!inside) return false
  }
  val words = text.trim().lowercase(Locale.getDefault()).split(Regex("\\s+")).filter { it.isNotEmpty() }
  if (words.isNotEmpty()) {
    val haystack = (audio.title + " " + audio.file.fileName).lowercase(Locale.getDefault())
    if (words.any { it !in haystack }) return false
  }
  return true
}

fun List<Audio>.sortedBy(sort: Sort): List<Audio> =
    when (sort) {
      Sort.NEWEST -> sortedByDescending { it.dateTime }
      Sort.OLDEST -> sortedBy { it.dateTime }
      Sort.NAME_AZ -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
      Sort.NAME_ZA -> sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
      Sort.LARGEST -> sortedByDescending { it.file.sizeBytes }
      Sort.LONGEST -> sortedByDescending { it.file.durationMs }
    }
