package io.github.eternalbuilds.kit.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

// ---------------------------------------------------------------------------------------------
// Helpers for automatic backups that any EternalBuilds app can use: when the next one is due,
// and reading and writing backup files in a folder the user chose with Android's folder picker.
// ---------------------------------------------------------------------------------------------

enum class Frequency {
  DAILY,
  WEEKLY,
  MONTHLY,
}

/** When automatic backups run. [dayOfWeek] is 1 (Monday) to 7; [dayOfMonth] 1 to 28. */
data class Schedule(
    val frequency: Frequency,
    val hour: Int,
    val minute: Int,
    val dayOfWeek: Int = 7,
    val dayOfMonth: Int = 1,
)

/** The first time after [now] that [schedule] asks for a backup, in [now]'s time zone. */
fun nextRun(now: ZonedDateTime, schedule: Schedule): ZonedDateTime {
  val time = LocalTime.of(schedule.hour.coerceIn(0, 23), schedule.minute.coerceIn(0, 59))
  val today = now.toLocalDate()
  fun at(date: java.time.LocalDate) = date.atTime(time).atZone(now.zone)
  return when (schedule.frequency) {
    Frequency.DAILY -> at(today).takeIf { it.isAfter(now) } ?: at(today.plusDays(1))
    Frequency.WEEKLY -> {
      val day = DayOfWeek.of(schedule.dayOfWeek.coerceIn(1, 7))
      at(today.with(TemporalAdjusters.nextOrSame(day))).takeIf { it.isAfter(now) }
          ?: at(today.with(TemporalAdjusters.next(day)))
    }
    Frequency.MONTHLY -> {
      val day = schedule.dayOfMonth.coerceIn(1, 28)
      at(today.withDayOfMonth(day)).takeIf { it.isAfter(now) } ?: at(today.plusMonths(1).withDayOfMonth(day))
    }
  }
}

class BackupFolderException(message: String) : Exception(message)

/** Keeps access to a folder chosen with ACTION_OPEN_DOCUMENT_TREE, across restarts. */
fun keepFolderAccess(context: Context, uri: Uri) {
  context.contentResolver.takePersistableUriPermission(
      uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
}

/** True when the app may still write to [uri]; false after a reinstall, an import or a revoke. */
fun canWriteFolder(context: Context, uri: String): Boolean =
    uri.isNotBlank() &&
        context.contentResolver.persistedUriPermissions.any { it.uri.toString() == uri && it.isWritePermission }

/** A readable name for a chosen folder, such as "Download/Backups". */
fun folderLabel(uri: String, internalStorage: String): String {
  if (uri.isBlank()) return ""
  val id = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(uri)) }.getOrNull() ?: return uri
  return id.substringAfter(':', id).ifBlank { internalStorage }
}

/** A file in a backup folder. */
data class FolderFile(val name: String, val uri: Uri)

/** The files in the folder [treeUri] whose names start with [prefix]. */
fun listFolder(context: Context, treeUri: Uri, prefix: String): List<FolderFile> {
  val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
  val out = mutableListOf<FolderFile>()
  context.contentResolver
      .query(
          children,
          arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
          null,
          null,
          null,
      )
      ?.use { c ->
        while (c.moveToNext()) {
          val name = c.getString(1) ?: continue
          if (name.startsWith(prefix)) out += FolderFile(name, DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0)))
        }
      }
  return out
}

/** Writes [text] as a new file named [name] in the folder [treeUri]. */
fun writeToFolder(context: Context, treeUri: Uri, name: String, mimeType: String, text: String) {
  val resolver = context.contentResolver
  val folder = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
  val file =
      runCatching { DocumentsContract.createDocument(resolver, folder, mimeType, name) }.getOrNull()
          ?: throw BackupFolderException("Can't write to the backup folder. Choose it again.")
  resolver.openOutputStream(file, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
      ?: throw BackupFolderException("Can't write to the backup folder.")
}

/**
 * Deletes the oldest of [files] beyond [keep]. Backup names carry their time, so the oldest
 * sort first by name.
 */
fun deleteOldest(context: Context, files: List<FolderFile>, keep: Int) {
  for (f in files.sortedByDescending { it.name }.drop(keep.coerceAtLeast(1))) {
    // One file that can't be deleted doesn't stop the others.
    try {
      DocumentsContract.deleteDocument(context.contentResolver, f.uri)
    } catch (_: Exception) {}
  }
}

/** Reads a whole text file. */
fun readText(context: Context, uri: Uri): String =
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        ?: throw BackupFolderException("Can't open this file.")
