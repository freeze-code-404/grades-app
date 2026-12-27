package com.valutami.app.domain.timetable

import kotlin.math.abs

/** A word recognised in a photo, with its position in pixels. */
data class OcrWord(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = bottom - top
    fun transposed() = OcrWord(text, top, left, bottom, right)
}

/** Rebuilds the table in a photographed timetable from where each word sits on the page. */
object TimetableOcrLayout {
    fun parse(words: List<OcrWord>): List<ImportedLesson> {
        if (words.isEmpty()) return emptyList()
        parseGrid(words, transposed = false)?.let { return TimetableTextParser.mergeConsecutive(it) }
        // Some schools print days down the side and hours along the top.
        parseGrid(words.map { it.transposed() }, transposed = true)?.let { return TimetableTextParser.mergeConsecutive(it) }
        return TimetableTextParser.parse(asText(words))
    }

    fun asText(words: List<OcrWord>): String = groupLines(words).joinToString("\n") { line ->
        line.sortedBy { it.left }.joinToString(" ") { it.text }
    }

    private fun groupLines(words: List<OcrWord>): List<List<OcrWord>> {
        val lines = mutableListOf<MutableList<OcrWord>>()
        for (word in words.sortedBy { it.centerY }) {
            val line = lines.lastOrNull()
            val near = line != null && abs(line.map { it.centerY }.average() - word.centerY) < maxOf(word.height, line.last().height) * 0.6
            if (near) line!!.add(word) else lines.add(mutableListOf(word))
        }
        return lines
    }

    private data class Row(val center: Int, val start: Int, val end: Int, val guessed: Boolean)

    private fun parseGrid(words: List<OcrWord>, transposed: Boolean): List<ImportedLesson>? {
        val dayWords = words.mapNotNull { w -> TimetableTextParser.parseDay(w.text)?.let { it to w } }
        // The header is the horizontal band that holds the most distinct days.
        val header = dayWords.map { (_, anchor) ->
            dayWords.filter { (_, w) -> abs(w.centerY - anchor.centerY) <= anchor.bandTolerance(transposed) }.distinctBy { it.first }
        }.maxByOrNull { it.size }?.sortedBy { it.second.centerX } ?: return null
        if (header.size < 3) return null

        val gaps = header.zipWithNext { a, b -> b.second.centerX - a.second.centerX }.filter { it > 0 }.sorted()
        if (gaps.isEmpty()) return null
        val columnWidth = gaps[gaps.size / 2]
        val firstLeft = header.first().second.centerX - columnWidth / 2
        val headerBottom = header.maxOf { it.second.bottom }
        val headerWords = header.map { it.second }.toSet()
        val below = words.filter { it !in headerWords && it.centerY > headerBottom }

        val labels = below.filter { it.centerX < firstLeft }
        val body = below.filter { it.centerX >= firstLeft && it.centerX <= header.last().second.centerX + columnWidth * 0.75 }
        if (body.isEmpty()) return null
        val rows = rowsFromLabels(labels, transposed).ifEmpty { rowsFromBody(body, transposed) }
        if (rows.isEmpty()) return null

        val cells = body.groupBy { word ->
            val column = header.minBy { abs(it.second.centerX - word.centerX) }.first
            val row = rows.minBy { abs(it.center - word.centerY) }
            column to row
        }
        return cells.mapNotNull { (key, cellWords) ->
            val (day, row) = key
            val ordered = if (transposed) {
                groupLines(cellWords.map { it.transposed() }).flatMap { l -> l.sortedBy { it.left } }
            } else {
                groupLines(cellWords).flatMap { l -> l.sortedBy { it.left } }
            }
            val (subject, room) = TimetableTextParser.splitSubjectAndRoom(ordered.joinToString(" ") { it.text })
            if (subject.count(Char::isLetter) < 2) return@mapNotNull null
            ImportedLesson(day, row.start, row.end, subject, room, row.guessed)
        }
    }

    private fun OcrWord.bandTolerance(transposed: Boolean): Int = if (transposed) maxOf(height, 1) else (height * 0.8).toInt().coerceAtLeast(1)

    private fun rowsFromLabels(labels: List<OcrWord>, transposed: Boolean): List<Row> {
        if (labels.isEmpty()) return emptyList()
        val lines = if (transposed) clusterRows(labels) else groupLines(labels)
        val ranged = lines.mapNotNull { line ->
            val text = line.sortedBy { if (transposed) it.top else it.left }.joinToString(" ") { it.text }
            TimetableTextParser.parseRange(text)?.let { Row(line.map { w -> w.centerY }.average().toInt(), it.first, it.second, false) }
        }
        if (ranged.size >= 2) return ranged

        // Start and end printed on separate lines, or start times only.
        val times = labels.flatMap { w -> TimetableTextParser.parseTimes(w.text).map { it to w.centerY } }.sortedBy { it.second }
        if (times.size < 2) return emptyList()
        val paired = times.size % 2 == 0 && times.chunked(2).let { pairs ->
            pairs.all { it[1].first > it[0].first } && pairs.zipWithNext().all { (a, b) -> b[0].first >= a[1].first } &&
                pairs.zipWithNext().any { (a, b) -> b[0].first == a[1].first }
        }
        if (paired) return times.chunked(2).map { (s, e) -> Row((s.second + e.second) / 2, s.first, e.first, false) }
        val starts = times.distinctBy { it.first }.sortedBy { it.first }
        return starts.mapIndexed { i, (start, y) ->
            val end = starts.getOrNull(i + 1)?.first?.takeIf { it - start <= 120 } ?: (start + 60)
            Row(y, start, end, false)
        }
    }

    private fun rowsFromBody(body: List<OcrWord>, transposed: Boolean): List<Row> =
        (if (transposed) clusterRows(body) else groupLines(body)).mapIndexed { i, line ->
            val start = TimetableTextParser.DEFAULT_FIRST_LESSON + i * 60
            Row(line.map { it.centerY }.average().toInt(), start, start + 60, true)
        }

    private fun clusterRows(words: List<OcrWord>): List<List<OcrWord>> {
        val rows = mutableListOf<MutableList<OcrWord>>()
        for (word in words.sortedBy { it.top }) {
            val row = rows.lastOrNull()
            if (row != null && word.top <= row.maxOf { it.bottom }) row.add(word) else rows.add(mutableListOf(word))
        }
        return rows
    }
}
