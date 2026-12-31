package io.github.eternalbuilds.audiorecords.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.serialization.Serializable

/**
 * A file-name pattern, such as `Call Recording {Contact}_{date:yyMMdd}_{time:HHmmss}`.
 *
 * Parts in braces are fields; everything else must appear in the file name as written:
 * - `{Label}` is any text, named by the user (for example the contact or the subject).
 * - `{date:FORMAT}` and `{time:FORMAT}` are a date and a time, written with Java's
 *   [DateTimeFormatter] letters (`yyyy`, `yy`, `MM`, `dd`, `HH`, `hh`, `mm`, `ss`, `a`).
 * - `{*}` is text that is never shown.
 *
 * The pattern is matched against the whole file name, without its extension.
 *
 * @property hidden labels of the fields that are not shown. A new field is shown by default.
 */
@Serializable
data class NamePattern(val text: String, val hidden: Set<String> = emptySet()) {

  /** The pattern, compiled; `null` if it has a mistake, such as an unknown date letter. */
  val compiled: CompiledPattern? by lazy { CompiledPattern.compile(text) }
}

/** One field of a pattern. */
sealed interface Field {
  val label: String

  data class Text(override val label: String) : Field

  data class Date(val format: String) : Field {
    override val label = DATE
  }

  data class Time(val format: String) : Field {
    override val label = TIME
  }

  data object Skip : Field {
    override val label = "*"
  }

  companion object {
    const val DATE = "date"
    const val TIME = "time"
  }
}

/** What a pattern found in one file name. */
data class NameMatch(
    /** The text fields, in pattern order, with their labels. */
    val texts: List<Pair<String, String>>,
    val date: LocalDate?,
    val time: LocalTime?,
)

class CompiledPattern private constructor(val fields: List<Field>, private val regex: Regex) {

  /** Matches [name] (a file name without extension), or returns `null`. */
  fun match(name: String): NameMatch? {
    val m = regex.matchEntire(name) ?: return null
    val texts = mutableListOf<Pair<String, String>>()
    var date: LocalDate? = null
    var time: LocalTime? = null
    // Skip fields have no group, so groups and fields are walked separately.
    var group = 1
    for (field in fields) {
      when (field) {
        Field.Skip -> {}
        is Field.Text -> texts += field.label to m.groupValues[group++].trim()
        is Field.Date ->
            date = parse(m.groupValues[group++], field.format) { s, f -> LocalDate.parse(s, f) }
                ?: return null
        is Field.Time ->
            time = parse(m.groupValues[group++], field.format) { s, f -> LocalTime.parse(s, f) }
                ?: return null
      }
    }
    return NameMatch(texts, date, time)
  }

  companion object {
    private val FIELD = Regex("""\{([^\{\}]*)\}""")
    private val DATE_LETTERS = setOf('y', 'u', 'M', 'd')
    private val TIME_LETTERS = setOf('H', 'h', 'm', 's', 'a')

    fun compile(text: String): CompiledPattern? {
      if (text.isBlank()) return null
      val fields = mutableListOf<Field>()
      val regex = StringBuilder()
      var last = 0
      for (m in FIELD.findAll(text)) {
        if (m.range.first > last) regex.append(Regex.escape(text.substring(last, m.range.first)))
        val field = parseField(m.groupValues[1].trim()) ?: return null
        // A pattern may only have one date and one time.
        if (field !is Field.Text && field != Field.Skip && fields.any { it.label == field.label }) return null
        if (field is Field.Text && fields.any { it.label.equals(field.label, ignoreCase = true) }) return null
        fields += field
        regex.append(
            when (field) {
              Field.Skip -> ".*?"
              is Field.Text -> "(.+?)"
              is Field.Date -> "(" + formatRegex(field.format, DATE_LETTERS) + ")"
              is Field.Time -> "(" + formatRegex(field.format, TIME_LETTERS) + ")"
            })
        last = m.range.last + 1
      }
      if (last < text.length) regex.append(Regex.escape(text.substring(last)))
      if (text.count { it == '{' } != fields.size || text.count { it == '}' } != fields.size) return null
      if (fields.isEmpty()) return null
      // Unknown letters and the like are found by building the formatter now.
      for (f in fields) {
        val format = (f as? Field.Date)?.format ?: (f as? Field.Time)?.format ?: continue
        if (runCatching { formatter(format) }.isFailure) return null
      }
      return CompiledPattern(fields, Regex(regex.toString()))
    }

    private fun parseField(body: String): Field? {
      if (body == "*") return Field.Skip
      val colon = body.indexOf(':')
      if (colon >= 0) {
        val kind = body.substring(0, colon).trim().lowercase(Locale.ROOT)
        val format = body.substring(colon + 1).trim()
        if (format.isEmpty()) return null
        return when (kind) {
          Field.DATE -> if (format.all { it in DATE_LETTERS || !it.isLetter() } && format.any { it.isLetter() }) Field.Date(format) else null
          Field.TIME -> if (format.all { it in TIME_LETTERS || !it.isLetter() } && format.any { it.isLetter() }) Field.Time(format) else null
          else -> null
        }
      }
      if (body.isEmpty() || body.equals(Field.DATE, true) || body.equals(Field.TIME, true)) return null
      return Field.Text(body)
    }

    /** A regex for text written in [format]: digits for number letters, AM/PM for `a`. */
    private fun formatRegex(format: String, letters: Set<Char>): String {
      val out = StringBuilder()
      var i = 0
      while (i < format.length) {
        val c = format[i]
        var j = i
        while (j < format.length && format[j] == c) j++
        val run = j - i
        out.append(
            when {
              c == 'a' -> "(?:AM|PM|am|pm)"
              c in letters ->
                  // One letter means "at least one digit" in DateTimeFormatter.
                  if (run == 1) "\\d{1,2}" else "\\d{$run}"
              else -> Regex.escape(format.substring(i, j))
            })
        i = j
      }
      return out.toString()
    }

    private fun formatter(format: String): DateTimeFormatter =
        DateTimeFormatter.ofPattern(format, Locale.ENGLISH)

    private inline fun <T> parse(s: String, format: String, f: (String, DateTimeFormatter) -> T): T? =
        try {
          // AM/PM in English; letters are upper-cased because the formatter wants "PM".
          f(if ('a' in format) s.uppercase(Locale.ROOT) else s, formatter(format))
        } catch (_: DateTimeParseException) {
          null
        }
  }
}

/**
 * Suggests a pattern for [name] (without extension): an 8-digit date such as `20261231`, a
 * 6-digit one such as `261231`, and a 6- or 4-digit time after it become date and time fields,
 * and the remaining text becomes one `{Name}` field.
 */
fun suggestPattern(name: String): String {
  data class Hit(val range: IntRange, val field: String)

  val hits = mutableListOf<Hit>()
  fun free(r: IntRange) = hits.none { it.range.first <= r.last && r.first <= it.range.last }

  // Dates first, longest first, and only when they are real dates.
  for ((len, format) in listOf(8 to "yyyyMMdd", 6 to "yyMMdd")) {
    if (hits.isNotEmpty()) break
    for (m in Regex("""(?<!\d)\d{$len}(?!\d)""").findAll(name)) {
      val ok = runCatching { LocalDate.parse(m.value, DateTimeFormatter.ofPattern(format)) }.isSuccess
      if (ok && free(m.range)) {
        hits += Hit(m.range, "{date:$format}")
        break
      }
    }
  }
  // Also dates written with separators, such as 2026-12-31.
  if (hits.isEmpty()) {
    Regex("""(?<!\d)(\d{4})([-._])(\d{2})\2(\d{2})(?!\d)""").find(name)?.let { m ->
      val sep = m.groupValues[2]
      hits += Hit(m.range, "{date:yyyy${sep}MM${sep}dd}")
    }
  }
  val after = hits.firstOrNull()?.range?.last ?: -1
  for ((re, format) in
      listOf(
          Regex("""(?<!\d)\d{6}(?!\d)""") to "HHmmss",
          Regex("""(?<!\d)\d{2}([-.:])\d{2}\1\d{2}(?!\d)""") to "",
          Regex("""(?<!\d)\d{4}(?!\d)""") to "HHmm",
      )) {
    val m = re.findAll(name).firstOrNull { it.range.first > after && free(it.range) } ?: continue
    val f = format.ifEmpty { m.value[2].let { s -> "HH${s}mm${s}ss" } }
    if (runCatching { LocalTime.parse(m.value, DateTimeFormatter.ofPattern(f)) }.isSuccess) {
      hits += Hit(m.range, "{time:$f}")
      break
    }
  }
  hits.sortBy { it.range.first }

  // The text between the fields becomes Name, then Detail, Detail 2 and so on.
  val out = StringBuilder()
  var last = 0
  var texts = 0
  fun text(gap: String) = out.append(textPart(gap) { texts++.let { n -> textLabel(n) } })
  for (h in hits) {
    text(name.substring(last, h.range.first))
    out.append(h.field)
    last = h.range.last + 1
  }
  text(name.substring(last))
  return if (hits.isEmpty()) "{Name}" else out.toString()
}

private fun textLabel(n: Int) = when (n) {
  0 -> "Name"
  1 -> "Detail"
  else -> "Detail $n"
}

/** Keeps separators such as `_` or ` - ` literal; the words in between become one field. */
private fun textPart(gap: String, label: () -> String): String {
  val lead = gap.takeWhile { !it.isLetterOrDigit() }
  if (lead.length == gap.length) return gap
  val trail = gap.takeLastWhile { !it.isLetterOrDigit() }
  return lead + "{" + label() + "}" + trail
}

/**
 * Suggests a pattern from several file names of one folder: the pattern for the first name,
 * with the words every name starts with (such as `Call Recording `) kept as fixed text.
 */
fun suggestPattern(names: List<String>): String {
  val first = names.firstOrNull() ?: return "{Name}"
  val pattern = suggestPattern(first)
  if (names.size < 2 || !pattern.startsWith("{Name}")) return pattern
  var prefix = first
  for (n in names) {
    var i = 0
    while (i < prefix.length && i < n.length && prefix[i] == n[i]) i++
    prefix = prefix.substring(0, i)
  }
  // Whole words only, ending at a space or separator.
  val cut = prefix.indexOfLast { !it.isLetterOrDigit() }
  if (cut < 0) return pattern
  prefix = prefix.substring(0, cut + 1)
  if (prefix.isBlank() || prefix.length >= first.length) return pattern
  val candidate = prefix.replace("{", "").replace("}", "") + pattern
  // Only if every name still matches.
  val compiled = CompiledPattern.compile(candidate) ?: return pattern
  return if (names.all { compiled.match(it) != null }) candidate else pattern
}
