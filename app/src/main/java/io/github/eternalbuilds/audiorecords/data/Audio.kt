package io.github.eternalbuilds.audiorecords.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** An audio file, as MediaStore knows it. */
data class AudioFile(
    val id: Long,
    /** The file name, with its extension. */
    val fileName: String,
    /** The folder, relative to the storage root, such as `Recordings/Call/`. */
    val folder: String,
    val sizeBytes: Long,
    val durationMs: Long,
    /** When the file was last changed. */
    val modified: Instant,
    val mimeType: String,
) {
  val baseName: String
    get() = fileName.substringBeforeLast('.').ifEmpty { fileName }
}

/** An audio file as the list shows it: its file name read with the folder's patterns. */
data class Audio(
    val file: AudioFile,
    /** The visible text fields, or the file name when no pattern matches. */
    val title: String,
    /** The date and time from the file name, or else when the file was last changed. */
    val dateTime: LocalDateTime,
    /** Whether [dateTime]'s date and time are shown; a pattern can hide them. */
    val showDate: Boolean,
    val showTime: Boolean,
    /** Whether [dateTime] came from the file name rather than from the file. */
    val fromName: Boolean,
)

/** What the user set up for one folder. */
@Serializable
data class FolderSettings(
    val hidden: Boolean = false,
    /** Tried in order; the first that matches a file name is used. */
    val patterns: List<NamePattern> = emptyList(),
)

/** Reads [file]'s name with [patterns]. */
fun describe(file: AudioFile, patterns: List<NamePattern>, zone: ZoneId = ZoneId.systemDefault()): Audio {
  val fallback = LocalDateTime.ofInstant(file.modified, zone)
  for (p in patterns) {
    val compiled = p.compiled ?: continue
    val m = compiled.match(file.baseName) ?: continue
    val title =
        m.texts.filter { (label, value) -> label !in p.hidden && value.isNotEmpty() }
            .joinToString(" · ") { it.second }
    val date: LocalDate = m.date ?: fallback.toLocalDate()
    val time: LocalTime = m.time ?: if (m.date != null) LocalTime.MIDNIGHT else fallback.toLocalTime()
    return Audio(
        file = file,
        title = title.ifEmpty { file.baseName },
        dateTime = LocalDateTime.of(date, time),
        showDate = m.date == null || Field.DATE !in p.hidden,
        // A date without a time in the name shows no time, instead of a made-up midnight.
        showTime = if (m.time != null) Field.TIME !in p.hidden else m.date == null,
        fromName = m.date != null,
    )
  }
  return Audio(file, file.baseName, fallback, showDate = true, showTime = true, fromName = false)
}
