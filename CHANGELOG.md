# Changelog

## 1.1.1

- Backup times are shorter and fit on one line, the same as in SMS2Email+.
- The backup page looks the same as in SMS2Email+: Export and Import open with a chevron,
  automatic backup has a clock icon, and the import note fits on one line.
- New store screenshots, one of them the date formats.

## 1.1.0

- File patterns: text in square brackets may be missing, as in `Call [recording ]{name}`,
  `[a|b]` offers choices, and `{*}` skips any text.
- Dates in file names may use month and day names, such as `31 Dec 2026` (`dd MMM yyyy`) or
  `Thu 31 December 2026`, in any case.
- The date and time chips offer many more formats, each with an example of how it looks.
- Backups include the automatic backup settings. On a new phone the backup folder has to be
  chosen again, so automatic backups stay off until it is.
- Search, filters and the count stay in place while audios are selected, and list rows share
  their look with SMS2Email+.
- Settings rows have a short line saying what each one holds.
- The folder page lists the files no pattern fits, and the file pattern editor those its
  pattern doesn't fit. The editor's chips wrap instead of scrolling sideways.
- Examples use `{name}` and `Call with {name}`.
- The fast scroller keeps up with the finger in lists of thousands of audios.
- A selection's total size is shown under the count, so Share and Delete always have room.
- Shorter About lines that fit on one line.

## 1.0.0

First release of AudioRecords, rewritten in Kotlin and Jetpack Compose from the 2022 Call
Records app.

- Works with any folder and any file naming, through file patterns you set up: choose the
  folders your audio is in, the file names to show, and how titles, dates and times are read.
- Search, date and time filters, sorting by date, name, size or length, a fast scroller and
  jumps to the top or bottom.
- Each audio shows its length and size, and a selection shows its total.
- Share or delete many audios at once.
- Backup and restore of your folders and file patterns, including automatic backups.
