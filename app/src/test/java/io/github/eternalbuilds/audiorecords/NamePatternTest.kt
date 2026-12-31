package io.github.eternalbuilds.audiorecords

import io.github.eternalbuilds.audiorecords.data.AudioFile
import io.github.eternalbuilds.audiorecords.data.Filter
import io.github.eternalbuilds.audiorecords.data.NamePattern
import io.github.eternalbuilds.audiorecords.data.describe
import io.github.eternalbuilds.audiorecords.data.matches
import io.github.eternalbuilds.audiorecords.data.suggestPattern
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NamePatternTest {
  private val samsung = "Call Recording {Contact}_{date:yyMMdd}_{time:HHmmss}"

  private fun file(name: String, modified: String = "2026-01-02T03:04:05Z") =
      AudioFile(1, name, "Recordings/Call/", 1000, 60_000, Instant.parse(modified), "audio/mp4")

  @Test
  fun `samsung call recording is read`() {
    val m = NamePattern(samsung).compiled!!.match("Call Recording John Smith_261231_143005")!!
    assertEquals(listOf("Contact" to "John Smith"), m.texts)
    assertEquals(LocalDate.of(2026, 12, 31), m.date)
    assertEquals(LocalTime.of(14, 30, 5), m.time)
  }

  @Test
  fun `names with underscores still match`() {
    val m = NamePattern(samsung).compiled!!.match("Call Recording A_B_261231_143005")!!
    assertEquals("A_B", m.texts.single().second)
  }

  @Test
  fun `a wrong date does not match`() {
    assertNull(NamePattern(samsung).compiled!!.match("Call Recording John_261341_143005"))
    assertNull(NamePattern(samsung).compiled!!.match("Voice 001"))
  }

  @Test
  fun `12 hour times with am and pm`() {
    val m = NamePattern("{Name} {date:dd-MM-yyyy} {time:hh.mm a}").compiled!!.match("Lecture 05-03-2026 02.15 pm")!!
    assertEquals(LocalTime.of(14, 15), m.time)
    assertEquals(LocalDate.of(2026, 3, 5), m.date)
  }

  @Test
  fun `mistakes do not compile`() {
    for (bad in listOf("", "{}", "{date:}", "{date:qq}", "{Name", "{Name}{Name}", "{date:yy}{date:MM}", "{time:yyyy}", "plain text"))
        assertNull(bad, NamePattern(bad).compiled)
  }

  @Test
  fun `skip fields are not shown`() {
    val a = describe(file("REC_0042_Meeting.m4a"), listOf(NamePattern("REC_{*}_{Subject}")))
    assertEquals("Meeting", a.title)
  }

  @Test
  fun `hidden fields are left out of the title`() {
    val p = NamePattern("{Who} - {Topic} {date:yyyyMMdd}", hidden = setOf("Topic"))
    val a = describe(file("Anna - Budget 20261230.mp3"), listOf(p))
    assertEquals("Anna", a.title)
    assertEquals(LocalDateTime.of(2026, 12, 30, 0, 0), a.dateTime)
    assertTrue(a.showDate)
    assertFalse("no time in the name", a.showTime)
  }

  @Test
  fun `the first matching pattern wins and no match falls back to the file`() {
    val patterns = listOf(NamePattern("Voice {date:yyyyMMdd}"), NamePattern(samsung))
    assertEquals("John", describe(file("Call Recording John_261231_143005.m4a"), patterns).title)
    val plain = describe(file("Song.mp3"), patterns, ZoneOffset.UTC)
    assertEquals("Song", plain.title)
    assertEquals(LocalDateTime.of(2026, 1, 2, 3, 4, 5), plain.dateTime)
    assertFalse(plain.fromName)
  }

  @Test
  fun `a hidden date is still used for sorting and filtering`() {
    val p = NamePattern(samsung, hidden = setOf("date", "time"))
    val a = describe(file("Call Recording John_261231_143005.m4a"), listOf(p))
    assertFalse(a.showDate)
    assertFalse(a.showTime)
    assertTrue(Filter(fromDate = LocalDate.of(2026, 12, 31)).matches(a))
    assertFalse(Filter(toDate = LocalDate.of(2026, 12, 30)).matches(a))
  }

  @Test
  fun `suggestions find dates, times and a shared prefix`() {
    assertEquals("{Name}_{date:yyMMdd}_{time:HHmmss}", suggestPattern("Call Recording John_261231_143005"))
    assertEquals("{Name} {date:yyyy-MM-dd} {time:HH-mm-ss}", suggestPattern("Meeting 2026-12-31 09-15-00"))
    assertEquals("{Name}", suggestPattern("My song"))
    assertEquals(
        "Call Recording {Name}_{date:yyMMdd}_{time:HHmmss}",
        suggestPattern(listOf("Call Recording John_261231_143005", "Call Recording Anna_261230_090000")))
    // Every suggestion compiles and matches its own name.
    for (n in listOf("Voice 20261231 1015", "REC_20261231_101500_x", "a_261231")) {
      val p = suggestPattern(n)
      assertNotNull("$n -> $p", NamePattern(p).compiled?.match(n))
    }
  }
}

class FilterTest {
  private fun audio(title: String, at: LocalDateTime, folder: String = "Music/") =
      describe(
          AudioFile(1, "$title.mp3", folder, 1, 1, at.toInstant(ZoneOffset.UTC), "audio/mpeg"),
          emptyList(),
          ZoneOffset.UTC)

  private val evening = audio("Evening Talk", LocalDateTime.of(2026, 12, 30, 21, 30))

  @Test
  fun `text matches every word in any order, ignoring case`() {
    assertTrue(Filter(text = "talk EVEN").matches(evening))
    assertFalse(Filter(text = "talk morning").matches(evening))
  }

  @Test
  fun `time ranges can go past midnight`() {
    assertTrue(Filter(fromTime = LocalTime.of(21, 0), toTime = LocalTime.of(22, 0)).matches(evening))
    assertTrue(Filter(fromTime = LocalTime.of(20, 0), toTime = LocalTime.of(6, 0)).matches(evening))
    assertFalse(Filter(fromTime = LocalTime.of(6, 0), toTime = LocalTime.of(20, 0)).matches(evening))
  }

  @Test
  fun `dates and folders`() {
    assertTrue(Filter(fromDate = LocalDate.of(2026, 12, 30), toDate = LocalDate.of(2026, 12, 30)).matches(evening))
    assertFalse(Filter(fromDate = LocalDate.of(2026, 12, 31)).matches(evening))
    assertFalse(Filter(folders = setOf("Recordings/")).matches(evening))
    assertTrue(Filter(folders = setOf("Music/")).matches(evening))
  }
}
