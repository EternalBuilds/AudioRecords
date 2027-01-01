package io.github.eternalbuilds.audiorecords.ui

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import io.github.eternalbuilds.kit.backup.canWriteFolder
import io.github.eternalbuilds.kit.ui.formatShortDateTime
import io.github.eternalbuilds.kit.ui.Chevron
import io.github.eternalbuilds.kit.ui.BottomActions
import io.github.eternalbuilds.kit.ui.CardControls
import io.github.eternalbuilds.kit.ui.CountField
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eternalbuilds.audiorecords.R
import io.github.eternalbuilds.audiorecords.data.AutoExport
import io.github.eternalbuilds.audiorecords.data.backupFileName
import io.github.eternalbuilds.kit.backup.Frequency
import io.github.eternalbuilds.kit.backup.folderLabel
import io.github.eternalbuilds.kit.ui.ErrorText
import io.github.eternalbuilds.kit.ui.Footer
import io.github.eternalbuilds.kit.ui.RowDivider
import io.github.eternalbuilds.kit.ui.SectionCard
import io.github.eternalbuilds.kit.ui.SectionHeader
import io.github.eternalbuilds.kit.ui.SettingsPage
import io.github.eternalbuilds.kit.ui.transparentListItem
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle

@Composable
fun BackupScreen(onOpenSetup: () -> Unit, onBack: () -> Unit) {
  val res = LocalResources.current
  val vm = appViewModel { BackupViewModel(it) }
  val config by vm.config.collectAsStateWithLifecycle()
  val folderOk by vm.folderOk.collectAsStateWithLifecycle()
  val message by vm.message.collectAsStateWithLifecycle()
  val snackbar = LocalSnackbar.current
  LaunchedEffect(message) {
    message?.let {
      vm.messageShown()
      snackbar.showSnackbar(res.getString(it))
    }
  }
  val auto = config?.autoExport ?: return

  val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), vm::export)
  val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), vm::import)

  SettingsPage(stringResource(R.string.backup_title), onBack, snackbar) {
    SectionHeader(stringResource(R.string.export))
    SectionCard {
      Row(Icons.Outlined.FileUpload, stringResource(R.string.export_file), stringResource(R.string.export_summary)) { saveFile.launch(backupFileName()) }
    }

    SectionHeader(stringResource(R.string.import_))
    SectionCard {
      Row(Icons.Outlined.FileDownload, stringResource(R.string.import_file), stringResource(R.string.import_summary)) {
        openFile.launch(arrayOf("application/json", "application/octet-stream"))
      }
    }
    Footer(stringResource(R.string.import_footer))

    // As in SMS2Email+: a switch and the last result here; the choices are on their own page.
    SectionHeader(stringResource(R.string.auto_export))
    SectionCard {
      ListItem(
          modifier = Modifier.clickable(onClick = onOpenSetup),
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Schedule, null) },
          headlineContent = { Text(stringResource(R.string.auto_export)) },
          supportingContent = {
            val last = lastExportText(auto)
            when {
              auto.enabled && !folderOk -> ErrorText(stringResource(R.string.folder_lost))
              last != null && !auto.lastOk -> ErrorText(last)
              last != null -> Text(last)
              else -> Text(stringResource(if (auto.enabled) R.string.no_export_yet else R.string.off))
            }
          },
          trailingContent = {
            // Turning it on opens the setup page; it is only switched on once everything is set.
            Switch(
                checked = auto.enabled,
                onCheckedChange = { on -> if (on) onOpenSetup() else vm.changeAuto { it.copy(enabled = false) } },
            )
          },
      )
      if (auto.enabled) {
        RowDivider()
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          TextButton(onClick = onOpenSetup) { Text(stringResource(R.string.change_settings)) }
          TextButton(onClick = vm::exportNow, enabled = folderOk) { Text(stringResource(R.string.export_now_to_folder)) }
        }
      }
    }
  }
}

/** Sets up automatic export: schedule, folder and how many to keep, then Enable (or Save). */
@Composable
fun AutoExportScreen(onBack: () -> Unit) {
  val context = LocalContext.current
  val vm = appViewModel(key = "auto-export") { BackupViewModel(it) }
  val config by vm.config.collectAsStateWithLifecycle()
  val initial = config?.autoExport ?: return
  val editing = initial.enabled

  var frequency by rememberSaveable { mutableStateOf(initial.frequency) }
  var dayOfWeek by rememberSaveable { mutableIntStateOf(initial.dayOfWeek) }
  var dayOfMonth by rememberSaveable { mutableIntStateOf(initial.dayOfMonth) }
  var hour by rememberSaveable { mutableIntStateOf(initial.hour) }
  var minute by rememberSaveable { mutableIntStateOf(initial.minute) }
  var folder by rememberSaveable { mutableStateOf(initial.folderUri) }
  var keepText by rememberSaveable { mutableStateOf(initial.keep.toString()) }
  val keep = keepText.toIntOrNull()
  val keepError = if (keep == null || keep !in 1..MAX_KEEP) stringResource(R.string.keep_error, MAX_KEEP) else null
  var tried by rememberSaveable { mutableStateOf(false) }
  val folderWritable = remember(folder) { canWriteFolder(context, folder) }
  val pickFolder =
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && vm.keepAccess(uri)) folder = uri.toString()
      }
  val folderError =
      when {
        folder.isBlank() -> stringResource(R.string.choose_folder_error)
        !folderWritable -> stringResource(R.string.folder_lost)
        else -> null
      }

  SettingsPage(
      stringResource(R.string.auto_export),
      onBack,
      LocalSnackbar.current,
      bottomBar = {
        BottomActions {
          Button(
              onClick = {
                tried = true
                if (folderError != null || keep == null || keepError != null) return@Button
                vm.changeAuto {
                  it.copy(
                      enabled = true,
                      frequency = frequency,
                      dayOfWeek = dayOfWeek,
                      dayOfMonth = dayOfMonth,
                      hour = hour,
                      minute = minute,
                      folderUri = folder,
                      keep = keep,
                      lastOk = true,
                  )
                }
                onBack()
              },
              modifier = Modifier.fillMaxWidth().height(52.dp),
          ) { Text(stringResource(if (editing) R.string.save else R.string.enable)) }
        }
      },
  ) {
    SectionHeader(stringResource(R.string.schedule))
    SectionCard {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
          Frequency.entries.forEachIndexed { i, f ->
            SegmentedButton(
                selected = frequency == f,
                onClick = { frequency = f },
                shape = SegmentedButtonDefaults.itemShape(i, Frequency.entries.size),
            ) { Text(stringResource(frequencyLabel(f))) }
          }
        }
        when (frequency) {
          Frequency.WEEKLY -> {
            // The screen's own locale, so the names change with the language.
            val locale = LocalConfiguration.current.locales[0]
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              DayOfWeek.entries.forEach { d ->
                FilterChip(
                    selected = dayOfWeek == d.value,
                    onClick = { dayOfWeek = d.value },
                    label = { Text(d.getDisplayName(TextStyle.SHORT, locale)) },
                )
              }
            }
          }
          Frequency.MONTHLY -> DayOfMonthMenu(dayOfMonth) { dayOfMonth = it }
          Frequency.DAILY -> {}
        }
      }
      RowDivider()
      ListItem(
          modifier =
              Modifier.clickable {
                // Android's own clock picker, in the phone's 12- or 24-hour setting.
                TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, DateFormat.is24HourFormat(context)).show()
              },
          colors = transparentListItem(),
          headlineContent = { Text(stringResource(R.string.at_time)) },
          supportingContent = { Text(formatTime(context, LocalTime.of(hour, minute))) },
          trailingContent = { Chevron() },
      )
    }
    Footer(stringResource(R.string.schedule_footer))

    SectionHeader(stringResource(R.string.export_folder))
    SectionCard {
      ListItem(
          modifier = Modifier.clickable { pickFolder.launch(null) },
          colors = transparentListItem(),
          leadingContent = { Icon(Icons.Outlined.Folder, null) },
          headlineContent = {
            Text(
                if (folder.isBlank()) stringResource(R.string.choose_folder)
                else folderLabel(folder, stringResource(io.github.eternalbuilds.kit.R.string.kit_internal_storage)))
          },
          supportingContent = folderError?.takeIf { tried }?.let { { ErrorText(it) } },
          trailingContent = { Chevron() },
      )
    }

    SectionHeader(stringResource(R.string.keep_last))
    SectionCard {
      CardControls {
        // Typed or stepped, as in SMS2Email+.
        CountField(
            text = keepText,
            onTextChange = { keepText = it },
            range = 1..MAX_KEEP,
            unit = pluralStringResource(R.plurals.backups_word, keep ?: 2),
            error = keepError,
        )
      }
    }
    Footer(stringResource(R.string.keep_footer))
  }
}

/** The same limit as SMS2Email+. */
private const val MAX_KEEP = 999

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayOfMonthMenu(day: Int, onSelect: (Int) -> Unit) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
    OutlinedTextField(
        value = stringResource(R.string.day_n, day),
        onValueChange = {},
        readOnly = true,
        singleLine = true,
        label = { Text(stringResource(R.string.day_of_month)) },
        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth(),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      (1..28).forEach { d ->
        DropdownMenuItem(text = { Text(stringResource(R.string.day_n, d)) }, onClick = {
          expanded = false
          onSelect(d)
        })
      }
    }
  }
}

@Composable
private fun Row(icon: ImageVector, title: String, summary: String? = null, onClick: () -> Unit) {
  ListItem(
      modifier = Modifier.clickable(onClick = onClick),
      colors = transparentListItem(),
      leadingContent = { Icon(icon, null) },
      headlineContent = { Text(title) },
      supportingContent = summary?.let { { Text(it) } },
      // Opens something, as in SMS2Email+.
      trailingContent = { Chevron() },
  )
}

private fun frequencyLabel(f: Frequency) =
    when (f) {
      Frequency.DAILY -> R.string.daily
      Frequency.WEEKLY -> R.string.weekly
      Frequency.MONTHLY -> R.string.monthly
    }

/** "Last backup 31 Dec, 2:00 AM · OK", or that it failed; null before the first one. */
@Composable
private fun lastExportText(a: AutoExport): String? {
  if (a.lastRunAt == 0L) return null
  val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(a.lastRunAt), ZoneId.systemDefault())
  // The same short form as SMS2Email+, so the line fits.
  val time = formatShortDateTime(LocalContext.current, at)
  return stringResource(if (a.lastOk) R.string.last_export_ok else R.string.last_export_failed, time)
}
