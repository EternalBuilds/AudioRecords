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
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.kit.ui.LicensesPage
import kotlinx.serialization.Serializable

// The app's screens, as Navigation 3 keys. They are serializable, so the back stack survives
// rotation and the app being stopped in the background.

@Serializable data object LibraryKey : NavKey

@Serializable data object SettingsKey : NavKey

/** [setup] is the first-run version, with a Done button and the restore options. */
@Serializable data class FoldersKey(val setup: Boolean = false) : NavKey

/** A folder, by [io.github.eternalbuilds.audiorecords.data.FolderSource.key]. */
@Serializable data class FolderKey(val key: String) : NavKey

/** A pattern of a folder; [index] is null for a new one. */
@Serializable data class PatternKey(val key: String, val index: Int?) : NavKey

@Serializable data object BackupKey : NavKey

@Serializable data object AutoExportKey : NavKey

@Serializable data object LicensesKey : NavKey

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
              entry<LibraryKey> {
                LibraryScreen(
                    onOpenSettings = { backStack.add(SettingsKey) },
                    onOpenSetup = { backStack.add(FoldersKey(setup = true)) },
                    onOpenFolders = { backStack.add(FoldersKey()) },
                    onOpenBackup = { backStack.add(BackupKey) },
                )
              }
              entry<SettingsKey> {
                SettingsScreen(
                    onOpenFolders = { backStack.add(FoldersKey()) },
                    onOpenBackup = { backStack.add(BackupKey) },
                    onOpenLicenses = { backStack.add(LicensesKey) },
                    onBack = ::pop,
                )
              }
              entry<LicensesKey> { LicensesPage(R.raw.aboutlibraries, onBack = ::pop) }
              entry<FoldersKey> { key ->
                FoldersScreen(
                    setup = key.setup,
                    onOpenFolder = { backStack.add(FolderKey(it)) },
                    onBack = ::pop,
                )
              }
              entry<FolderKey> { key ->
                FolderScreen(
                    folderKey = key.key,
                    onOpenPattern = { backStack.add(PatternKey(key.key, it)) },
                    onBack = ::pop,
                )
              }
              entry<PatternKey> { key -> PatternScreen(folderKey = key.key, index = key.index, onClose = ::pop) }
              entry<BackupKey> { BackupScreen(onOpenSetup = { backStack.add(AutoExportKey) }, onBack = ::pop) }
              entry<AutoExportKey> { AutoExportScreen(onBack = ::pop) }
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
