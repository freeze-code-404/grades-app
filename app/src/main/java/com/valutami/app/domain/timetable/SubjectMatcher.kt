package com.valutami.app.domain.timetable

import com.valutami.app.data.local.entities.SubjectEntity
import java.text.Normalizer
import java.util.Locale

/** Matches what a student writes ("mate", "ed. fisica") or OCR reads ("Matemat1ca") to a subject. */
object SubjectMatcher {
    private val aliases = mapOf(
        "mate" to "matematica",
        "ita" to "italiano",
        "lettere" to "italiano",
        "ing" to "inglese",
        "english" to "inglese",
        "geo" to "geografia",
        "info" to "informatica",
        "filo" to "filosofia",
        "lat" to "latino",
        "tecno" to "tecnologia",
        "ed fisica" to "scienze motorie",
        "educazione fisica" to "scienze motorie",
        "ginnastica" to "scienze motorie",
        "motoria" to "scienze motorie",
        "religione" to "irc",
        "arte" to "arte e immagine"
    )

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ITALIAN), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    fun match(text: String, subjects: List<SubjectEntity>): SubjectEntity? {
        val wanted = normalize(text)
        if (wanted.isEmpty()) return null
        subjects.firstOrNull { normalize(it.name) == wanted || normalize(it.shortCode) == wanted }?.let { return it }

        val expanded = aliases[wanted]
        if (expanded != null) {
            subjects.firstOrNull { normalize(it.name).startsWith(expanded) }?.let { return it }
        }
        aliases.entries.firstOrNull { it.value == wanted }?.let { alias ->
            subjects.firstOrNull { normalize(it.name) == alias.key }?.let { return it }
        }
        if (wanted.length >= 3) {
            val prefixed = subjects.filter { normalize(it.name).startsWith(wanted) }
            if (prefixed.size == 1) return prefixed.single()
        }
        if (wanted.length >= 5) {
            val tolerance = if (wanted.length >= 8) 2 else 1
            val best = subjects.map { it to distance(normalize(it.name), wanted) }.minByOrNull { it.second }
            if (best != null && best.second <= tolerance) return best.first
        }
        return null
    }

    internal fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                row[j] = minOf(row[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
            }
            previous = row
        }
        return previous[b.length]
    }
}
