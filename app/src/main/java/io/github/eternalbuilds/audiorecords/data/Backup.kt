package io.github.eternalbuilds.audiorecords.data

import android.content.Context
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.eternalbuilds.audiorecords.AudioRecordsApp
import io.github.eternalbuilds.kit.backup.Frequency
import io.github.eternalbuilds.kit.backup.Schedule
import io.github.eternalbuilds.kit.backup.deleteOldest
import io.github.eternalbuilds.kit.backup.listFolder
import io.github.eternalbuilds.kit.backup.nextRun
import io.github.eternalbuilds.kit.backup.writeToFolder
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ---------------------------------------------------------------------------------------------
// Export and import of the user's folders and patterns, and automatic exports to a folder. A
// backup is a small JSON file with no personal data: folder paths, patterns, the sort order and
// the automatic backup settings.
// ---------------------------------------------------------------------------------------------

/** Automatic exports. [folderUri] is a folder chosen with Android's folder picker. */
@Serializable
data class AutoExport(
    val enabled: Boolean = false,
    val folderUri: String = "",
    val frequency: Frequency = Frequency.WEEKLY,
    val hour: Int = 2,
    val minute: Int = 0,
    val dayOfWeek: Int = 7,
    val dayOfMonth: Int = 1,
    /** How many automatic exports to keep in the folder; older ones are deleted. */
    val keep: Int = 5,
    val lastRunAt: Long = 0,
    val lastOk: Boolean = true,
) {
  val schedule: Schedule
    get() = Schedule(frequency, hour, minute, dayOfWeek, dayOfMonth)
}

/** What a backup file holds. */
@Serializable
data class BackupFile(
    val app: String = APP_ID,
    val format: Int = 1,
    val createdAt: String = "",
    val folders: List<FolderSource> = emptyList(),
    val sort: Sort = Sort.NEWEST,
    /** The automatic backup settings, without when the last one ran. Null in older backups. */
    val autoExport: AutoExport? = null,
) {
  companion object {
    const val APP_ID = "io.github.eternalbuilds.audiorecords"
  }
}

class BackupFormatException : Exception("Not an AudioRecords backup")

private val json = Json {
  ignoreUnknownKeys = true
  prettyPrint = true
  encodeDefaults = true
}

/** Backup files start with this, so the folder's other files are never read or deleted. */
const val BACKUP_PREFIX = "AudioRecords-backup-"

private val NAME_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")

fun backupFileName(now: LocalDateTime = LocalDateTime.now()) = "$BACKUP_PREFIX${NAME_TIME.format(now)}.json"

fun encodeBackup(settings: AppSettings, now: LocalDateTime = LocalDateTime.now()): String =
    json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            createdAt = now.toString(),
            folders = settings.folders,
            sort = settings.sort,
            autoExport = settings.autoExport.copy(lastRunAt = 0, lastOk = true),
        ),
    )

fun decodeBackup(text: String): BackupFile {
  val file = runCatching { json.decodeFromString(BackupFile.serializer(), text) }.getOrNull()
  if (file == null || file.app != BackupFile.APP_ID) throw BackupFormatException()
  return file
}

/**
 * Settings after importing [file]: its folders, sort order and automatic backup settings replace
 * the current ones. [canWrite] says whether this phone can still write to a folder; when it
 * can't, as on a new phone, the folder is left empty and automatic backups stay off until one is
 * chosen. An older backup without them keeps this phone's.
 */
fun AppSettings.withImport(file: BackupFile, canWrite: (String) -> Boolean = { false }) =
    copy(
        folders = file.folders,
        sort = file.sort,
        onboarded = true,
        autoExport =
            file.autoExport?.let { a ->
              val usable = a.folderUri.isNotBlank() && canWrite(a.folderUri)
              a.copy(
                  folderUri = if (usable) a.folderUri else "",
                  enabled = a.enabled && usable,
                  lastRunAt = autoExport.lastRunAt,
                  lastOk = autoExport.lastOk,
              )
            } ?: autoExport,
    )

private const val SCHEDULED_WORK = "auto-export"
private const val NOW_WORK = "auto-export-now"
private const val SCHEDULED_TAG = "scheduled"

/**
 * Schedules the next automatic export, or cancels it when they are off. [keepPending] leaves a
 * scheduled run alone, as at app start, so a run that is due is not pushed back.
 */
suspend fun scheduleAutoExport(context: Context, keepPending: Boolean = false, fromWorker: Boolean = false) {
  val app = context.applicationContext as AudioRecordsApp
  val auto = app.settings.settings.first().autoExport
  val manager = WorkManager.getInstance(app)
  if (!auto.enabled || auto.folderUri.isBlank()) {
    manager.cancelUniqueWork(SCHEDULED_WORK)
    return
  }
  val now = ZonedDateTime.now()
  val delay = Duration.between(now, nextRun(now, auto.schedule)).toMillis().coerceAtLeast(0)
  manager.enqueueUniqueWork(
      SCHEDULED_WORK,
      when {
        keepPending -> ExistingWorkPolicy.KEEP
        // From inside a scheduled run, REPLACE would cancel that very run.
        fromWorker -> ExistingWorkPolicy.APPEND_OR_REPLACE
        else -> ExistingWorkPolicy.REPLACE
      },
      OneTimeWorkRequestBuilder<AutoExportWorker>()
          .setInitialDelay(delay, TimeUnit.MILLISECONDS)
          .addTag(SCHEDULED_TAG)
          .build(),
  )
}

/** Runs an automatic export right away, for "Export now to folder". */
fun runAutoExportNow(context: Context) {
  WorkManager.getInstance(context.applicationContext)
      .enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<AutoExportWorker>().build())
}

/** Writes one export to the folder, deletes the oldest beyond the number to keep, and reschedules. */
class AutoExportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val app = applicationContext as AudioRecordsApp
    val settings = app.settings.settings.first()
    val auto = settings.autoExport
    val ok =
        runCatching {
              withContext(Dispatchers.IO) {
                val folder = auto.folderUri.toUri()
                writeToFolder(app, folder, backupFileName(), "application/json", encodeBackup(settings))
                deleteOldest(app, listFolder(app, folder, BACKUP_PREFIX), auto.keep)
              }
            }
            .isSuccess
    app.settings.update { it.copy(autoExport = it.autoExport.copy(lastRunAt = System.currentTimeMillis(), lastOk = ok)) }
    // The next run is scheduled whatever happened, so one failure does not stop the schedule.
    scheduleAutoExport(app, fromWorker = SCHEDULED_TAG in tags)
    return Result.success()
  }
}
