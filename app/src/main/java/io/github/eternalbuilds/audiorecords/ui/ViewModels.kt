package io.github.eternalbuilds.audiorecords.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.eternalbuilds.audiorecords.AudioRecordsApp
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.audiorecords.data.AppSettings
import io.github.eternalbuilds.audiorecords.data.Audio
import io.github.eternalbuilds.audiorecords.data.AudioFile
import io.github.eternalbuilds.audiorecords.data.AudioRepository
import io.github.eternalbuilds.audiorecords.data.AutoExport
import io.github.eternalbuilds.audiorecords.data.BackupFormatException
import io.github.eternalbuilds.audiorecords.data.FilePattern
import io.github.eternalbuilds.audiorecords.data.Filter
import io.github.eternalbuilds.audiorecords.data.FolderSource
import io.github.eternalbuilds.audiorecords.data.SettingsRepository
import io.github.eternalbuilds.audiorecords.data.Sort
import io.github.eternalbuilds.audiorecords.data.decodeBackup
import io.github.eternalbuilds.audiorecords.data.describeAll
import io.github.eternalbuilds.audiorecords.data.encodeBackup
import io.github.eternalbuilds.audiorecords.data.matches
import io.github.eternalbuilds.audiorecords.data.runAutoExportNow
import io.github.eternalbuilds.audiorecords.data.scheduleAutoExport
import io.github.eternalbuilds.audiorecords.data.sortedBy
import io.github.eternalbuilds.audiorecords.data.withImport
import io.github.eternalbuilds.kit.backup.canWriteFolder
import io.github.eternalbuilds.kit.backup.keepFolderAccess
import io.github.eternalbuilds.kit.backup.readText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A ViewModel with one-off messages for a Snackbar, as string resources. */
abstract class MessageViewModel : ViewModel() {
  private val _message = MutableStateFlow<Int?>(null)
  val message: StateFlow<Int?> = _message.asStateFlow()

  protected fun say(@StringRes text: Int) {
    _message.value = text
  }

  fun messageShown() {
    _message.value = null
  }
}

class LibraryViewModel(
    private val audio: AudioRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

  data class UiState(
      val loaded: Boolean = false,
      /** Filtered and sorted. */
      val audios: List<Audio> = emptyList(),
      /** All audio the folders and patterns pick, before filtering. */
      val allCount: Int = 0,
      val shownBytes: Long = 0,
      val filter: Filter = Filter(),
      val sort: Sort = Sort.NEWEST,
      val folders: List<FolderSource> = emptyList(),
      val onboarded: Boolean = true,
      val autoExportFailed: Boolean = false,
      val selected: Set<Long> = emptySet(),
      val selectedBytes: Long = 0,
  ) {
    val selecting: Boolean
      get() = selected.isNotEmpty()

    val selectedAudios: List<Audio>
      get() = audios.filter { it.file.id in selected }
  }

  private val filter = MutableStateFlow(Filter())

  /**
   * The filter as typed, right away. [state] follows it once the list is filtered off the main
   * thread, so the search box reads this one and never lags or jumps.
   */
  val currentFilter: StateFlow<Filter> = filter.asStateFlow()

  private val selected = MutableStateFlow<Set<Long>>(emptySet())

  private val described =
      combine(audio.files, settings.settings) { files, s -> describeAll(files, s.folders) to s }

  val state: StateFlow<UiState> =
      combine(described, filter, selected) { (all, s), f, sel ->
            val shown = all.filter { f.matches(it) }.sortedBy(s.sort)
            // Only what is still shown stays selected, so actions never touch hidden files.
            val ids = shown.mapTo(HashSet()) { it.file.id }
            val keep = sel.filterTo(HashSet()) { it in ids }
            UiState(
                loaded = true,
                audios = shown,
                allCount = all.size,
                shownBytes = shown.sumOf { it.file.sizeBytes },
                filter = f,
                sort = s.sort,
                folders = s.folders,
                onboarded = s.onboarded,
                autoExportFailed = s.autoExport.enabled && !s.autoExport.lastOk,
                selected = keep,
                selectedBytes = shown.filter { it.file.id in keep }.sumOf { it.file.sizeBytes },
            )
          }
          // Matching thousands of names is too slow for the main thread.
          .flowOn(Dispatchers.Default)
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

  fun setFilter(transform: (Filter) -> Filter) = filter.update(transform)


  fun setSort(sort: Sort) {
    viewModelScope.launch { settings.update { it.copy(sort = sort) } }
  }

  /** The first-run folder setup is shown once. */
  fun setOnboarded() {
    viewModelScope.launch { settings.update { it.copy(onboarded = true) } }
  }

  fun toggle(id: Long) = selected.update { if (id in it) it - id else it + id }

  fun selectAll() = selected.update { state.value.audios.mapTo(HashSet()) { a -> a.file.id } }

  fun clearSelection() = selected.update { emptySet() }

  fun refresh() = audio.refresh()

  fun uri(file: AudioFile) = audio.uri(file)

  /** Android 10 only: deletes right away, after the app's own confirmation. */
  fun deleteSelected(onDone: (Int) -> Unit) {
    val files = state.value.selectedAudios.map { it.file }
    viewModelScope.launch {
      val n = runCatching { audio.delete(files) }.getOrDefault(0)
      clearSelection()
      audio.refresh()
      onDone(n)
    }
  }
}

/** A folder on the phone that has audio, offered when adding a folder. */
data class AudioFolder(val volume: String, val path: String, val count: Int)

class FoldersViewModel(audio: AudioRepository, private val settings: SettingsRepository) : ViewModel() {
  /** A folder the user added, with how many of its files the patterns pick. */
  data class Row(val folder: FolderSource, val shown: Int, val total: Int)

  data class UiState(
      val loaded: Boolean = false,
      val rows: List<Row> = emptyList(),
      /** Folders with audio that are not added yet. */
      val candidates: List<AudioFolder> = emptyList(),
  )

  val state: StateFlow<UiState> =
      combine(audio.files, settings.settings) { files, s ->
            val rows =
                s.folders.map { f ->
                  val inside = files.filter { f.contains(it) }
                  Row(f, describeAll(inside, listOf(f)).size, inside.size)
                }
            val candidates =
                files.groupBy { it.volume to it.folder }
                    .filterKeys { (v, p) -> s.folders.none { it.volume.equals(v, true) && it.path.equals(p, true) } }
                    .map { (k, fs) -> AudioFolder(k.first, k.second, fs.size) }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path })
            UiState(true, rows, candidates)
          }
          // Matching thousands of names is too slow for the main thread.
          .flowOn(Dispatchers.Default)
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

  /** Adds a folder, unless it is there already; returns its key. */
  fun add(volume: String, path: String): String {
    val folder = FolderSource(volume, path)
    viewModelScope.launch {
      settings.update { s ->
        if (s.folders.any { it.key.equals(folder.key, true) }) s else s.copy(folders = s.folders + folder, onboarded = true)
      }
    }
    return folder.key
  }
}

class FolderViewModel(
    audio: AudioRepository,
    private val settings: SettingsRepository,
    val key: String,
) : ViewModel() {
  data class UiState(
      val loaded: Boolean = false,
      /** Null once the folder is removed. */
      val folder: FolderSource? = null,
      /** The folder's files, newest first; for the pattern preview. */
      val files: List<AudioFile> = emptyList(),
      /** For each pattern, how many files it picks (a file goes to the first that fits). */
      val picked: List<Int> = emptyList(),
      /** Names of the files no pattern fits, A to Z. */
      val unmatched: List<String> = emptyList(),
  )

  val state: StateFlow<UiState> =
      combine(audio.files, settings.settings) { files, s ->
            val folder = s.folder(key)
            val inside = if (folder == null) emptyList() else files.filter { folder.contains(it) }.sortedByDescending { it.modified }
            val picked = IntArray(folder?.patterns?.size ?: 0)
            val unmatched = mutableListOf<String>()
            if (folder != null) {
              for (f in inside) {
                val i = folder.patterns.indexOfFirst { p -> p.compiled?.match(f.baseName) != null }
                if (i >= 0) picked[i]++ else unmatched += f.fileName
              }
            }
            UiState(true, folder, inside, picked.toList(), unmatched.sortedWith(String.CASE_INSENSITIVE_ORDER))
          }
          // Matching thousands of names is too slow for the main thread.
          .flowOn(Dispatchers.Default)
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

  private fun edit(transform: (FolderSource) -> FolderSource) {
    viewModelScope.launch {
      settings.update { s -> s.copy(folders = s.folders.map { if (it.key == key) transform(it) else it }) }
    }
  }

  /** Adds [pattern] at the end, or replaces the one at [index]. */
  fun save(index: Int?, pattern: FilePattern) = edit { f ->
    val list = f.patterns.toMutableList()
    if (index == null || index !in list.indices) list += pattern else list[index] = pattern
    f.copy(patterns = list)
  }

  fun removePattern(index: Int) = edit { f -> f.copy(patterns = f.patterns.filterIndexed { i, _ -> i != index }) }

  fun move(index: Int, by: Int) = edit { f ->
    val to = index + by
    if (index !in f.patterns.indices || to !in f.patterns.indices) return@edit f
    val list = f.patterns.toMutableList()
    list.add(to, list.removeAt(index))
    f.copy(patterns = list)
  }

  fun removeFolder() {
    viewModelScope.launch { settings.update { s -> s.copy(folders = s.folders.filterNot { it.key == key }) } }
  }
}

class BackupViewModel(private val app: Application) : MessageViewModel() {
  private val settings: SettingsRepository = (app as AudioRecordsApp).settings

  val config: StateFlow<AppSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Whether the automatic export folder can still be written. */
  val folderOk: StateFlow<Boolean> =
      settings.settings.map { canWriteFolder(app, it.autoExport.folderUri) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

  fun export(uri: Uri?) {
    uri ?: return
    viewModelScope.launch {
      val ok =
          runCatching {
                val text = encodeBackup(settings.settings.first())
                withContext(Dispatchers.IO) {
                  app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } ?: error("no stream")
                }
              }
              .isSuccess
      say(if (ok) R.string.export_done else R.string.export_failed)
    }
  }

  fun import(uri: Uri?) {
    uri ?: return
    viewModelScope.launch {
      val file = runCatching { decodeBackup(withContext(Dispatchers.IO) { readText(app, uri) }) }
      file.onSuccess { b ->
        settings.update { it.withImport(b) { folder -> canWriteFolder(app, folder) } }
        scheduleAutoExport(app)
        say(R.string.import_done)
      }
      file.onFailure { say(if (it is BackupFormatException) R.string.import_not_backup else R.string.import_failed) }
    }
  }

  /** Changes automatic export and reschedules it. */
  fun changeAuto(transform: (AutoExport) -> AutoExport) {
    viewModelScope.launch {
      settings.update { it.copy(autoExport = transform(it.autoExport)) }
      scheduleAutoExport(app)
    }
  }

  /** Keeps access to a folder chosen for automatic exports; false when Android refuses. */
  fun keepAccess(uri: Uri): Boolean {
    val ok = runCatching { keepFolderAccess(app, uri) }.isSuccess
    if (!ok) say(R.string.folder_access_failed)
    return ok
  }

  fun exportNow() {
    runAutoExportNow(app)
    say(R.string.export_started)
  }
}
