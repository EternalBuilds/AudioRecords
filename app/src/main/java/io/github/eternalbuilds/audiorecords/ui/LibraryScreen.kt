package io.github.eternalbuilds.audiorecords.ui

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.audiorecords.data.Audio
import io.github.eternalbuilds.audiorecords.data.Filter
import io.github.eternalbuilds.audiorecords.data.Sort
import io.github.eternalbuilds.kit.ui.Banner
import io.github.eternalbuilds.kit.ui.BannerTone
import io.github.eternalbuilds.kit.ui.FastScroller
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The permissions needed to read (and, on Android 10, delete) audio files. */
private val storagePermissions: Array<String> =
    when {
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
      else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

private fun hasStorage(context: Context) =
    storagePermissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpenSettings: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenBackup: () -> Unit,
) {
  val context = LocalContext.current
  val res = LocalResources.current
  val vm = appViewModel { LibraryViewModel(it.audio, it.settings) }
  val state by vm.state.collectAsStateWithLifecycle()
  val currentFilter by vm.currentFilter.collectAsStateWithLifecycle()
  val snackbar = LocalSnackbar.current
  val scope = rememberCoroutineScope()
  fun message(text: String) {
    scope.launch { snackbar.showSnackbar(text) }
  }

  // Storage access, checked again whenever the app comes back, as it can change in Settings.
  var granted by remember { mutableStateOf(hasStorage(context)) }
  var askedOnce by rememberSaveable { mutableStateOf(false) }
  val permissionLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        askedOnce = true
        granted = hasStorage(context)
        if (granted) vm.refresh()
      }
  // The first time, once audio can be read, the folder setup opens: nothing is shown until the
  // user adds folders and patterns, or restores them from a backup.
  LaunchedEffect(granted, state.loaded, state.onboarded) {
    if (granted && state.loaded && !state.onboarded) {
      vm.setOnboarded()
      onOpenSetup()
    }
  }
  LifecycleResumeEffect(Unit) {
    val now = hasStorage(context)
    if (now != granted) {
      granted = now
      vm.refresh()
    }
    onPauseOrDispose {}
  }

  // Deleting: Android 11 and later ask through a system dialog.
  var confirmDelete by rememberSaveable { mutableStateOf(false) }
  // Counted when the request starts: the list updates before the result comes back.
  var deleting by rememberSaveable { mutableIntStateOf(0) }
  val deleteLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
          message(res.getQuantityString(R.plurals.deleted, deleting, deleting))
          vm.clearSelection()
          vm.refresh()
        }
      }
  fun delete() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val uris = state.selectedAudios.map { vm.uri(it.file) }
      deleting = uris.size
      val request = MediaStore.createDeleteRequest(context.contentResolver, uris)
      deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
    } else {
      confirmDelete = true
    }
  }

  fun play(audio: Audio) {
    val intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(vm.uri(audio.file), audio.file.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
      context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
      message(res.getString(R.string.no_player))
    }
  }

  fun share() {
    val audios = state.selectedAudios
    val uris = ArrayList<Uri>(audios.map { vm.uri(it.file) })
    if (uris.isEmpty()) return
    val intent =
        if (uris.size == 1) {
          Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(audios[0].file.mimeType)
        } else {
          Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).setType("audio/*")
        }
    // The ClipData lets the receiving app read every file, not only the first.
    intent.clipData = ClipData.newUri(context.contentResolver, "audio", uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, null))
  }

  BackHandler(enabled = state.selecting) { vm.clearSelection() }

  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
  Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      snackbarHost = { SnackbarHost(snackbar) },
      topBar = {
        AnimatedContent(state.selecting, label = "top bar") { selecting ->
          if (selecting) {
            TopAppBar(
                navigationIcon = {
                  IconButton(onClick = vm::clearSelection) { Icon(Icons.Default.Close, stringResource(R.string.clear_selection)) }
                },
                // The total size sits under the count, so the bottom bar has room for its
                // buttons even with large text.
                title = {
                  Column {
                    Text(pluralStringResource(R.plurals.selected, state.selected.size, state.selected.size), maxLines = 1)
                    Text(
                        stringResource(R.string.total_size, formatSize(context, state.selectedBytes)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                  }
                },
                actions = {
                  IconButton(onClick = vm::selectAll) { Icon(Icons.Default.SelectAll, stringResource(R.string.select_all)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            )
          } else {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.SemiBold) },
                actions = {
                  IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) }
                },
                scrollBehavior = scrollBehavior,
            )
          }
        }
      },
      bottomBar = {
        AnimatedVisibility(state.selecting) {
          BottomAppBar {
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = ::share, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Share, null, Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.share), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = ::delete,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) {
              Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.delete), maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
          }
        }
      },
  ) { padding ->
    if (!granted) {
      PermissionNeeded(
          modifier = Modifier.padding(padding),
          denied = askedOnce,
          onAllow = {
            val activity = context as? Activity
            val canAsk = !askedOnce || storagePermissions.any { activity?.shouldShowRequestPermissionRationale(it) == true }
            if (canAsk) {
              permissionLauncher.launch(storagePermissions)
            } else {
              context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }
          },
      )
      return@Scaffold
    }
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) {
      if (refreshing) {
        vm.refresh()
        delay(600)
        refreshing = false
      }
    }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refreshing = true }, modifier = Modifier.padding(padding).fillMaxSize()) {
      Column(Modifier.fillMaxSize()) {
        if (!state.selecting) {
          Filters(
              state = state,
              f = currentFilter,
              onFilter = vm::setFilter,
              onSort = vm::setSort,
          )
        }
        if (state.autoExportFailed && !state.selecting) {
          Banner(
              BannerTone.ERROR,
              stringResource(R.string.auto_export_failed),
              stringResource(R.string.auto_export_failed_text),
              action = stringResource(R.string.fix),
              onAction = onOpenBackup,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }
        AudioList(state = state, onPlay = ::play, onToggle = vm::toggle, onOpenFolders = onOpenFolders)
      }
    }
  }

  if (confirmDelete) {
    val n = state.selected.size
    AlertDialog(
        onDismissRequest = { confirmDelete = false },
        icon = { Icon(Icons.Default.Delete, null) },
        title = { Text(pluralStringResource(R.plurals.delete_title, n, n)) },
        text = { Text(stringResource(R.string.delete_text, formatSize(context, state.selectedBytes))) },
        confirmButton = {
          TextButton(onClick = {
            confirmDelete = false
            vm.deleteSelected { deleted -> message(res.getQuantityString(R.plurals.deleted, deleted, deleted)) }
          }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
  }
}

@Composable
private fun PermissionNeeded(modifier: Modifier, denied: Boolean, onAllow: () -> Unit) {
  Column(
      modifier.fillMaxSize().padding(32.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(96.dp)) {
      Box(contentAlignment = Alignment.Center) {
        Icon(Icons.Default.LibraryMusic, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
      }
    }
    Spacer(Modifier.height(24.dp))
    Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(if (denied) R.string.permission_denied else R.string.permission_text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = onAllow) { Text(stringResource(R.string.allow_access)) }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Filters(
    state: LibraryViewModel.UiState,
    f: Filter,
    onFilter: ((Filter) -> Filter) -> Unit,
    onSort: (Sort) -> Unit,
) {
  val context = LocalContext.current
  var pickDates by rememberSaveable { mutableStateOf(false) }
  var sortMenu by remember { mutableStateOf(false) }
  var folderMenu by remember { mutableStateOf(false) }

  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    OutlinedTextField(
        value = f.text,
        onValueChange = { t -> onFilter { it.copy(text = t) } },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search)) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
          if (f.text.isNotEmpty()) {
            IconButton(onClick = { onFilter { it.copy(text = "") } }) { Icon(Icons.Default.Clear, stringResource(R.string.clear_search)) }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Sorting first, then the filters: date, time and folders.
      Box {
        FilterChip(
            selected = false,
            onClick = { sortMenu = true },
            label = { Text(stringResource(sortLabel(state.sort))) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(FilterChipDefaults.IconSize)) },
        )
        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
          for (s in Sort.entries) {
            DropdownMenuItem(
                text = { Text(stringResource(sortLabel(s))) },
                leadingIcon = { if (s == state.sort) Icon(Icons.Default.Check, null) else Spacer(Modifier.size(24.dp)) },
                onClick = {
                  sortMenu = false
                  onSort(s)
                },
            )
          }
        }
      }
      FilterChip(
          selected = f.hasDate,
          onClick = { pickDates = true },
          label = { Text(dateLabel(f) ?: stringResource(R.string.filter_date)) },
          leadingIcon = { Icon(Icons.Default.DateRange, null, Modifier.size(FilterChipDefaults.IconSize)) },
          trailingIcon = if (f.hasDate) ({ ClearIcon { onFilter { it.copy(fromDate = null, toDate = null) } } }) else null,
      )
      FilterChip(
          selected = f.hasTime,
          onClick = { pickTimeRange(context, f) { from, to -> onFilter { it.copy(fromTime = from, toTime = to) } } },
          label = {
            Text(
                if (f.hasTime) stringResource(R.string.time_range, formatTime(context, f.fromTime!!), formatTime(context, f.toTime!!))
                else stringResource(R.string.filter_time))
          },
          leadingIcon = { Icon(Icons.Default.Schedule, null, Modifier.size(FilterChipDefaults.IconSize)) },
          trailingIcon = if (f.hasTime) ({ ClearIcon { onFilter { it.copy(fromTime = null, toTime = null) } } }) else null,
      )
      if (state.folders.size > 1) {
        Box {
          FilterChip(
              selected = f.folders.isNotEmpty(),
              onClick = { folderMenu = true },
              label = {
                Text(
                    when (f.folders.size) {
                      0 -> stringResource(R.string.filter_folders)
                      1 -> folderName(f.folders.first().substringAfter(':'))
                      else -> pluralStringResource(R.plurals.folders, f.folders.size, f.folders.size)
                    })
              },
              leadingIcon = { Icon(Icons.Default.Folder, null, Modifier.size(FilterChipDefaults.IconSize)) },
              trailingIcon = if (f.folders.isNotEmpty()) ({ ClearIcon { onFilter { it.copy(folders = emptySet()) } } }) else null,
          )
          DropdownMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
            for (folder in state.folders) {
              val on = folder.key in f.folders
              DropdownMenuItem(
                  text = {
                    Column {
                      Text(folderName(folder.path))
                      Text(folderPath(folder), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  },
                  leadingIcon = { Checkbox(checked = on, onCheckedChange = null) },
                  onClick = { onFilter { it.copy(folders = if (on) it.folders - folder.key else it.folders + folder.key) } },
              )
            }
          }
        }
      }
    }
    // The count and size, centred. Each filter clears with its own ✕, so there's no Clear all.
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 4.dp)) {
      Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (f.isEmpty) pluralStringResource(R.plurals.audio_count, state.audios.size, state.audios.size)
            else stringResource(R.string.shown_of, state.audios.size, state.allCount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        SizePill(formatSize(context, state.shownBytes))
      }
    }
  }

  if (pickDates) {
    val picker =
        rememberDateRangePickerState(
            initialSelectedStartDateMillis = f.fromDate?.toUtcMillis(),
            initialSelectedEndDateMillis = f.toDate?.toUtcMillis(),
        )
    DatePickerDialog(
        onDismissRequest = { pickDates = false },
        confirmButton = {
          TextButton(
              onClick = {
                pickDates = false
                val from = picker.selectedStartDateMillis?.toUtcDate()
                // A single day picked means just that day.
                val to = picker.selectedEndDateMillis?.toUtcDate() ?: from
                onFilter { it.copy(fromDate = from, toDate = to) }
              },
              enabled = picker.selectedStartDateMillis != null,
          ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { pickDates = false }) { Text(stringResource(android.R.string.cancel)) } },
    ) {
      DateRangePicker(state = picker, modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun ClearIcon(onClick: () -> Unit) {
  Icon(
      Icons.Default.Clear,
      stringResource(R.string.clear),
      Modifier.size(FilterChipDefaults.IconSize).clickable(role = Role.Button, onClick = onClick),
  )
}

@Composable
private fun dateLabel(f: Filter): String? {
  val from = f.fromDate
  val to = f.toDate
  return when {
    from == null && to == null -> null
    from == to -> formatDate(from!!)
    else -> stringResource(R.string.date_range, from?.let(::formatDate) ?: "…", to?.let(::formatDate) ?: "…")
  }
}

/** Asks for the start and then the end, with Android's own clock. */
private fun pickTimeRange(context: Context, f: Filter, onPicked: (LocalTime, LocalTime) -> Unit) {
  val is24 = DateFormat.is24HourFormat(context)
  val start = f.fromTime ?: LocalTime.of(9, 0)
  TimePickerDialog(context, { _, h, m ->
    val from = LocalTime.of(h, m)
    val end = f.toTime ?: from.plusHours(1)
    TimePickerDialog(context, { _, h2, m2 -> onPicked(from, LocalTime.of(h2, m2)) }, end.hour, end.minute, is24)
        .apply { setTitle(R.string.time_to) }
        .show()
  }, start.hour, start.minute, is24)
      .apply { setTitle(R.string.time_from) }
      .show()
}

private fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun sortLabel(s: Sort) =
    when (s) {
      Sort.NEWEST -> R.string.sort_newest
      Sort.OLDEST -> R.string.sort_oldest
      Sort.NAME_AZ -> R.string.sort_name_az
      Sort.NAME_ZA -> R.string.sort_name_za
      Sort.LARGEST -> R.string.sort_largest
      Sort.LONGEST -> R.string.sort_longest
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioList(
    state: LibraryViewModel.UiState,
    onPlay: (Audio) -> Unit,
    onToggle: (Long) -> Unit,
    onOpenFolders: () -> Unit,
) {
  val context = LocalContext.current
  val res = LocalResources.current
  if (state.loaded && state.audios.isEmpty()) {
    val noFolders = state.folders.isEmpty()
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(if (noFolders) Icons.Default.Folder else Icons.Default.GraphicEq, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
      Spacer(Modifier.height(16.dp))
      Text(
          stringResource(
              when {
                noFolders -> R.string.no_folders
                state.filter.isEmpty -> R.string.no_audio
                else -> R.string.no_match
              }),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
      )
      if (state.filter.isEmpty) {
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(onClick = onOpenFolders) { Text(stringResource(if (noFolders) R.string.add_folder else R.string.folders_title)) }
      }
    }
    return
  }
  // Grouped by day when sorted by date, by first letter when sorted by name; otherwise one list.
  val byDay = state.sort == Sort.NEWEST || state.sort == Sort.OLDEST
  val byLetter = state.sort == Sort.NAME_AZ || state.sort == Sort.NAME_ZA
  val grouped = byDay || byLetter
  val today = remember { LocalDate.now() }
  val list = rememberLazyListState()
  // groupBy keeps the list's order, so the groups run A to Z or Z to A as the sort does.
  val groups: Map<Any, List<Audio>> =
      remember(state.audios, byDay, byLetter) {
        when {
          byDay -> state.audios.groupBy { it.dateTime.toLocalDate() }
          byLetter -> state.audios.groupBy { letterOf(it.title) }
          else -> emptyMap()
        }
      }
  // The fast scroller's label for each list position, headers included: what the list is
  // sorted by, so dragging shows the dates, letters, sizes or lengths going past.
  // Only an index per list position is kept, and the one label shown is made when needed, so
  // a list of thousands costs no formatting up front.
  val positions =
      remember(state.audios, groups) {
        if (!grouped) null
        else {
          val out = IntArray(state.audios.size + groups.size)
          var at = 0
          var i = 0
          for ((_, audios) in groups) {
            out[at++] = i // the header shows its first audio's day or letter
            repeat(audios.size) { out[at++] = i++ }
          }
          out
        }
      }
  fun label(position: Int): String? {
    val a = state.audios.getOrNull(positions?.getOrNull(position) ?: position) ?: return null
    return when (state.sort) {
      Sort.NEWEST, Sort.OLDEST -> formatShortDay(res, a.dateTime.toLocalDate(), today)
      Sort.NAME_AZ, Sort.NAME_ZA -> letterOf(a.title)
      Sort.LARGEST -> formatSize(context, a.file.sizeBytes)
      Sort.LONGEST -> formatDuration(a.file.durationMs)
    }
  }
  Box(Modifier.fillMaxSize()) {
  // Room at the end so the last audio can scroll clear of the buttons.
  LazyColumn(state = list, contentPadding = PaddingValues(bottom = 88.dp), modifier = Modifier.fillMaxSize()) {
    if (grouped) {
      for ((group, audios) in groups) {
        stickyHeader(key = "group-$group", contentType = "header") {
          Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(
                  if (group is LocalDate) formatDay(LocalResources.current, group, today) else group.toString(),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.width(8.dp))
              Text(
                  stringResource(R.string.count_and_size, audios.size, formatSize(context, audios.sumOf { it.file.sizeBytes })),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        // Under a day header the date is already shown; under a letter it isn't.
        items(audios, key = { it.file.id }, contentType = { "audio" }) { a -> AudioRow(a, a.file.id in state.selected, state.selecting, showDay = !byDay, onPlay, onToggle) }
      }
    } else {
      items(state.audios, key = { it.file.id }, contentType = { "audio" }) { a -> AudioRow(a, a.file.id in state.selected, state.selecting, showDay = true, onPlay, onToggle) }
    }
  }
  FastScroller(list, ::label, Modifier.align(Alignment.TopEnd))
  // Jump to the top or bottom, as in the original Call Records: two small buttons at the bottom
  // centre, shown when the list is longer than the screen. They jump without animating, which
  // stays instant even with thousands of audios.
  val scope = rememberCoroutineScope()
  val canScroll by remember { derivedStateOf { list.canScrollForward || list.canScrollBackward } }
  AnimatedVisibility(
      visible = canScroll,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      SmallFloatingActionButton(onClick = { scope.launch { list.scrollToItem(0) } }) {
        Icon(Icons.Default.ArrowUpward, stringResource(R.string.scroll_to_top))
      }
      SmallFloatingActionButton(
          onClick = { scope.launch { list.scrollToItem((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) } },
      ) {
        Icon(Icons.Default.ArrowDownward, stringResource(R.string.scroll_to_bottom))
      }
    }
  }
  }
}

/** A title's group when sorted by name: its first letter, or # for a digit or symbol. */
private fun letterOf(title: String): String {
  val c = title.firstOrNull { it.isLetterOrDigit() } ?: return "#"
  return if (c.isLetter()) c.uppercase() else "#"
}

@Composable
private fun AudioRow(
    audio: Audio,
    selected: Boolean,
    selecting: Boolean,
    showDay: Boolean,
    onPlay: (Audio) -> Unit,
    onToggle: (Long) -> Unit,
) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val details = buildList {
    if (showDay) add(formatDate(audio.dateTime.toLocalDate()))
    add(formatTime(context, audio.dateTime.toLocalTime()))
  }
  ListItem(
      modifier =
          Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              .combinedClickable(
                  onClick = { if (selecting) onToggle(audio.file.id) else onPlay(audio) },
                  onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle(audio.file.id)
                  },
                  onClickLabel = stringResource(if (selecting) R.string.select else R.string.play),
                  onLongClickLabel = stringResource(R.string.select),
              ),
      colors =
          ListItemDefaults.colors(
              containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
      leadingContent = {
        Surface(
            shape = CircleShape,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
                if (selected) Icons.Default.Check else Icons.Default.GraphicEq,
                null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      },
      headlineContent = { Text(audio.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium) },
      supportingContent = { Text(details.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis) },
      trailingContent = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          // Duration and size, each in its own tag.
          Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (audio.file.durationMs > 0) {
              SizePill(formatDuration(audio.file.durationMs), icon = Icons.Default.Schedule, contentDescription = stringResource(R.string.duration_tag, formatDuration(audio.file.durationMs)))
            }
            SizePill(
                formatSize(context, audio.file.sizeBytes),
                icon = Icons.Default.SdStorage,
                contentDescription = stringResource(R.string.size_tag, formatSize(context, audio.file.sizeBytes)),
            )
          }
          // While selecting, a tap selects, so playing has its own button.
          if (selecting) {
            IconButton(onClick = { onPlay(audio) }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.play)) }
          }
        }
      },
  )
  HorizontalDivider(Modifier.padding(start = 76.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

/** A value such as a file size or a duration, in its own small tag. */
@Composable
fun SizePill(
    text: String,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    contentDescription: String? = null,
) {
  val color = if (strong) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
  Surface(
      shape = RoundedCornerShape(50),
      color = if (strong) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier =
          modifier.then(
              if (contentDescription != null) Modifier.semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
              else Modifier),
  ) {
    Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      if (icon != null) {
        Icon(icon, null, Modifier.size(14.dp), tint = color)
        Spacer(Modifier.width(4.dp))
      }
      Text(text, style = if (strong) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium, color = color)
    }
  }
}
