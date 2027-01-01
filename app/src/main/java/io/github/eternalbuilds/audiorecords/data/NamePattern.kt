package io.github.eternalbuilds.audiorecords.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.serialization.Serializable

/** Where a file's date and time come from when its name has none. */
@Serializable
enum class FileTime {
  /** When the file was added to the phone, which for a recording is when it was made. */
  CREATED,
  MODIFIED,
}

/**
 * Which files of a folder to show, and how to read their names.
 *
 * [pattern] is matched against the whole file name, without its extension. Parts in braces are
 * read from the name; everything else must appear as written:
 * - `{name}` is any text, kept in a variable the user names.
 * - `{*}` is any text, maybe none, that isn't kept.
 * - `{date:FORMAT}` and `{time:FORMAT}` are an optional date and time, written with Java's
 *   [DateTimeFormatter] letters (`yyyy`, `yy`, `MM`, `MMM`, `MMMM`, `dd`, `EEE`, `EEEE`, `HH`,
 *   `hh`, `mm`, `ss`, `a`). Month and day names are English, in any case.
 * - `[text]` is text that may be missing, and `[one|other]` either of them or neither, so
 *   `Call [recording ]{name}` fits both "Call recording Mom" and "Call Mom".
 * - A backslash makes `{ } [ ] |` plain text: `\[`.
 *
 * [title] says what to show, from the variables: `Call with {name}`. The date and time come
 * from the name when it has them and [useNameTime] is on; otherwise from the file, as [fileTime]
 * says.
 */
@Serializable
data class FilePattern(
    val pattern: String,
    val title: String,
    val fileTime: FileTime = FileTime.CREATED,
    val useNameTime: Boolean = true,
) {
  val compiled: Compiled? by lazy { (compilePattern(pattern) as? PatternCheck.Ok)?.compiled?.takeIf { checkTitle(title, it) == null } }
}

/** One part of a pattern. */
sealed interface Part {
  data class Variable(val name: String) : Part

  /** `{*}`: any text, maybe none, that isn't kept. */
  data object AnyText : Part

  data class Date(val format: String) : Part

  data class Time(val format: String) : Part
}

/** What a pattern found in one file name. */
data class NameMatch(val values: Map<String, String>, val date: LocalDate?, val time: LocalTime?)

/** A mistake in a pattern or a title, for the editor to explain. */
enum class PatternError {
  EMPTY,
  BRACES,
  EMPTY_PART,
  BAD_NAME,
  TWO_DATES,
  TWO_TIMES,
  SAME_NAME,
  BAD_DATE,
  BAD_TIME,
  BRACKETS,
  EMPTY_OPTIONAL,
  PART_IN_OPTIONAL,
  TITLE_EMPTY,
  TITLE_BRACES,
  TITLE_UNKNOWN,
}

sealed interface PatternCheck {
  data class Ok(val compiled: Compiled) : PatternCheck

  data class Error(val error: PatternError) : PatternCheck
}

class Compiled internal constructor(val parts: List<Part>, private val regex: Regex) {
  val variables: List<String>
    get() = parts.filterIsInstance<Part.Variable>().map { it.name }

  val hasDate: Boolean
    get() = parts.any { it is Part.Date }

  val hasTime: Boolean
    get() = parts.any { it is Part.Time }

  /** Matches [name] (a file name without extension), or returns `null`. */
  fun match(name: String): NameMatch? {
    val m = regex.matchEntire(name) ?: return null
    val values = LinkedHashMap<String, String>()
    var date: LocalDate? = null
    var time: LocalTime? = null
    parts.forEachIndexed { i, part ->
      val text = m.groupValues[i + 1]
      when (part) {
        is Part.Variable -> values[part.name] = text.trim()
        Part.AnyText -> {}
        is Part.Date -> date = parse(text, part.format) { s, f -> LocalDate.parse(s, f) } ?: return null
        is Part.Time -> time = parse(text, part.format) { s, f -> LocalTime.parse(s, f) } ?: return null
      }
    }
    return NameMatch(values, date, time)
  }
}

// Braces escaped everywhere: Android's regex engine rejects a bare "}".
private val PART = Regex("""\{([^\{\}]*)\}""")
private val NAME = Regex("""[\p{L}_][\p{L}\p{N}_]*""")
private val DATE_LETTERS = setOf('y', 'u', 'M', 'd', 'E')
private val TIME_LETTERS = setOf('H', 'h', 'm', 's', 'a')

/** Characters a backslash makes plain text. */
private const val SPECIAL = "{}[]|\\"

fun compilePattern(text: String): PatternCheck {
  if (text.isBlank()) return PatternCheck.Error(PatternError.EMPTY)
  val parts = mutableListOf<Part>()
  val regex = StringBuilder()
  val plain = StringBuilder()
  fun flush() {
    if (plain.isNotEmpty()) regex.append(Regex.escape(plain.toString()))
    plain.clear()
  }
  var i = 0
  while (i < text.length) {
    val c = text[i]
    when {
      // \[ is a plain [, and so on.
      c == '\\' && i + 1 < text.length && text[i + 1] in SPECIAL -> {
        plain.append(text[i + 1])
        i += 2
      }
      c == '{' -> {
        val end = text.indexOf('}', i + 1)
        if (end < 0 || text.substring(i + 1, end).contains('{')) return PatternCheck.Error(PatternError.BRACES)
        val part =
            when (val p = parsePart(text.substring(i + 1, end).trim())) {
              is PartResult.Error -> return PatternCheck.Error(p.error)
              is PartResult.Ok -> p.part
            }
        when (part) {
          is Part.Date -> if (parts.any { it is Part.Date }) return PatternCheck.Error(PatternError.TWO_DATES)
          is Part.Time -> if (parts.any { it is Part.Time }) return PatternCheck.Error(PatternError.TWO_TIMES)
          is Part.Variable ->
              if (parts.any { it is Part.Variable && it.name.equals(part.name, ignoreCase = true) })
                  return PatternCheck.Error(PatternError.SAME_NAME)
          Part.AnyText -> {}
        }
        flush()
        parts += part
        regex.append(
            when (part) {
              is Part.Variable -> "(.+?)"
              Part.AnyText -> "(.*?)"
              is Part.Date -> "(" + formatRegex(part.format, DATE_LETTERS) + ")"
              is Part.Time -> "(" + formatRegex(part.format, TIME_LETTERS) + ")"
            })
        i = end + 1
      }
      // [text] may be there or not; [a|b] is a, b or neither.
      c == '[' -> {
        // A missing ] is named first, as it is the likelier mistake.
        if (!hasClosing(text, i + 1)) return PatternCheck.Error(PatternError.BRACKETS)
        val choices = mutableListOf(StringBuilder())
        var j = i + 1
        while (j < text.length && text[j] != ']') {
          val d = text[j]
          when {
            d == '\\' && j + 1 < text.length && text[j + 1] in SPECIAL -> {
              choices.last().append(text[j + 1])
              j++
            }
            d == '|' -> choices += StringBuilder()
            d == '{' || d == '}' -> return PatternCheck.Error(PatternError.PART_IN_OPTIONAL)
            d == '[' -> return PatternCheck.Error(PatternError.BRACKETS)
            else -> choices.last().append(d)
          }
          j++
        }
        if (j >= text.length) return PatternCheck.Error(PatternError.BRACKETS)
        if (choices.all { it.isEmpty() }) return PatternCheck.Error(PatternError.EMPTY_OPTIONAL)
        flush()
        // Longest first, so "recording " is tried before "rec".
        val alternatives = choices.map { it.toString() }.filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }
        regex.append("(?:").append(alternatives.joinToString("|") { Regex.escape(it) }).append(")?")
        i = j + 1
      }
      c == '}' -> return PatternCheck.Error(PatternError.BRACES)
      c == ']' -> return PatternCheck.Error(PatternError.BRACKETS)
      else -> {
        plain.append(c)
        i++
      }
    }
  }
  flush()
  return PatternCheck.Ok(Compiled(parts, Regex(regex.toString())))
}

/** Whether a `]` without a backslash follows [from], before any other `[`. */
private fun hasClosing(text: String, from: Int): Boolean {
  var j = from
  while (j < text.length) {
    when (text[j]) {
      '\\' -> j++
      ']' -> return true
      '[' -> return false
    }
    j++
  }
  return false
}

private sealed interface PartResult {
  data class Ok(val part: Part) : PartResult

  data class Error(val error: PatternError) : PartResult
}

private fun parsePart(body: String): PartResult {
  if (body.isEmpty()) return PartResult.Error(PatternError.EMPTY_PART)
  if (body == "*") return PartResult.Ok(Part.AnyText)
  val colon = body.indexOf(':')
  if (colon >= 0) {
    val kind = body.substring(0, colon).trim().lowercase(Locale.ROOT)
    val written = body.substring(colon + 1).trim()
    val (letters, error) =
        when (kind) {
          "date" -> DATE_LETTERS to PatternError.BAD_DATE
          "time" -> TIME_LETTERS to PatternError.BAD_TIME
          else -> return PartResult.Error(PatternError.BAD_NAME)
        }
    val format = forgiving(written, kind == "date")
    val ok =
        format.any { it.isLetter() } &&
            format.all { it in letters || !it.isLetter() } &&
            runCatching { formatter(format) }.isSuccess
    if (!ok) return PartResult.Error(error)
    return PartResult.Ok(if (kind == "date") Part.Date(format) else Part.Time(format))
  }
  if (!NAME.matches(body)) return PartResult.Error(PatternError.BAD_NAME)
  return PartResult.Ok(Part.Variable(body))
}

/**
 * Accepts upper or lower case where only one meaning fits. Java's letters are case-sensitive:
 * `YYYY` is the week-based year (wrong for a few days around New Year), `DD` the day of the year,
 * and `mm` minutes, so in a date they would misread names. A date only has years, months and
 * days, and a time only hours, minutes, seconds and AM/PM, so each is mapped to that meaning.
 * Only `H` (0–23) and `h` (1–12) keep their case, as both are hours.
 */
private fun forgiving(format: String, date: Boolean): String =
    String(
        format
            .map { c ->
              if (date) {
                when (c) {
                  'Y', 'U', 'u' -> 'y'
                  'm' -> 'M'
                  'D' -> 'd'
                  'e' -> 'E'
                  else -> c
                }
              } else {
                when (c) {
                  'M' -> 'm'
                  'S' -> 's'
                  'A' -> 'a'
                  else -> c
                }
              }
            }
            .toCharArray())

/** Checks [title] against the variables of [compiled]; null when it is fine. */
fun checkTitle(title: String, compiled: Compiled): PatternError? {
  if (title.isBlank()) return PatternError.TITLE_EMPTY
  val used = PART.findAll(title).map { it.groupValues[1].trim() }.toList()
  if (title.count { it == '{' } != used.size || title.count { it == '}' } != used.size) return PatternError.TITLE_BRACES
  if (used.any { u -> compiled.variables.none { it.equals(u, ignoreCase = true) } }) return PatternError.TITLE_UNKNOWN
  return null
}

/** The title for [match]: [title] with each `{variable}` replaced by its text. */
fun buildTitle(title: String, match: NameMatch): String =
    PART.replace(title) { m ->
          val key = m.groupValues[1].trim()
          match.values.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value.orEmpty()
        }
        .replace(Regex("\\s+"), " ")
        .trim()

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
          c == 'a' -> "(?:[AaPp][Mm])"
          // MMM is a month's short name (Jan), MMMM its full name; EEE and EEEE the same for the day.
          (c == 'M' && run >= 3) || c == 'E' -> if (run >= 4) "[A-Za-z]{3,9}" else "[A-Za-z]{3}"
          // One letter means "one or two digits" in DateTimeFormatter.
          c in letters -> if (run == 1) "\\d{1,2}" else "\\d{$run}"
          else -> Regex.escape(format.substring(i, j))
        })
    i = j
  }
  return out.toString()
}

/** Month and day names and AM/PM in English, in any case. */
private fun formatter(format: String): DateTimeFormatter =
    DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(format).toFormatter(Locale.ENGLISH)

private inline fun <T> parse(s: String, format: String, f: (String, DateTimeFormatter) -> T): T? =
    try {
      f(s, formatter(format))
    } catch (_: DateTimeParseException) {
      null
    }
