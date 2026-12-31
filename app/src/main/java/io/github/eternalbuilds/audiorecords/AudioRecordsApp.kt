package io.github.eternalbuilds.audiorecords

import android.app.Application
import io.github.eternalbuilds.audiorecords.data.AudioRepository
import io.github.eternalbuilds.audiorecords.data.DataStoreSettingsRepository
import io.github.eternalbuilds.audiorecords.data.MediaStoreAudioRepository
import io.github.eternalbuilds.audiorecords.data.SettingsRepository
import io.github.eternalbuilds.audiorecords.data.scheduleAutoExport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the app's repositories, one of each for the whole app. */
class AudioRecordsApp : Application() {
  val audio: AudioRepository by lazy { MediaStoreAudioRepository(this) }
  val settings: SettingsRepository by lazy { DataStoreSettingsRepository(this) }

  /** For work that outlives a screen, such as scheduling the next automatic export. */
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  override fun onCreate() {
    super.onCreate()
    // Makes sure an automatic export is scheduled, without moving one that is already due.
    scope.launch { scheduleAutoExport(this@AudioRecordsApp, keepPending = true) }
  }
}
