package io.github.eternalbuilds.audiorecords.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// The icon's violet, for phones without Material You colours (Android 10 and 11).
private val Light =
    lightColorScheme(
        primary = Color(0xFF5B3CE0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE6DEFF),
        onPrimaryContainer = Color(0xFF1B0063),
        secondary = Color(0xFF5F5B71),
        secondaryContainer = Color(0xFFE5DFF9),
        onSecondaryContainer = Color(0xFF1C192B),
        tertiary = Color(0xFF7C5264),
        background = Color(0xFFFDF8FF),
        surface = Color(0xFFFDF8FF),
        surfaceContainerLow = Color(0xFFF8F2FD),
        surfaceContainer = Color(0xFFF2ECF7),
        surfaceContainerHigh = Color(0xFFECE6F1),
    )

private val Dark =
    darkColorScheme(
        primary = Color(0xFFCABEFF),
        onPrimary = Color(0xFF2F009C),
        primaryContainer = Color(0xFF451EC7),
        onPrimaryContainer = Color(0xFFE6DEFF),
        secondary = Color(0xFFC8C3DC),
        secondaryContainer = Color(0xFF474459),
        onSecondaryContainer = Color(0xFFE5DFF9),
        tertiary = Color(0xFFEDB8CD),
        background = Color(0xFF141318),
        surface = Color(0xFF141318),
        surfaceContainerLow = Color(0xFF1C1B21),
        surfaceContainer = Color(0xFF201F25),
        surfaceContainerHigh = Color(0xFF2B292F),
    )

@Composable
fun AudioRecordsTheme(content: @Composable () -> Unit) {
  val dark = isSystemInDarkTheme()
  val colors =
      when {
        // Material You: the phone's own colours, from Android 12.
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        dark -> Dark
        else -> Light
      }
  MaterialTheme(colorScheme = colors, content = content)
}
