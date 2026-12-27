package com.valutami.app.domain.timetable

/** Gives each new subject the colour that is easiest to tell apart from those already in use. */
object SubjectColors {
    private val palette = listOf(
        "#3949AB", "#E53935", "#00897B", "#F57C00", "#8E24AA", "#0288D1", "#D81B60", "#43A047",
        "#6D4C41", "#C0A000", "#546E7A", "#00ACC1", "#7CB342", "#5E35B1", "#FF7043", "#EC407A"
    )

    fun next(used: Collection<String>): String {
        val taken = used.mapNotNull(::rgb)
        if (taken.isEmpty()) return palette.first()
        return palette.maxBy { candidate -> taken.minOf { distance(rgb(candidate)!!, it) } }
    }

    private fun rgb(hex: String): Triple<Int, Int, Int>? {
        val value = hex.removePrefix("#").takeLast(6).toIntOrNull(16) ?: return null
        return Triple(value shr 16 and 0xFF, value shr 8 and 0xFF, value and 0xFF)
    }

    private fun distance(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Int {
        val (r, g, bl) = Triple(a.first - b.first, a.second - b.second, a.third - b.third)
        return 2 * r * r + 4 * g * g + 3 * bl * bl // the eye is most sensitive to green
    }
}
