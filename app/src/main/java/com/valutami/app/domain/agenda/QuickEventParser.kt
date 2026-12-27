package com.valutami.app.domain.agenda

import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.timetable.SubjectMatcher
import com.valutami.app.domain.timetable.TimetableTextParser
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class QuickEvent(
    val type: AgendaEventType,
    val subject: SubjectEntity?,
    val date: LocalDate,
    val dateRecognized: Boolean,
    val startMinute: Int?,
    val title: String
)

/** Turns "verifica mate venerdì 8:15 limiti" into an agenda event, on the device and without AI. */
object QuickEventParser {
    private val types = listOf(
        AgendaEventType.PRATICO to listOf("prova pratica", "pratico", "pratica"),
        AgendaEventType.INTERROGAZIONE to listOf("interrogazione", "interroga", "orale"),
        AgendaEventType.PARZIALE to listOf("parziale", "esonero"),
        AgendaEventType.ESAME to listOf("esame", "appello"),
        AgendaEventType.VERIFICA to listOf("verifica", "compito in classe", "test", "tema"),
        AgendaEventType.STUDIO to listOf("studiare", "studio", "ripassare", "ripasso"),
        AgendaEventType.COMPITO to listOf("compiti", "compito", "esercizi", "consegna", "consegnare")
    )
    private val fillers = Regex("\\b(?:di|del|della|dello|dell|per|il|la|lo|alle|ore|entro|prossimo|prossima|in)\\b", RegexOption.IGNORE_CASE)
    private val inDays = Regex("\\b(?:tra|fra)\\s+(\\d{1,2}|una?|due|tre)\\s+(giorn[oi]|settiman[ae])\\b", RegexOption.IGNORE_CASE)
    private val numericDate = Regex("(?<!\\d)(\\d{1,2})\\s*[/-]\\s*(\\d{1,2})(?:\\s*[/-]\\s*(\\d{4}|\\d{2}))?(?!\\d)")
    private val months = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")
    private val wordDate = Regex(
        "(?<!\\d)(\\d{1,2})\\s+(gen(?:naio)?|feb(?:braio)?|mar(?:zo)?|apr(?:ile)?|mag(?:gio)?|giu(?:gno)?|lug(?:lio)?|ago(?:sto)?|set(?:tembre)?|ott(?:obre)?|nov(?:embre)?|dic(?:embre)?)\\b",
        RegexOption.IGNORE_CASE
    )
    private val clock = Regex("(?:\\balle\\s+(?:ore\\s+)?|\\bore\\s+)([01]?\\d|2[0-3])(?:[:.]([0-5]\\d))?(?!\\d)|(?<!\\d)([01]?\\d|2[0-3])[:.]([0-5]\\d)(?!\\d)", RegexOption.IGNORE_CASE)

    fun parse(input: String, subjects: List<SubjectEntity>, today: LocalDate): QuickEvent? {
        var rest = " ${input.trim()} "
        if (rest.isBlank()) return null
        fun consume(match: MatchResult) { rest = rest.replaceRange(match.range, " ") }

        var type: AgendaEventType? = null
        outer@ for ((candidate, words) in types) {
            for (word in words) {
                val found = Regex("(?<![\\p{L}])${Regex.escape(word)}(?![\\p{L}])", RegexOption.IGNORE_CASE).find(rest) ?: continue
                type = candidate
                consume(found)
                break@outer
            }
        }

        var date: LocalDate? = null
        inDays.find(rest)?.let { m ->
            val amount = when (val n = m.groupValues[1].lowercase()) {
                "un", "una" -> 1L
                "due" -> 2L
                "tre" -> 3L
                else -> n.toLong()
            }
            date = if (m.groupValues[2].startsWith("sett", true)) today.plusWeeks(amount) else today.plusDays(amount)
            consume(m)
        }
        if (date == null) numericDate.find(rest)?.let { m ->
            val year = m.groupValues[3].toIntOrNull()?.let { if (it < 100) 2000 + it else it }
            upcoming(m.groupValues[1].toInt(), m.groupValues[2].toInt(), year, today)?.let { date = it; consume(m) }
        }
        if (date == null) wordDate.find(rest)?.let { m ->
            val month = months.indexOf(m.groupValues[2].lowercase().take(3)) + 1
            upcoming(m.groupValues[1].toInt(), month, null, today)?.let { date = it; consume(m) }
        }
        if (date == null) {
            for ((word, days) in listOf("dopodomani" to 2L, "domani" to 1L, "oggi" to 0L)) {
                val m = Regex("\\b$word\\b", RegexOption.IGNORE_CASE).find(rest) ?: continue
                date = today.plusDays(days)
                consume(m)
                break
            }
        }
        if (date == null) {
            Regex("[\\p{L}]+").findAll(rest).firstNotNullOfOrNull { w -> TimetableTextParser.parseDay(w.value)?.let { it to w } }
                ?.let { (day, m) ->
                    // "venerdì" said on a Friday means next week's.
                    date = today.with(TemporalAdjusters.next(DayOfWeek.of(day)))
                    consume(m)
                }
        }

        var minute: Int? = null
        clock.find(rest)?.let { m ->
            val hour = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toInt()
            minute = hour * 60 + (m.groupValues[2].ifEmpty { m.groupValues[4] }.toIntOrNull() ?: 0)
            consume(m)
        }

        val words = Regex("[\\p{L}\\d.]+").findAll(rest).toList()
        var subject: SubjectEntity? = null
        search@ for (size in 3 downTo 1) {
            for (i in 0..words.size - size) {
                val span = words[i].range.first..words[i + size - 1].range.last
                val phrase = rest.substring(span)
                if (phrase.length < 3) continue
                subject = SubjectMatcher.match(phrase, subjects) ?: continue
                rest = rest.replaceRange(span, " ")
                break@search
            }
        }

        val finalType = type ?: AgendaEventType.COMPITO
        val topic = rest.replace(Regex("\\s+"), " ").trim()
            .let { if (subject != null || type != null) trimFillers(it) else it }
            .trim(' ', ',', '.', ':', '-')
        if (type == null && subject == null && topic.isEmpty()) return null
        val base = when {
            type == null && subject == null -> ""
            subject == null -> finalType.labelIt
            else -> "${finalType.labelIt} di ${subject.name}"
        }
        val title = listOf(base, topic).filter { it.isNotBlank() }.joinToString(": ").replaceFirstChar { it.uppercase() }
        return QuickEvent(finalType, subject, date ?: today.plusDays(1), date != null, minute, title)
    }

    private fun trimFillers(text: String): String {
        var words = text.split(' ')
        while (words.isNotEmpty() && fillers.matches(words.first())) words = words.drop(1)
        while (words.isNotEmpty() && fillers.matches(words.last())) words = words.dropLast(1)
        return words.joinToString(" ")
    }

    private fun upcoming(day: Int, month: Int, year: Int?, today: LocalDate): LocalDate? {
        val date = runCatching { LocalDate.of(year ?: today.year, month, day) }.getOrNull() ?: return null
        return if (year == null && date.isBefore(today)) date.plusYears(1) else date
    }
}
