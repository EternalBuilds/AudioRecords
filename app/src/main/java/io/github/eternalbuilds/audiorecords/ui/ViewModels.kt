package io.github.eternalbuilds.audiorecords.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.eternalbuilds.audiorecords.data.AppSettings
import io.github.eternalbuilds.audiorecords.data.Audio
import io.github.eternalbuilds.audiorecords.data.AudioFile
import io.github.eternalbuilds.audiorecords.data.AudioRepository
import io.github.eternalbuilds.audiorecords.data.Filter
import io.github.eternalbuilds.audiorecords.data.FolderSettings
import io.github.eternalbuilds.audiorecords.data.NamePattern
import io.github.eternalbuilds.audiorecords.data.SettingsRepository
import io.github.eternalbuilds.audiorecords.data.Sort
import io.github.eternalbuilds.audiorecords.data.describe
import io.github.eternalbuilds.audiorecords.data.matches
import io.github.eternalbuilds.audiorecords.data.sortedBy
import io.github.eternalbuilds.audiorecords.data.suggestPattern
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A folder that has audio, for the folder filter and the folder settings. */
data class FolderInfo(val path: String, val count: Int, val sizeBytes: Long, val hidden: Boolean)

private fun folderInfos(files: List<AudioFile>, settings: AppSettings): List<FolderInfo> =
    files.groupBy { it.folder }
        .map { (path, fs) -> FolderInfo(path, fs.size, fs.sumOf { it.sizeBytes }, settings.folder(path).hidden) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path })

class LibraryViewModel(
    private val audio: AudioRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

  data class UiState(
      val loaded: Boolean = false,
      /** Filtered and sorted. */
      val audios: List<Audio> = emptyList(),
      /** All audio in the folders that are not hidden, before filtering. */
      val allCount: Int = 0,
      val shownBytes: Long = 0,
      val filter: Filter = Filter(),
      val sort: Sort = Sort.NEWEST,
      /** Folders that are not hidden, for the folder filter. */
      val folders: List<FolderInfo> = emptyList(),
      val selected: Set<Long> = emptySet(),
      val selectedBytes: Long = 0,
  ) {
    val selecting: Boolean
      get() = selected.isNotEmpty()

    val selectedAudios: List<Audio>
      get() = audios.filter { it.file.id in selected }
  }

  private val filter = MutableStateFlow(Filter())
  private val selected = MutableStateFlow<Set<Long>>(emptySet())

  private val described =
      combine(audio.files, settings.settings) { files, s ->
        val visible = files.filter { !s.folder(it.folder).hidden }
        Triple(visible.map { describe(it, s.folder(it.folder).patterns) }, s, folderInfos(files, s).filter { !it.hidden })
      }

  val state: StateFlow<UiState> =
      combine(described, filter, selected) { (all, s, folders), f, sel ->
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
                folders = folders,
                selected = keep,
                selectedBytes = shown.filter { it.file.id in keep }.sumOf { it.file.sizeBytes },
            )
          }
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

  fun setFilter(transform: (Filter) -> Filter) = filter.update(transform)

  fun clearFilters() = filter.update { Filter() }

  fun setSort(sort: Sort) {
    viewModelScope.launch { settings.update { it.copy(sort = sort) } }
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

class FoldersViewModel(audio: AudioRepository, private val settings: SettingsRepository) : ViewModel() {
  val folders: StateFlow<List<FolderInfo>?> =
      combine(audio.files, settings.settings, ::folderInfos)
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** How many patterns each folder has. */
  val patternCounts: StateFlow<Map<String, Int>> =
      settings.settings
          .map { s -> s.folders.mapValues { it.value.patterns.size } }
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

  fun setHidden(path: String, hidden: Boolean) {
    viewModelScope.launch {
      settings.update { s -> s.copy(folders = s.folders + (path to s.folder(path).copy(hidden = hidden))) }
    }
  }
}

class FolderViewModel(
    audio: AudioRepository,
    private val settings: SettingsRepository,
    val path: String,
) : ViewModel() {
  data class UiState(
      val loaded: Boolean = false,
      val folder: FolderSettings = FolderSettings(),
      /** File names in the folder, without extension, newest first. */
      val names: List<String> = emptyList(),
  )

  val state: StateFlow<UiState> =
      combine(audio.files, settings.settings) { files, s ->
            UiState(
                loaded = true,
                folder = s.folder(path),
                names = files.filter { it.folder == path }.sortedByDescending { it.modified }.map { it.baseName },
            )
          }
          .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

  /** A pattern suggested from the folder's file names that no pattern matches yet. */
  fun suggestion(): String {
    val s = state.value
    val unmatched = s.names.filter { n -> s.folder.patterns.none { it.compiled?.match(n) != null } }
    return suggestPattern((unmatched.ifEmpty { s.names }).take(20))
  }

  private fun edit(transform: (FolderSettings) -> FolderSettings) {
    viewModelScope.launch {
      settings.update { s -> s.copy(folders = s.folders + (path to transform(s.folder(path)))) }
    }
  }

  /** Adds [pattern] at the end, or replaces the one at [index]. */
  fun save(index: Int?, pattern: NamePattern) = edit { f ->
    val list = f.patterns.toMutableList()
    if (index == null || index !in list.indices) list += pattern else list[index] = pattern
    f.copy(patterns = list)
  }

  fun remove(index: Int) = edit { f -> f.copy(patterns = f.patterns.filterIndexed { i, _ -> i != index }) }

  fun move(index: Int, by: Int) = edit { f ->
    val to = index + by
    if (index !in f.patterns.indices || to !in f.patterns.indices) return@edit f
    val list = f.patterns.toMutableList()
    list.add(to, list.removeAt(index))
    f.copy(patterns = list)
  }

  fun setHidden(hidden: Boolean) = edit { it.copy(hidden = hidden) }
}
