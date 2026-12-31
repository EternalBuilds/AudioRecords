package io.github.eternalbuilds.audiorecords

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.eternalbuilds.audiorecords.ui.AudioRecordsRoot
import io.github.eternalbuilds.audiorecords.ui.theme.AudioRecordsTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    setContent { AudioRecordsTheme { AudioRecordsRoot() } }
  }
}
