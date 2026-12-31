package io.github.eternalbuilds.audiorecords

import android.app.Application
import io.github.eternalbuilds.audiorecords.data.AudioRepository
import io.github.eternalbuilds.audiorecords.data.DataStoreSettingsRepository
import io.github.eternalbuilds.audiorecords.data.MediaStoreAudioRepository
import io.github.eternalbuilds.audiorecords.data.SettingsRepository

/** Holds the app's repositories, one of each for the whole app. */
class AudioRecordsApp : Application() {
  val audio: AudioRepository by lazy { MediaStoreAudioRepository(this) }
  val settings: SettingsRepository by lazy { DataStoreSettingsRepository(this) }
}
