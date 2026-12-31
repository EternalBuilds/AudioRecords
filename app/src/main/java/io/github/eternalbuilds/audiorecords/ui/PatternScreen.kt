package io.github.eternalbuilds.audiorecords.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.audiorecords.data.FilePattern
import io.github.eternalbuilds.audiorecords.data.FileTime
import io.github.eternalbuilds.audiorecords.data.NameMatch
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import io.github.eternalbuilds.audiorecords.data.PatternCheck
import io.github.eternalbuilds.audiorecords.data.PatternError
import io.github.eternalbuilds.audiorecords.data.buildTitle
import io.github.eternalbuilds.audiorecords.data.checkTitle
import io.github.eternalbuilds.audiorecords.data.compilePattern
import io.github.eternalbuilds.kit.ui.ErrorText
import io.github.eternalbuilds.kit.ui.Footer
import io.github.eternalbuilds.kit.ui.InfoButton
import io.github.eternalbuilds.kit.ui.RowDivider
import io.github.eternalbuilds.kit.ui.SectionCard
import io.github.eternalbuilds.kit.ui.SectionHeader
import io.github.eternalbuilds.kit.ui.SettingsPage
import io.github.eternalbuilds.kit.ui.transparentListItem
import java.time.LocalTime

/** How many of the folder's files a pattern fits, and the first few it reads. */
private class Preview(val count: Int, val examples: List<NameMatch>)

private val DATE_FORMATS = listOf("yyyyMMdd", "yyMMdd", "yyyy-MM-dd", "dd-MM-yyyy", "dd.MM.yyyy")
private val TIME_FORMATS = listOf("HHmmss", "HHmm", "HH-mm-ss", "HH.mm.ss", "hh-mm a")

/** Inserts [text] at the cursor of [value], replacing any selection. */
private fun TextFieldValue.insert(text: String): TextFieldValue {
  val start = selection.min
  val out = this.text.substring(0, start) + text + this.text.substring(selection.max)
  return TextFieldValue(out, TextRange(start + text.length))
}

/** Adds or edits one pattern of a folder: which file names it picks, and the title to show. */
@Composable
fun PatternScreen(folderKey: String, index: Int?, onClose: () -> Unit) {
  val context = LocalContext.current
  val vm = appViewModel(key = "folder:$folderKey") { FolderViewModel(it.audio, it.settings, folderKey) }
  val state by vm.state.collectAsStateWithLifecycle()
  val existing = index?.let { state.folder?.patterns?.getOrNull(it) }

  var pattern by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("{name1}")) }
  var title by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("{name1}")) }
  var fileTime by rememberSaveable { mutableStateOf(FileTime.CREATED) }
  var useNameTime by rememberSaveable { mutableStateOf(true) }
  var filled by rememberSaveable { mutableStateOf(index == null) }
  var confirmRemove by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(existing) {
    if (!filled && existing != null) {
      pattern = TextFieldValue(existing.pattern, TextRange(existing.pattern.length))
      title = TextFieldValue(existing.title, TextRange(existing.title.length))
      fileTime = existing.fileTime
      useNameTime = existing.useNameTime
      filled = true
    }
  }

  val check = compilePattern(pattern.text)
  val compiled = (check as? PatternCheck.Ok)?.compiled
  val patternError = (check as? PatternCheck.Error)?.error
  val titleError = compiled?.let { checkTitle(title.text, it) }
  val valid = compiled != null && titleError == null

  fun save() {
    vm.save(index, FilePattern(pattern.text.trim(), title.text.trim(), fileTime, useNameTime))
    onClose()
  }

  SettingsPage(
      stringResource(if (index == null) R.string.new_pattern else R.string.edit_pattern),
      onClose,
      LocalSnackbar.current,
      actions = { TextButton(onClick = ::save, enabled = valid) { Text(stringResource(R.string.save)) } },
  ) {
    // 1. Which file names, and the parts read from them.
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
      SectionHeader(stringResource(R.string.file_name), Modifier.weight(1f, fill = false))
      Box(Modifier.padding(top = 14.dp)) { InfoButton(stringResource(R.string.file_name), stringResource(R.string.pattern_help)) }
    }
    SectionCard {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        OutlinedTextField(
            value = pattern,
            onValueChange = { pattern = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.pattern)) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            isError = patternError != null,
        )
        patternError?.let { ErrorText(stringResource(errorText(it))) }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Token(Icons.Outlined.DataObject, stringResource(R.string.insert_variable)) {
            val used = compiled?.variables.orEmpty()
            val name = generateSequence(1) { it + 1 }.map { "name$it" }.first { n -> used.none { it.equals(n, true) } }
            pattern = pattern.insert("{$name}")
          }
          FormatToken(Icons.Outlined.CalendarToday, stringResource(R.string.insert_date), DATE_FORMATS) { pattern = pattern.insert("{date:$it}") }
          FormatToken(Icons.Outlined.Schedule, stringResource(R.string.insert_time), TIME_FORMATS) { pattern = pattern.insert("{time:$it}") }
        }
      }
    }

    // 2. The title, built from the variables. Required.
    SectionHeader(stringResource(R.string.title_required))
    SectionCard {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.title_formula)) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            isError = titleError != null,
        )
        titleError?.let { ErrorText(stringResource(errorText(it))) }
        val variables = compiled?.variables.orEmpty()
        if (variables.isNotEmpty()) {
          Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (v in variables) Token(Icons.Outlined.DataObject, v) { title = title.insert("{$v}") }
          }
        }
      }
    }

    // 3. Date and time: from the name when it has them, otherwise from the file.
    SectionHeader(stringResource(R.string.date_and_time))
    SectionCard {
      val nameHasDate = compiled?.hasDate == true
      val nameHasTime = compiled?.hasTime == true
      val fromName = useNameTime && (nameHasDate || nameHasTime)
      if (nameHasDate || nameHasTime) {
        ListItem(
            modifier = Modifier.toggleable(useNameTime, role = Role.Switch) { useNameTime = it },
            colors = transparentListItem(),
            leadingContent = { Icon(Icons.Outlined.CalendarToday, null) },
            headlineContent = { Text(stringResource(R.string.use_name_time)) },
            supportingContent = {
              Text(
                  stringResource(
                      when {
                        nameHasDate && nameHasTime -> R.string.name_has_both
                        nameHasDate -> R.string.name_has_date
                        else -> R.string.name_has_time
                      }))
            },
            trailingContent = { Switch(checked = useNameTime, onCheckedChange = null) },
        )
      }
      // The file's own time fills in whatever the name doesn't give.
      if (!fromName || !nameHasDate || !nameHasTime) {
        if (nameHasDate || nameHasTime) RowDivider()
        Column(Modifier.padding(16.dp)) {
          Text(
              stringResource(
                  when {
                    !fromName -> R.string.file_time_all
                    nameHasDate -> R.string.file_time_for_time
                    else -> R.string.file_time_for_date
                  }),
              style = MaterialTheme.typography.bodyMedium,
          )
          SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            FileTime.entries.forEachIndexed { i, t ->
              SegmentedButton(
                  selected = fileTime == t,
                  onClick = { fileTime = t },
                  shape = SegmentedButtonDefaults.itemShape(i, FileTime.entries.size),
              ) { Text(stringResource(if (t == FileTime.CREATED) R.string.file_created else R.string.file_modified)) }
            }
          }
        }
      }
    }

    // 4. What it picks in this folder.
    if (compiled != null) {
      // Counted off the main thread, a moment after typing stops; "Counting…" until then, so a
      // big folder never freezes the editor and an old count is never shown as the new one.
      val names = state.names
      val preview by produceState<Preview?>(null, pattern.text, names) {
        value = null
        delay(250)
        value =
            withContext(Dispatchers.Default) {
              var count = 0
              val examples = mutableListOf<NameMatch>()
              for (n in names) {
                val m = compiled.match(n) ?: continue
                count++
                if (examples.size < 3) examples += m
              }
              Preview(count, examples)
            }
      }
      SectionHeader(stringResource(R.string.preview))
      SectionCard {
        ListItem(
            colors = transparentListItem(),
            headlineContent = {
              Text(
                  preview?.let { pluralStringResource(R.plurals.picks_files, names.size, it.count, names.size) }
                      ?: stringResource(R.string.counting))
            },
        )
        for (m in preview?.examples.orEmpty()) {
          RowDivider()
          val shown = if (titleError == null) buildTitle(title.text, m) else ""
          // Only what comes from the name: the file's own time isn't known here.
          val details =
              if (!useNameTime) emptyList()
              else listOfNotNull(m.date?.let(::formatDate), m.time?.let { t: LocalTime -> formatTime(context, t) })
          ListItem(
              colors = transparentListItem(),
              headlineContent = { Text(shown.ifEmpty { "—" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              supportingContent =
                  if (details.isEmpty()) null else ({ Text(details.joinToString(" · ")) }),
          )
        }
      }
      Footer(stringResource(R.string.preview_footer))
    }

    if (index != null) {
      SectionCard(Modifier.padding(top = 24.dp)) {
        ListItem(
            modifier = Modifier.clickable { confirmRemove = true },
            colors = transparentListItem(),
            leadingContent = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            headlineContent = { Text(stringResource(R.string.remove_pattern), color = MaterialTheme.colorScheme.error) },
        )
      }
    }
  }

  if (confirmRemove && index != null) {
    AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text(stringResource(R.string.remove_pattern_title)) },
        text = { Text(stringResource(R.string.remove_pattern_text)) },
        confirmButton = {
          TextButton(onClick = {
            confirmRemove = false
            vm.removePattern(index)
            onClose()
          }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
  }
}

private fun errorText(e: PatternError) =
    when (e) {
      PatternError.EMPTY -> R.string.err_empty
      PatternError.BRACES -> R.string.err_braces
      PatternError.EMPTY_PART -> R.string.err_empty_part
      PatternError.BAD_NAME -> R.string.err_bad_name
      PatternError.TWO_DATES -> R.string.err_two_dates
      PatternError.TWO_TIMES -> R.string.err_two_times
      PatternError.SAME_NAME -> R.string.err_same_name
      PatternError.BAD_DATE -> R.string.err_bad_date
      PatternError.BAD_TIME -> R.string.err_bad_time
      PatternError.TITLE_EMPTY -> R.string.err_title_empty
      PatternError.TITLE_BRACES -> R.string.err_braces
      PatternError.TITLE_UNKNOWN -> R.string.err_title_unknown
    }

@Composable
private fun Token(icon: ImageVector, label: String, onClick: () -> Unit) {
  AssistChip(onClick = onClick, label = { Text(label) }, leadingIcon = { Icon(icon, null, Modifier.size(AssistChipDefaults.IconSize)) })
}

/** A chip that opens a menu of date or time formats. */
@Composable
private fun FormatToken(icon: ImageVector, label: String, formats: List<String>, onPick: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    Token(icon, label) { open = true }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      for (f in formats) {
        DropdownMenuItem(text = { Text(f, fontFamily = FontFamily.Monospace) }, onClick = {
          open = false
          onPick(f)
        })
      }
    }
  }
}
