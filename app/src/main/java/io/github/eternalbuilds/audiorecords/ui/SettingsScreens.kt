package io.github.eternalbuilds.audiorecords.ui

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eternalbuilds.audiorecords.R

/** A page with a back arrow and a title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
  val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
  Scaffold(
      modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
      snackbarHost = { SnackbarHost(LocalSnackbar.current) },
      floatingActionButton = floatingActionButton,
      topBar = {
        androidx.compose.material3.LargeTopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
              IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            },
            scrollBehavior = scroll,
        )
      },
      content = content,
  )
}

@Composable
fun SettingsScreen(onOpenFolders: () -> Unit, onBack: () -> Unit) {
  val context = LocalContext.current
  val sourceUrl = stringResource(R.string.source_url)
  val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }
  SubPage(stringResource(R.string.settings), onBack) { padding ->
    LazyColumn(contentPadding = padding) {
      item {
        ListItem(
            modifier = Modifier.clickable(onClick = onOpenFolders),
            leadingContent = { Icon(Icons.Default.Folder, null) },
            headlineContent = { Text(stringResource(R.string.folders_title)) },
            supportingContent = { Text(stringResource(R.string.folders_summary)) },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
        )
      }
      item {
        ListItem(
            leadingContent = { Icon(Icons.Default.Info, null) },
            headlineContent = { Text(stringResource(R.string.app_name)) },
            supportingContent = { Text(stringResource(R.string.version, version)) },
        )
      }
      item {
        ListItem(
            modifier =
                Modifier.clickable {
                  context.startActivity(Intent(Intent.ACTION_VIEW, sourceUrl.toUri()))
                },
            leadingContent = { Icon(Icons.Default.Code, null) },
            headlineContent = { Text(stringResource(R.string.source_code)) },
            supportingContent = { Text(stringResource(R.string.source_summary)) },
        )
      }
    }
  }
}

@Composable
fun FoldersScreen(onOpenFolder: (String) -> Unit, onBack: () -> Unit) {
  val context = LocalContext.current
  val vm = appViewModel { FoldersViewModel(it.audio, it.settings) }
  val folders by vm.folders.collectAsStateWithLifecycle()
  val counts by vm.patternCounts.collectAsStateWithLifecycle()
  SubPage(stringResource(R.string.folders_title), onBack) { padding ->
    val list = folders
    if (list == null) {
      Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
      return@SubPage
    }
    LazyColumn(contentPadding = padding) {
      item {
        Text(
            stringResource(R.string.folders_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
      if (list.isEmpty()) {
        item { Text(stringResource(R.string.no_audio), Modifier.padding(16.dp)) }
      }
      items(list, key = { it.path }) { folder ->
        val patterns = counts[folder.path] ?: 0
        ListItem(
            modifier = Modifier.clickable { onOpenFolder(folder.path) },
            leadingContent = {
              Icon(
                  if (folder.hidden) Icons.Default.FolderOff else Icons.Default.Folder,
                  null,
                  tint = if (folder.hidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
              )
            },
            headlineContent = { Text(folderName(folder.path)) },
            supportingContent = {
              Column {
                Text(folder.path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(
                            pluralStringResource(R.plurals.audio_count, folder.count, folder.count),
                            formatSize(context, folder.sizeBytes),
                            if (patterns == 0) stringResource(R.string.no_patterns)
                            else pluralStringResource(R.plurals.pattern_count, patterns, patterns),
                        )
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                )
              }
            },
            trailingContent = {
              Switch(
                  checked = !folder.hidden,
                  onCheckedChange = { vm.setHidden(folder.path, !it) },
              )
            },
        )
      }
    }
  }
}

@Composable
fun FolderScreen(path: String, onOpenPattern: (Int?) -> Unit, onBack: () -> Unit) {
  val vm = appViewModel(key = "folder:$path") { FolderViewModel(it.audio, it.settings, path) }
  val state by vm.state.collectAsStateWithLifecycle()
  SubPage(
      folderName(path),
      onBack,
      floatingActionButton = {
        ExtendedFloatingActionButton(
            onClick = { onOpenPattern(null) },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text(stringResource(R.string.add_pattern)) },
        )
      },
  ) { padding ->
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), modifier = Modifier.padding(top = padding.calculateTopPadding())) {
      item {
        ListItem(
            headlineContent = { Text(stringResource(R.string.show_folder)) },
            supportingContent = { Text(path) },
            trailingContent = { Switch(checked = !state.folder.hidden, onCheckedChange = { vm.setHidden(!it) }) },
        )
      }
      item { SectionTitle(stringResource(R.string.patterns)) }
      item {
        Text(
            stringResource(R.string.patterns_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
      }
      val patterns = state.folder.patterns
      if (patterns.isEmpty()) {
        item {
          Text(
              stringResource(R.string.no_patterns_yet),
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(16.dp),
          )
        }
      }
      itemsIndexed(patterns) { i, p ->
        val matched = state.names.count { p.compiled?.match(it) != null }
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { onOpenPattern(i) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
          Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(p.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
              Spacer(Modifier.height(4.dp))
              Text(
                  if (p.compiled == null) stringResource(R.string.pattern_invalid)
                  else pluralStringResource(R.plurals.pattern_matches, state.names.size, matched, state.names.size),
                  style = MaterialTheme.typography.bodySmall,
                  color = if (p.compiled == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (patterns.size > 1) {
              Column {
                IconButton(onClick = { vm.move(i, -1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                  Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.move_up))
                }
                IconButton(onClick = { vm.move(i, 1) }, enabled = i < patterns.lastIndex, modifier = Modifier.size(36.dp)) {
                  Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.move_down))
                }
              }
            }
          }
        }
      }
      item { SectionTitle(stringResource(R.string.files_in_folder)) }
      val unmatched = state.names.count { n -> patterns.none { it.compiled?.match(n) != null } }
      if (patterns.isNotEmpty() && unmatched > 0) {
        item {
          Text(
              pluralStringResource(R.plurals.unmatched, unmatched, unmatched),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
      items(state.names.take(50)) { name ->
        val p = patterns.firstOrNull { it.compiled?.match(name) != null }
        ListItem(
            leadingContent = {
              Icon(Icons.Default.TextFields, null, tint = if (p != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            },
            headlineContent = { Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) },
        )
      }
    }
  }
}

@Composable
fun SectionTitle(text: String) {
  Text(
      text,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
  )
}
