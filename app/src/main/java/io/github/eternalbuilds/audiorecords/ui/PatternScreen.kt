package io.github.eternalbuilds.audiorecords.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.ShortText
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.audiorecords.data.Field
import io.github.eternalbuilds.audiorecords.data.NamePattern

/** Adds or edits one file-name pattern of a folder, with a live preview on its files. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatternScreen(path: String, index: Int?, onClose: () -> Unit) {
  val context = LocalContext.current
  val vm = appViewModel(key = "folder:$path") { FolderViewModel(it.audio, it.settings, path) }
  val state by vm.state.collectAsStateWithLifecycle()

  // The text and the hidden fields, kept across rotation. They are filled once the folder is read.
  var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
  var hidden by rememberSaveable { mutableStateOf(listOf<String>()) }
  var started by rememberSaveable { mutableStateOf(false) }
  var confirmRemove by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(state.loaded) {
    if (!state.loaded || started) return@LaunchedEffect
    started = true
    val existing = index?.let { state.folder.patterns.getOrNull(it) }
    val start = existing?.text ?: vm.suggestion()
    text = TextFieldValue(start, TextRange(start.length))
    hidden = existing?.hidden?.toList() ?: emptyList()
  }

  val pattern = NamePattern(text.text, hidden.toSet())
  val compiled = pattern.compiled
  val fields = compiled?.fields?.filter { it != Field.Skip }.orEmpty()

  val defaultLabel = stringResource(R.string.default_text_label)

  fun insert(token: String) {
    val s = text.selection
    val new = text.text.replaceRange(s.min, s.max, token)
    text = TextFieldValue(new, TextRange(s.min + token.length))
  }

  fun save() {
    val labels = fields.map { it.label }.toSet()
    vm.save(index, NamePattern(text.text.trim(), hidden.filter { it in labels }.toSet()))
    onClose()
  }

  Scaffold(
      topBar = {
        TopAppBar(
            navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, stringResource(R.string.close)) } },
            title = { Text(stringResource(if (index == null) R.string.new_pattern else R.string.edit_pattern)) },
            actions = {
              if (index != null) {
                IconButton(onClick = { confirmRemove = true }) { Icon(Icons.Default.Delete, stringResource(R.string.remove_pattern)) }
              }
              TextButton(onClick = ::save, enabled = compiled != null) { Text(stringResource(R.string.save)) }
            },
        )
      },
      modifier = Modifier.imePadding(),
  ) { padding ->
    LazyColumn(contentPadding = padding) {
      item {
        Column(Modifier.padding(horizontal = 16.dp)) {
          OutlinedTextField(
              value = text,
              onValueChange = { text = it },
              modifier = Modifier.fillMaxWidth(),
              label = { Text(stringResource(R.string.pattern)) },
              textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
              isError = text.text.isNotBlank() && compiled == null,
              supportingText = {
                Text(
                    stringResource(
                        if (text.text.isNotBlank() && compiled == null) R.string.pattern_error else R.string.pattern_help))
              },
          )
          Row(
              Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Token(Icons.AutoMirrored.Filled.ShortText, stringResource(R.string.insert_text)) { insert("{" + defaultLabel + "}") }
            Token(Icons.Default.CalendarToday, stringResource(R.string.insert_date)) { insert("{date:yyyyMMdd}") }
            Token(Icons.Default.Schedule, stringResource(R.string.insert_time)) { insert("{time:HHmmss}") }
            Token(Icons.Default.VisibilityOff, stringResource(R.string.insert_skip)) { insert("{*}") }
            Token(Icons.Default.AutoAwesome, stringResource(R.string.suggest)) {
              val s = vm.suggestion()
              text = TextFieldValue(s, TextRange(s.length))
            }
          }
          Text(
              stringResource(R.string.format_letters),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
          )
        }
      }
      if (fields.isNotEmpty()) {
        item { SectionTitle(stringResource(R.string.shown_parts)) }
        items(fields, key = { it.label }) { field ->
          ListItem(
              leadingContent = {
                Icon(
                    when (field) {
                      is Field.Date -> Icons.Default.CalendarToday
                      is Field.Time -> Icons.Default.Schedule
                      else -> Icons.AutoMirrored.Filled.ShortText
                    },
                    null,
                )
              },
              headlineContent = {
                Text(
                    when (field) {
                      is Field.Date -> stringResource(R.string.field_date)
                      is Field.Time -> stringResource(R.string.field_time)
                      else -> field.label
                    })
              },
              supportingContent = {
                Text(
                    when (field) {
                      is Field.Date -> stringResource(R.string.field_date_hint, field.format)
                      is Field.Time -> stringResource(R.string.field_time_hint, field.format)
                      else -> stringResource(R.string.field_text_hint)
                    })
              },
              trailingContent = {
                Switch(
                    checked = field.label !in hidden,
                    onCheckedChange = { on -> hidden = if (on) hidden - field.label else hidden + field.label },
                )
              },
          )
        }
      }
      item { SectionTitle(stringResource(R.string.preview)) }
      if (state.names.isEmpty()) {
        item { Text(stringResource(R.string.no_audio), Modifier.padding(horizontal = 16.dp)) }
      }
      items(state.names.take(30)) { name ->
        val audio = compiled?.match(name)
        val preview =
            audio?.let { m ->
              val title = m.texts.filter { it.first !in hidden && it.second.isNotEmpty() }.joinToString(" · ") { it.second }
              val parts = buildList {
                if (m.date != null && Field.DATE !in hidden) add(formatDate(m.date))
                if (m.time != null && Field.TIME !in hidden) add(formatTime(context, m.time))
              }
              title.ifEmpty { name } to parts.joinToString(" · ")
            }
        ListItem(
            leadingContent = {
              Icon(
                  if (preview != null) Icons.Default.CheckCircle else Icons.Default.RemoveCircleOutline,
                  null,
                  tint = if (preview != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
              )
            },
            overlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace) },
            headlineContent = {
              Text(
                  preview?.first ?: stringResource(R.string.no_match_pattern),
                  color = if (preview != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
              )
            },
            supportingContent = preview?.second?.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
        )
      }
    }
  }

  if (confirmRemove) {
    AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text(stringResource(R.string.remove_pattern_title)) },
        text = { Text(stringResource(R.string.remove_pattern_text)) },
        confirmButton = {
          TextButton(onClick = {
            confirmRemove = false
            index?.let(vm::remove)
            onClose()
          }) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
  }
}

@Composable
private fun Token(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
  AssistChip(onClick = onClick, label = { Text(label) }, leadingIcon = { Icon(icon, null, Modifier.size(AssistChipDefaults.IconSize)) })
}
