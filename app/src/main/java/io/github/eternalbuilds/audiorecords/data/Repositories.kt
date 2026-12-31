package io.github.eternalbuilds.audiorecords.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The device's audio files. */
interface AudioRepository {
  /** Every audio file, read again whenever MediaStore changes or [refresh] is called. */
  val files: Flow<List<AudioFile>>

  fun refresh()

  fun uri(file: AudioFile): Uri

  /** Deletes directly; only possible on Android 10, where the app has legacy storage access. */
  suspend fun delete(files: List<AudioFile>): Int
}

/** Everything the user set up. */
@Serializable
data class AppSettings(
    /** The folders to show audio from. None at first: the user adds each one. */
    val folders: List<FolderSource> = emptyList(),
    val sort: Sort = Sort.NEWEST,
    /** False until the first-run folder setup has been shown. */
    val onboarded: Boolean = false,
    val autoExport: AutoExport = AutoExport(),
) {
  fun folder(key: String) = folders.firstOrNull { it.key == key }
}

interface SettingsRepository {
  val settings: Flow<AppSettings>

  suspend fun update(transform: (AppSettings) -> AppSettings)
}

class MediaStoreAudioRepository(private val context: Context) : AudioRepository {
  private val collection: Uri = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
  private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  private val changes: Flow<Unit> = callbackFlow {
    val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
          override fun onChange(selfChange: Boolean) {
            trySend(Unit)
          }
        }
    context.contentResolver.registerContentObserver(collection, true, observer)
    awaitClose { context.contentResolver.unregisterContentObserver(observer) }
  }

  override val files: Flow<List<AudioFile>> =
      merge(changes, refreshes)
          .onStart { emit(Unit) }
          .conflate()
          .map { query() }
          .distinctUntilChanged()
          .flowOn(Dispatchers.IO)

  override fun refresh() {
    refreshes.tryEmit(Unit)
  }

  override fun uri(file: AudioFile): Uri = ContentUris.withAppendedId(collection, file.id)

  override suspend fun delete(files: List<AudioFile>): Int =
      kotlinx.coroutines.withContext(Dispatchers.IO) {
        files.sumOf { context.contentResolver.delete(uri(it), null, null) }
      }

  private fun query(): List<AudioFile> {
    val columns =
        arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.VOLUME_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
        )
    val out = mutableListOf<AudioFile>()
    // Without the permission, MediaStore only returns this app's own files: none.
    val cursor =
        try {
          context.contentResolver.query(collection, columns, null, null, null)
        } catch (_: SecurityException) {
          null
        } ?: return out
    cursor.use { c ->
      while (c.moveToNext()) {
        val name = c.getString(1) ?: continue
        out +=
            AudioFile(
                id = c.getLong(0),
                fileName = name,
                volume = c.getString(7) ?: FolderSource.PRIMARY_VOLUME,
                folder = c.getString(2) ?: "",
                sizeBytes = c.getLong(3),
                durationMs = c.getLong(4),
                added = Instant.ofEpochSecond(c.getLong(8)),
                modified = Instant.ofEpochSecond(c.getLong(5)),
                mimeType = c.getString(6) ?: "audio/*",
            )
      }
    }
    return out
  }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {
  private val store = context.applicationContext.dataStore
  // "config" rather than the first build's "settings", whose folders had another shape.
  private val key = stringPreferencesKey("config")
  private val json = Json { ignoreUnknownKeys = true }

  override val settings: Flow<AppSettings> =
      store.data.map { prefs ->
        prefs[key]?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }
            ?: AppSettings()
      }

  override suspend fun update(transform: (AppSettings) -> AppSettings) {
    store.edit { prefs ->
      val current =
          prefs[key]?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }
              ?: AppSettings()
      prefs[key] = json.encodeToString(AppSettings.serializer(), transform(current))
    }
  }
}
