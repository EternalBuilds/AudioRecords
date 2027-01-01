package io.github.eternalbuilds.audiorecords

import io.github.eternalbuilds.audiorecords.data.AppSettings
import io.github.eternalbuilds.audiorecords.data.Audio
import io.github.eternalbuilds.audiorecords.data.AudioFile
import io.github.eternalbuilds.audiorecords.data.BackupFormatException
import io.github.eternalbuilds.audiorecords.data.FilePattern
import io.github.eternalbuilds.audiorecords.data.FileTime
import io.github.eternalbuilds.audiorecords.data.Filter
import io.github.eternalbuilds.audiorecords.data.FolderSource
import io.github.eternalbuilds.audiorecords.data.PatternCheck
import io.github.eternalbuilds.audiorecords.data.PatternError
import io.github.eternalbuilds.audiorecords.data.Sort
import io.github.eternalbuilds.audiorecords.data.checkTitle
import io.github.eternalbuilds.audiorecords.data.compilePattern
import io.github.eternalbuilds.audiorecords.data.decodeBackup
import io.github.eternalbuilds.audiorecords.data.describe
import io.github.eternalbuilds.audiorecords.data.describeAll
import io.github.eternalbuilds.audiorecords.data.encodeBackup
import io.github.eternalbuilds.audiorecords.data.matches
import io.github.eternalbuilds.audiorecords.data.sortedBy
import io.github.eternalbuilds.audiorecords.data.withImport
import io.github.eternalbuilds.kit.backup.Frequency
import io.github.eternalbuilds.kit.backup.Schedule
import io.github.eternalbuilds.kit.backup.nextRun
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NamePatternTest {
  private val utc = ZoneOffset.UTC
  private val added = Instant.parse("2026-12-01T08:00:00Z")
  private val modified = Instant.parse("2026-12-02T09:30:00Z")

  private fun file(name: String, folder: String = "Recordings/Call/", id: Long = name.hashCode().toLong(), size: Long = 100) =
      AudioFile(id, "$name.m4a", FolderSource.PRIMARY_VOLUME, folder, size, 1000, added, modified, "audio/mp4")

  private val call = FilePattern("Call Recording {name}_{date:yyMMdd}_{time:HHmmss}", "{name}")

  private fun error(text: String) = (compilePattern(text) as? PatternCheck.Error)?.error

  @Test
  fun `reads the name, date and time`() {
    val m = (compilePattern(call.pattern) as PatternCheck.Ok).compiled.match("Call Recording John Smith_261231_143005")!!
    assertEquals("John Smith", m.values["name"])
    assertEquals(LocalDate.of(2026, 12, 31), m.date)
    assertEquals(LocalTime.of(14, 30, 5), m.time)
  }

  @Test
  fun `the title is built from several variables`() {
    val p = FilePattern("{who}-{topic}_{date:yyyy-MM-dd}", "{topic} with {who}")
    val a = describe(file("Anna-Budget_2026-12-30"), FolderSource(path = "Recordings/Call/", patterns = listOf(p)), utc)!!
    assertEquals("Budget with Anna", a.title)
    // No time in the name: it comes from the file's creation time.
    assertEquals(LocalDateTime.of(2026, 12, 30, 8, 0), a.dateTime)
  }

  @Test
  fun `without a date in the name, created or modified time is used`() {
    val folder = { t: FileTime -> FolderSource(path = "Recordings/Call/", patterns = listOf(FilePattern("Voice {n}", "{n}", t))) }
    assertEquals(LocalDateTime.of(2026, 12, 1, 8, 0), describe(file("Voice 001"), folder(FileTime.CREATED), utc)!!.dateTime)
    assertEquals(LocalDateTime.of(2026, 12, 2, 9, 30), describe(file("Voice 001"), folder(FileTime.MODIFIED), utc)!!.dateTime)
  }

  @Test
  fun `only files that fit a pattern in an added folder are shown`() {
    val folders = listOf(FolderSource(path = "Recordings/Call/", patterns = listOf(call)))
    val files =
        listOf(
            file("Call Recording Mom_261230_201500"),
            file("Something else"),
            file("Call Recording Dad_261230_201500", folder = "Music/"),
        )
    val shown = describeAll(files, folders)
    assertEquals(listOf("Mom"), shown.map { it.title })
  }

  @Test
  fun `a folder without patterns shows nothing`() {
    assertTrue(describeAll(listOf(file("Anything")), listOf(FolderSource(path = "Recordings/Call/"))).isEmpty())
  }

  @Test
  fun `mistakes are named`() {
    assertEquals(PatternError.EMPTY, error(" "))
    assertEquals(PatternError.BRACES, error("{name"))
    assertEquals(PatternError.EMPTY_PART, error("a {} b"))
    assertEquals(PatternError.BAD_NAME, error("{1abc}"))
    assertEquals(PatternError.TWO_DATES, error("{date:yyMMdd}{date:dd}"))
    assertEquals(PatternError.SAME_NAME, error("{a}_{A}"))
    assertEquals(PatternError.BAD_DATE, error("{date:HHmm}"))
    assertEquals(PatternError.BAD_TIME, error("{time:yyyy}"))
  }

  @Test
  fun `the title must use known variables`() {
    val c = (compilePattern("{a}_{b}") as PatternCheck.Ok).compiled
    assertNull(checkTitle("{a} - {b}", c))
    assertEquals(PatternError.TITLE_EMPTY, checkTitle(" ", c))
    assertEquals(PatternError.TITLE_UNKNOWN, checkTitle("{c}", c))
    assertNull(FilePattern("{a}_{b}", "{c}").compiled)
    assertNotNull(FilePattern("{a}_{b}", "{b}").compiled)
  }

  @Test
  fun `date formats in any order and case`() {
    fun date(format: String, name: String) =
        (compilePattern("{n}_{date:$format}") as PatternCheck.Ok).compiled.match("x_$name")?.date
    val d = LocalDate.of(2026, 12, 31)
    assertEquals(d, date("yyyy-MM-dd", "2026-12-31"))
    assertEquals(d, date("yyMMdd", "261231"))
    assertEquals(d, date("yyyyMMdd", "20261231"))
    assertEquals(d, date("dd.MM.yyyy", "31.12.2026"))
    // Lower-case mm would be minutes and YYYY the week year (2027 for this day); here both mean
    // what they must in a date.
    assertEquals(d, date("yyyy-mm-dd", "2026-12-31"))
    assertEquals(d, date("YYYY-MM-DD", "2026-12-31"))
    val t = (compilePattern("{n}_{time:HH-MM-SS}") as PatternCheck.Ok).compiled.match("x_14-30-05")?.time
    assertEquals(LocalTime.of(14, 30, 5), t)
  }

  @Test
  fun `month and day names, and AM or PM, in any case`() {
    fun date(format: String, name: String) =
        (compilePattern("{n}_{date:$format}") as PatternCheck.Ok).compiled.match("x_$name")?.date
    val d = LocalDate.of(2026, 12, 31)
    assertEquals(d, date("dd MMM yyyy", "31 Dec 2026"))
    assertEquals(d, date("dd-MMM-yyyy", "31-dec-2026"))
    assertEquals(d, date("dd MMMM yyyy", "31 December 2026"))
    assertEquals(d, date("EEE dd MMM yyyy", "Thu 31 DEC 2026"))
    // A day name that doesn't fit the date is no match, rather than a wrong date.
    assertEquals(null, date("EEE dd MMM yyyy", "Mon 31 Dec 2026"))
    val t = (compilePattern("{n}_{time:hh-mm a}") as PatternCheck.Ok).compiled.match("x_02-30 pm")?.time
    assertEquals(LocalTime.of(14, 30), t)
  }

  @Test
  fun `the name's date and time can be ignored`() {
    val p = call.copy(useNameTime = false, fileTime = FileTime.MODIFIED)
    val a = describe(file("Call Recording Mom_261230_201500"), FolderSource(path = "Recordings/Call/", patterns = listOf(p)), utc)!!
    assertEquals(LocalDateTime.of(2026, 12, 2, 9, 30), a.dateTime)
  }

  private fun name(pattern: String, file: String) =
      (compilePattern(pattern) as PatternCheck.Ok).compiled.match(file)?.values?.get("name")

  @Test
  fun `text in square brackets may be missing`() {
    val p = "Call [recording ]{name}"
    assertEquals("Mom", name(p, "Call recording Mom"))
    assertEquals("Mom", name(p, "Call Mom"))
    assertNull(name(p, "Voice Mom"))
  }

  @Test
  fun `square brackets can offer choices`() {
    val p = "Call [recording|rec] {name}"
    assertEquals("Mom", name(p, "Call recording Mom"))
    assertEquals("Mom", name(p, "Call rec Mom"))
    assertEquals("Mom", name(p, "Call  Mom"))
    // The longest choice is tried first, so "rec" doesn't leave "ording" in the name.
    assertEquals("Mom", name("Call [rec|recording ]{name}", "Call recording Mom"))
  }

  @Test
  fun `any text is skipped`() {
    assertEquals("Mom", name("{*}Call {name}_{*}", "2026 Call Mom_x1"))
    assertEquals("Mom", name("{*}Call {name}_{*}", "Call Mom_"))
    val c = (compilePattern("{*} {name}") as PatternCheck.Ok).compiled
    assertEquals(listOf("name"), c.variables)
    assertEquals(PatternError.TITLE_UNKNOWN, checkTitle("{*}", c))
  }

  @Test
  fun `a backslash makes brackets plain text`() {
    assertEquals("Mom", name("\\[Call\\] {name}", "[Call] Mom"))
    assertNull(name("\\[Call\\] {name}", "Call Mom"))
  }

  @Test
  fun `bracket mistakes are named`() {
    assertEquals(PatternError.BRACKETS, error("Call [recording {name}"))
    assertEquals(PatternError.BRACKETS, error("Call ] {name}"))
    assertEquals(PatternError.EMPTY_OPTIONAL, error("Call [] {name}"))
    assertEquals(PatternError.PART_IN_OPTIONAL, error("Call [{name}]"))
    assertEquals(PatternError.BRACES, error("Call } {name}"))
  }

  @Test
  fun `AM and PM times are read`() {
    val c = (compilePattern("{n} {time:hh-mm a}") as PatternCheck.Ok).compiled
    assertEquals(LocalTime.of(21, 5), c.match("Memo 09-05 pm")!!.time)
  }

  private fun audio(title: String, size: Long = 1) =
      Audio(file(title, size = size), title, LocalDateTime.of(2026, 12, 31, 10, 0), "external_primary:Recordings/Call/")

  @Test
  fun `names sort A to Z and Z to A`() {
    val list = listOf(audio("bravo"), audio("Alpha"), audio("charlie"))
    assertEquals(listOf("Alpha", "bravo", "charlie"), list.sortedBy(Sort.NAME_AZ).map { it.title })
    assertEquals(listOf("charlie", "bravo", "Alpha"), list.sortedBy(Sort.NAME_ZA).map { it.title })
  }

  @Test
  fun `the folder filter uses the folder key`() {
    val a = audio("x")
    assertTrue(Filter(folders = setOf("external_primary:Recordings/Call/")).matches(a))
    assertTrue(!Filter(folders = setOf("external_primary:Music/")).matches(a))
  }

  @Test
  fun `a backup round-trips the folders and sort`() {
    val settings = AppSettings(folders = listOf(FolderSource(path = "Recordings/Call/", patterns = listOf(call))), sort = Sort.NAME_ZA)
    val back = AppSettings().withImport(decodeBackup(encodeBackup(settings)))
    assertEquals(settings.folders, back.folders)
    assertEquals(Sort.NAME_ZA, back.sort)
    assertTrue(back.onboarded)
  }

  @Test
  fun `a backup carries the automatic backup settings, and the folder only when it can be written`() {
    val auto = io.github.eternalbuilds.audiorecords.data.AutoExport(
        enabled = true, folderUri = "content://tree/backups", frequency = Frequency.MONTHLY, hour = 23, keep = 9, lastRunAt = 42)
    val text = encodeBackup(AppSettings(autoExport = auto))
    assertTrue("when the last one ran stays on the old phone", !text.contains("\"lastRunAt\": 42"))

    // The same phone, still allowed to write there: everything comes back.
    val same = AppSettings().withImport(decodeBackup(text)) { true }.autoExport
    assertEquals(auto.copy(lastRunAt = 0), same)
    // A new phone can't write to the old folder: the schedule comes back, off, with no folder.
    val fresh = AppSettings().withImport(decodeBackup(text)) { false }.autoExport
    assertEquals(auto.copy(enabled = false, folderUri = "", lastRunAt = 0), fresh)
    // A backup from before this keeps the phone's own settings.
    val mine = AppSettings(autoExport = auto)
    assertEquals(auto, mine.withImport(decodeBackup("""{"app":"io.github.eternalbuilds.audiorecords","folders":[]}""")).autoExport)
  }

  @Test(expected = BackupFormatException::class)
  fun `other files are not imported`() {
    decodeBackup("""{"app":"something.else","folders":[]}""")
  }

  @Test
  fun `the next export follows the schedule`() {
    val now = ZonedDateTime.of(2026, 12, 31, 18, 0, 0, 0, utc)
    assertEquals(now.withHour(2).plusDays(1), nextRun(now, Schedule(Frequency.DAILY, 2, 0)))
    // 31 Dec 2026 is a Thursday; the next Sunday is 3 Jan.
    assertEquals(ZonedDateTime.of(2027, 1, 3, 2, 0, 0, 0, utc), nextRun(now, Schedule(Frequency.WEEKLY, 2, 0, dayOfWeek = 7)))
    assertEquals(ZonedDateTime.of(2027, 1, 1, 2, 0, 0, 0, utc), nextRun(now, Schedule(Frequency.MONTHLY, 2, 0, dayOfMonth = 1)))
  }
}
