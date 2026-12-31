package io.github.eternalbuilds.audiorecords.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.eternalbuilds.audiorecords.AudioRecordsApp
import kotlinx.serialization.Serializable

// The app's screens, as Navigation 3 keys. They are serializable, so the back stack survives
// rotation and the app being stopped in the background.

@Serializable data object LibraryKey : NavKey

@Serializable data object SettingsKey : NavKey

@Serializable data object FoldersKey : NavKey

@Serializable data class FolderKey(val path: String) : NavKey

/** A pattern of a folder; [index] is null for a new one. */
@Serializable data class PatternKey(val path: String, val index: Int?) : NavKey

@Composable
fun AudioRecordsRoot() {
  val backStack = rememberNavBackStack(LibraryKey)
  fun pop() {
    if (backStack.size > 1) backStack.removeLastOrNull()
  }
  val snackbar = remember { SnackbarHostState() }
  CompositionLocalProvider(LocalSnackbar provides snackbar) {
    NavDisplay(
        backStack = backStack,
        onBack = ::pop,
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider {
              entry<LibraryKey> { LibraryScreen(onOpenSettings = { backStack.add(SettingsKey) }) }
              entry<SettingsKey> { SettingsScreen(onOpenFolders = { backStack.add(FoldersKey) }, onBack = ::pop) }
              entry<FoldersKey> { FoldersScreen(onOpenFolder = { backStack.add(FolderKey(it)) }, onBack = ::pop) }
              entry<FolderKey> { key ->
                FolderScreen(
                    path = key.path,
                    onOpenPattern = { backStack.add(PatternKey(key.path, it)) },
                    onBack = ::pop,
                )
              }
              entry<PatternKey> { key -> PatternScreen(path = key.path, index = key.index, onClose = ::pop) }
            },
    )
  }
}

/** One Snackbar host for the whole app, so a message stays when its screen closes. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

/** A ViewModel built with the app's repositories. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AudioRecordsApp) -> VM,
): VM {
  val app = LocalContext.current.applicationContext as AudioRecordsApp
  return viewModel(key = key, factory = viewModelFactory { initializer { create(app) } })
}
