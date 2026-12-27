package com.valutami.app.domain.timetable

data class ImportedLesson(
    val dayOfWeek: Int,
    val startMinute: Int,
    val endMinute: Int,
    val subjectText: String,
    val room: String = "",
    /** True when the source had no time and the app filled it in: the student must check it. */
    val timeGuessed: Boolean = false
)

/**
 * Reads a timetable typed or pasted by a student. Accepts day-by-day lists
 * ("Lunedì / 8:00-9:00 Italiano aula 12"), one-line days ("Mar: italiano, storia") and tables
 * pasted from Excel or a website (tab, ";" or "|" separated, or columns split by wide spaces).
 */
object TimetableTextParser {
    const val DEFAULT_FIRST_LESSON = 8 * 60
    private const val DEFAULT_LENGTH = 60

    private val dayPatterns = listOf(
        "lun(?:edi)?", "mar(?:tedi)?", "mer(?:coledi)?", "gio(?:vedi)?", "ven(?:erdi)?", "sab(?:ato)?", "dom(?:enica)?"
    ).map { Regex("^$it$") }
    private const val TIME = "([01]?\\d|2[0-3])(?:\\s*[:.,hH]\\s*([0-5]\\d))?"
    private val range = Regex("(?<!\\d)$TIME\\s*(?:-|–|—|/|→|\\balle\\b|\\ba\\b)\\s*$TIME(?!\\d)")
    private val singleTime = Regex("(?<!\\d)([01]?\\d|2[0-3])\\s*[:.hH]\\s*([0-5]\\d)(?!\\d)")
    private val ordinal = Regex("^\\s*([1-9]|10)\\s*(?:[ªa°^oº]\\b|[ªº°])?\\s*(?:ora\\b)?[).:\\s-]*", RegexOption.IGNORE_CASE)
    private val room = Regex("(?:\\b(?:aula|lab(?:oratorio)?)\\b\\.?\\s*[\\w./-]+(?:\\s+\\d\\w*)?)", RegexOption.IGNORE_CASE)
    private val parentheses = Regex("\\(([^)]*)\\)")
    private val noise = setOf("", "-", "--", "/", "x", "libero", "libera", "ricreazione", "intervallo", "pausa", "pranzo", "mensa")

    fun parseDay(text: String): Int? {
        val clean = SubjectMatcher.normalize(text)
        val index = dayPatterns.indexOfFirst { it.matches(clean) }
        return if (index >= 0) index + 1 else null
    }

    fun parseRange(text: String): Pair<Int, Int>? {
        val m = range.find(text) ?: return null
        val start = m.groupValues[1].toInt() * 60 + (m.groupValues[2].toIntOrNull() ?: 0)
        val end = m.groupValues[3].toInt() * 60 + (m.groupValues[4].toIntOrNull() ?: 0)
        return if (end > start && end - start <= 8 * 60) start to end else null
    }

    fun parseTimes(text: String): List<Int> =
        singleTime.findAll(text).map { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }.toList()

    fun splitSubjectAndRoom(text: String): Pair<String, String> {
        var rest = text
        var found = ""
        parentheses.find(rest)?.let {
            found = it.groupValues[1].trim()
            rest = rest.replace(it.value, " ")
        }
        // "Lab" alone in a name such as "Lab Informatica" is part of the subject, not a room.
        if (found.isEmpty()) {
            room.find(rest)?.takeIf { it.value.any(Char::isDigit) || it.value.startsWith("aula", true) }?.let {
                found = it.value.trim()
                rest = rest.replace(it.value, " ")
            }
        }
        return rest.replace(Regex("\\s+"), " ").trim(' ', '-', '–', ':', ',', ';', '.', '|', '•', '*') to found
    }

    fun parse(text: String): List<ImportedLesson> {
        val lines = text.replace("\r", "").split('\n').filter { it.isNotBlank() }
        val table = parseTable(lines)
        return mergeConsecutive(table.ifEmpty { parseList(lines) })
    }

    private fun splitCells(line: String): List<String> = when {
        '\t' in line -> line.split('\t')
        '|' in line -> line.trim().trim('|').split('|')
        line.count { it == ';' } >= 2 -> line.split(';')
        else -> line.trim().split(Regex("\\s{2,}"))
    }.map { it.trim() }

    private fun parseTable(lines: List<String>): List<ImportedLesson> {
        val headerIndex = lines.indexOfFirst { line -> splitCells(line).count { parseDay(it) != null } >= 2 }
        if (headerIndex < 0) return emptyList()
        val header = splitCells(lines[headerIndex])
        val headerDays = header.map(::parseDay)
        val firstDayCell = headerDays.indexOfFirst { it != null }
        val result = mutableListOf<ImportedLesson>()
        var cursor = DEFAULT_FIRST_LESSON

        for (line in lines.drop(headerIndex + 1)) {
            val cells = splitCells(line)
            if (cells.size < 2) continue
            val label = cells.first()
            val labelRange = parseRange(label)
            val labelStart = parseTimes(label).firstOrNull()
            val labelOrdinal = ordinal.find(label)?.takeIf { it.value.trim() == label.trim() }?.groupValues?.get(1)?.toIntOrNull()
            val hasLabel = labelRange != null || labelStart != null || labelOrdinal != null || firstDayCell > 0
            // The header often loses its empty first cell when pasted: realign it with the rows.
            val shift = if (hasLabel && firstDayCell == 0) 1 else 0

            val guessed = labelRange == null && labelStart == null
            val start = labelRange?.first ?: labelStart
                ?: labelOrdinal?.let { DEFAULT_FIRST_LESSON + (it - 1) * DEFAULT_LENGTH } ?: cursor
            val end = labelRange?.second ?: (start + DEFAULT_LENGTH)
            cursor = end

            headerDays.forEachIndexed { index, day ->
                if (day == null) return@forEachIndexed
                val (subject, where) = splitSubjectAndRoom(cells.getOrNull(index + shift).orEmpty())
                if (!isSubject(subject)) return@forEachIndexed
                result += ImportedLesson(day, start, end, subject, where, guessed)
            }
        }
        return result
    }

    private fun parseList(lines: List<String>): List<ImportedLesson> {
        val result = mutableListOf<ImportedLesson>()
        var day: Int? = null
        var cursor = DEFAULT_FIRST_LESSON

        for (raw in lines) {
            var line = raw.trim().trimStart('•', '*', '-', '–').trim()
            val firstWord = line.takeWhile { it.isLetter() || it == '\'' || it == '’' || it == '`' }
            parseDay(firstWord)?.let {
                day = it
                cursor = DEFAULT_FIRST_LESSON
                line = line.drop(firstWord.length).trimStart(' ', ':', '-', '–', ',', '.', '=', '\'', '’')
            }
            val currentDay = day ?: continue
            if (line.isBlank()) continue

            val timed = range.findAll(line).toList()
            val parts = when {
                timed.size > 1 -> timed.mapIndexed { i, m ->
                    line.substring(m.range.first, timed.getOrNull(i + 1)?.range?.first ?: line.length)
                }
                timed.isEmpty() && parseTimes(line).isEmpty() -> line.split(',', ';', '/').filter { it.isNotBlank() }
                else -> listOf(line)
            }
            for (part in parts) {
                val found = parseRange(part)
                val single = if (found == null) singleTime.find(part) else null
                val hour = if (found == null && single == null) {
                    ordinal.find(part)?.groupValues?.get(1)?.toIntOrNull()
                } else {
                    null
                }
                val start = found?.first
                    ?: single?.let { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
                    ?: hour?.let { DEFAULT_FIRST_LESSON + (it - 1) * DEFAULT_LENGTH }
                    ?: cursor
                val end = found?.second ?: (start + DEFAULT_LENGTH)
                val rest = when {
                    found != null -> part.replaceFirst(range, " ")
                    single != null -> part.replaceFirst(singleTime, " ")
                    hour != null -> part.replaceFirst(ordinal, " ")
                    else -> part
                }
                val (subject, where) = splitSubjectAndRoom(rest)
                // A break without a subject still takes time.
                cursor = end
                if (!isSubject(subject)) continue
                result += ImportedLesson(currentDay, start, end, subject, where, found == null && single == null)
            }
        }
        return result
    }

    private fun isSubject(text: String): Boolean =
        SubjectMatcher.normalize(text) !in noise && text.count(Char::isLetter) >= 2

    /** Two identical back-to-back hours become a single two-hour lesson. */
    fun mergeConsecutive(lessons: List<ImportedLesson>): List<ImportedLesson> {
        val result = mutableListOf<ImportedLesson>()
        for (lesson in lessons.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute }))) {
            val last = result.lastOrNull()
            if (last != null && last.dayOfWeek == lesson.dayOfWeek && last.endMinute == lesson.startMinute &&
                SubjectMatcher.normalize(last.subjectText) == SubjectMatcher.normalize(lesson.subjectText) &&
                last.room.equals(lesson.room, ignoreCase = true)
            ) {
                result[result.lastIndex] = last.copy(endMinute = lesson.endMinute, timeGuessed = last.timeGuessed || lesson.timeGuessed)
            } else {
                result += lesson
            }
        }
        return result
    }
}
