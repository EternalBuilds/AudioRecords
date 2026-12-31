package io.github.eternalbuilds.audiorecords.ui

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.audiorecords.data.FolderSource
import io.github.eternalbuilds.kit.ui.Banner
import io.github.eternalbuilds.kit.ui.BannerTone
import io.github.eternalbuilds.kit.ui.Chevron
import io.github.eternalbuilds.kit.ui.Footer
import io.github.eternalbuilds.kit.ui.RowDivider
import io.github.eternalbuilds.kit.ui.SectionCard
import io.github.eternalbuilds.kit.ui.SectionHeader
import io.github.eternalbuilds.kit.ui.SettingsPage
import io.github.eternalbuilds.kit.ui.pageBackground
import io.github.eternalbuilds.kit.ui.transparentListItem

@Composable
fun SettingsScreen(onOpenFolders: () -> Unit, onOpenBackup: () -> Unit, onBack: () -> Unit) {
  val context = LocalContext.current
  val sourceUrl = stringResource(R.string.source_url)
  val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }
  SettingsPage(stringResource(R.string.settings), onBack, LocalSnackbar.current) {
    SectionHeader(stringResource(R.string.section_library))
    SectionCard {
      ListItem(
          modifier = Modifier.clickable(onClick = onOpenFolders),
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Folder, null) },
          headlineContent = { Text(stringResource(R.string.folders_title)) },
          trailingContent = { Chevron() },
      )
    }
    SectionHeader(stringResource(R.string.section_data))
    SectionCard {
      ListItem(
          modifier = Modifier.clickable(onClick = onOpenBackup),
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Backup, null) },
          headlineContent = { Text(stringResource(R.string.backup_title)) },
          trailingContent = { Chevron() },
      )
    }
    SectionHeader(stringResource(R.string.section_about))
    SectionCard {
      ListItem(
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Info, null) },
          headlineContent = { Text(stringResource(R.string.app_name)) },
          supportingContent = { Text(stringResource(R.string.version, version)) },
      )
      RowDivider()
      ListItem(
          modifier = Modifier.clickable { context.startActivity(Intent(Intent.ACTION_VIEW, sourceUrl.toUri())) },
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Code, null) },
          headlineContent = { Text(stringResource(R.string.source_code)) },
          supportingContent = { Text(stringResource(R.string.source_summary)) },
      )
    }
  }
}

/** Turns a folder chosen with Android's folder picker into a MediaStore volume and path. */
private fun treeToFolder(uri: Uri): Pair<String, String>? {
  val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
  val volume = id.substringBefore(':', "")
  if (volume.isEmpty()) return null
  val path = id.substringAfter(':').trim('/')
  return (if (volume == "primary") FolderSource.PRIMARY_VOLUME else volume.lowercase()) to (if (path.isEmpty()) "" else "$path/")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(setup: Boolean, onOpenFolder: (String) -> Unit, onBack: () -> Unit) {
  val vm = appViewModel { FoldersViewModel(it.audio, it.settings) }
  val backup = appViewModel(key = "backup") { BackupViewModel(it) }
  val state by vm.state.collectAsStateWithLifecycle()
  val snackbar = LocalSnackbar.current
  val res = LocalResources.current
  val message by backup.message.collectAsStateWithLifecycle()
  LaunchedEffect(message) {
    message?.let {
      backup.messageShown()
      snackbar.showSnackbar(res.getString(it))
    }
  }
  var adding by rememberSaveable { mutableStateOf(false) }
  fun add(volume: String, path: String) {
    adding = false
    onOpenFolder(vm.add(volume, path))
  }
  val browse =
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(::treeToFolder)?.let { (v, p) -> add(v, p) }
      }
  val restoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), backup::import)

  SettingsPage(
      stringResource(if (setup) R.string.setup_title else R.string.folders_title),
      onBack,
      snackbar,
      bottomBar = {
        if (setup) {
          Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Button(onClick = onBack, enabled = state.rows.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(52.dp)) {
              Text(stringResource(R.string.done))
            }
          }
        }
      },
  ) {
    if (setup) {
      Text(
          stringResource(R.string.setup_text),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(start = 4.dp, top = 8.dp),
      )
    }
    SectionHeader(stringResource(R.string.folders))
    SectionCard {
      if (!state.loaded) {
        ListItem(colors = transparentListItem(), headlineContent = { Text(stringResource(R.string.counting)) })
        RowDivider()
      }
      state.rows.forEachIndexed { i, row ->
        if (i > 0) RowDivider()
        ListItem(
            modifier = Modifier.clickable { onOpenFolder(row.folder.key) },
            colors = transparentListItem(),
            leadingContent = { Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.primary) },
            // The path names the folder; the line below says what it shows.
            headlineContent = { Text(folderPath(row.folder), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
              Text(
                  if (row.folder.patterns.isEmpty()) stringResource(R.string.no_patterns)
                  else
                      pluralStringResource(R.plurals.patterns_and_shown, row.folder.patterns.size, row.folder.patterns.size) +
                          " · " + pluralStringResource(R.plurals.shown_of_files, row.total, row.shown, row.total),
                  color = if (row.folder.patterns.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            trailingContent = { Chevron() },
        )
      }
      if (state.rows.isNotEmpty()) RowDivider()
      ListItem(
          modifier = Modifier.clickable { adding = true },
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.CreateNewFolder, null, tint = MaterialTheme.colorScheme.primary) },
          headlineContent = { Text(stringResource(R.string.add_folder), color = MaterialTheme.colorScheme.primary) },
      )
    }
    Footer(stringResource(R.string.folders_footer))

    if (setup) {
      SectionHeader(stringResource(R.string.restore))
      SectionCard {
        ListItem(
            modifier = Modifier.clickable { restoreFile.launch(arrayOf("application/json", "application/octet-stream")) },
            colors = transparentListItem(),
            leadingContent = { Icon(Icons.Outlined.FileDownload, null) },
            headlineContent = { Text(stringResource(R.string.import_file)) },
        )
      }
    }
  }

  if (adding) {
    // Opened fully, so the folder picker button below the list is never cut off.
    ModalBottomSheet(
        onDismissRequest = { adding = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = pageBackground(),
    ) {
      Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Text(stringResource(R.string.add_folder), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp))
        if (state.candidates.isNotEmpty()) {
          SectionHeader(stringResource(R.string.folders_with_audio))
          SectionCard {
            LazyColumn(Modifier.fillMaxWidth().height((state.candidates.size.coerceAtMost(5) * 72).dp)) {
              items(state.candidates, key = { it.volume + ":" + it.path }) { c ->
                ListItem(
                    modifier = Modifier.clickable { add(c.volume, c.path) },
                    colors = transparentListItem(),
                    leadingContent = { Icon(Icons.Outlined.Folder, null) },
                    headlineContent = { Text(folderName(c.path)) },
                    supportingContent = {
                      Text(
                          c.path.ifEmpty { "/" } + " · " + pluralStringResource(R.plurals.audio_count, c.count, c.count),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                      )
                    },
                )
              }
            }
          }
        }
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(onClick = { browse.launch(null) }, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text(stringResource(R.string.browse_folder))
        }
      }
    }
  }
}

/** "Recordings/Call", with the memory card named when it is not on the phone's storage. */
@Composable
fun folderPath(folder: FolderSource): String {
  val path = folder.path.trimEnd('/').ifEmpty { "/" }
  return if (folder.volume.equals(FolderSource.PRIMARY_VOLUME, true)) path
  else stringResource(R.string.on_card, path, folder.volume.uppercase())
}

@Composable
fun FolderScreen(folderKey: String, onOpenPattern: (Int?) -> Unit, onBack: () -> Unit) {
  val vm = appViewModel(key = "folder:$folderKey") { FolderViewModel(it.audio, it.settings, folderKey) }
  val state by vm.state.collectAsStateWithLifecycle()
  var confirmRemove by rememberSaveable { mutableStateOf(false) }
  val folder = state.folder
  // Once removed, this page has nothing left to show. A folder just added may not be saved yet,
  // so the page only closes after it has seen the folder.
  var seen by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(folder) {
    if (folder != null) seen = true else if (seen) onBack()
  }
  if (folder == null) return
  SettingsPage(folderName(folder.path), onBack, LocalSnackbar.current) {
    Text(
        folderPath(folder),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
    if (folder.patterns.isEmpty()) {
      Spacer(Modifier.height(16.dp))
      Banner(BannerTone.WARN, stringResource(R.string.no_patterns_title), stringResource(R.string.no_patterns_text))
    }
    SectionHeader(stringResource(R.string.patterns))
    SectionCard {
      folder.patterns.forEachIndexed { i, p ->
        if (i > 0) RowDivider()
        ListItem(
            modifier = Modifier.clickable { onOpenPattern(i) },
            colors = transparentListItem(),
            leadingContent = { Icon(Icons.Outlined.TextFields, null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(p.pattern, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium) },
            supportingContent = {
              Column {
                Text(stringResource(R.string.title_is, p.title))
                Text(
                    if (p.compiled == null) stringResource(R.string.pattern_invalid)
                    else pluralStringResource(R.plurals.picks_files, state.names.size, state.picked.getOrElse(i) { 0 }, state.names.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (p.compiled == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            },
            trailingContent =
                if (folder.patterns.size > 1) {
                  {
                    Column {
                      IconButton(onClick = { vm.move(i, -1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up))
                      }
                      IconButton(onClick = { vm.move(i, 1) }, enabled = i < folder.patterns.lastIndex, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down))
                      }
                    }
                  }
                } else null,
        )
      }
      if (folder.patterns.isNotEmpty()) RowDivider()
      ListItem(
          modifier = Modifier.clickable { onOpenPattern(null) },
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary) },
          headlineContent = { Text(stringResource(R.string.add_pattern), color = MaterialTheme.colorScheme.primary) },
      )
    }
    Footer(stringResource(R.string.patterns_footer))

    SectionHeader(stringResource(R.string.folder))
    SectionCard {
      ListItem(
          modifier = Modifier.clickable { confirmRemove = true },
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
          headlineContent = { Text(stringResource(R.string.remove_folder), color = MaterialTheme.colorScheme.error) },
      )
    }
  }

  if (confirmRemove) {
    AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text(stringResource(R.string.remove_folder_title)) },
        text = { Text(stringResource(R.string.remove_folder_text)) },
        confirmButton = {
          TextButton(onClick = {
            confirmRemove = false
            vm.removeFolder()
          }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
  }
}
