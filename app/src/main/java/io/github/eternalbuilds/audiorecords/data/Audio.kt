package io.github.eternalbuilds.audiorecords.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** An audio file, as MediaStore knows it. */
data class AudioFile(
    val id: Long,
    /** The file name, with its extension. */
    val fileName: String,
    /** The storage, such as `external_primary`, or a memory card's id. */
    val volume: String,
    /** The folder, relative to the storage root, such as `Recordings/Call/`. */
    val folder: String,
    val sizeBytes: Long,
    val durationMs: Long,
    /** When the file was added to the phone. */
    val added: Instant,
    /** When the file was last changed. */
    val modified: Instant,
    val mimeType: String,
) {
  val baseName: String
    get() = fileName.substringBeforeLast('.').ifEmpty { fileName }
}

/** An audio file as the list shows it: its name read with one of its folder's patterns. */
data class Audio(
    val file: AudioFile,
    val title: String,
    /** From the file name, or else from the file. */
    val dateTime: LocalDateTime,
    /** The [FolderSource.key] of the folder it was picked by. */
    val folderKey: String,
)

/** A folder the user added, and the patterns that pick and read its files. */
@Serializable
data class FolderSource(
    /** As in [AudioFile.volume]. */
    val volume: String = PRIMARY_VOLUME,
    /** As in [AudioFile.folder]: relative, ending in `/`. */
    val path: String,
    /** Tried in order; the first that matches a file name is used. Other files are left out. */
    val patterns: List<FilePattern> = emptyList(),
) {
  fun contains(file: AudioFile) =
      file.volume.equals(volume, ignoreCase = true) && file.folder.equals(path, ignoreCase = true)

  val key: String
    get() = "$volume:$path"

  companion object {
    const val PRIMARY_VOLUME = "external_primary"
  }
}

/** Reads [file] with [folder]'s patterns, or returns null when none matches. */
fun describe(file: AudioFile, folder: FolderSource, zone: ZoneId = ZoneId.systemDefault()): Audio? {
  for (p in folder.patterns) {
    val compiled = p.compiled ?: continue
    val m = compiled.match(file.baseName) ?: continue
    val fromFile =
        LocalDateTime.ofInstant(if (p.fileTime == FileTime.CREATED) file.added else file.modified, zone)
    val date = m.date.takeIf { p.useNameTime } ?: fromFile.toLocalDate()
    val time = m.time.takeIf { p.useNameTime } ?: fromFile.toLocalTime()
    val dateTime = LocalDateTime.of(date, time)
    return Audio(file, buildTitle(p.title, m).ifEmpty { file.baseName }, dateTime, folder.key)
  }
  return null
}

/** The files of [files] that the user's folders and patterns pick, read with them. */
fun describeAll(files: List<AudioFile>, folders: List<FolderSource>): List<Audio> =
    files.mapNotNull { f -> folders.firstOrNull { it.contains(f) }?.let { describe(f, it) } }
