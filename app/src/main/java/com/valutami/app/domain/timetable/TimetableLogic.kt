package com.valutami.app.domain.timetable

import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class LiveLessons(
    val current: TimetableSlotEntity?,
    val next: TimetableSlotEntity?,
    /** Day of [next]; may be later than today when lessons are over. */
    val nextDate: LocalDate?,
    val minutesLeftInCurrent: Int = 0,
    val currentProgress: Float = 0f,
    val minutesToNext: Int = 0
)

/** Where a lesson is drawn when it overlaps others: [column] of [columns]. */
data class SlotLane(val slot: TimetableSlotEntity, val column: Int, val columns: Int)

object TimetableLogic {
    fun isWeekA(date: LocalDate, referenceMondayEpochDay: Long): Boolean {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val reference = LocalDate.ofEpochDay(referenceMondayEpochDay)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return Math.floorMod(ChronoUnit.WEEKS.between(reference, monday), 2L) == 0L
    }

    fun lessonsOn(
        date: LocalDate,
        slots: List<TimetableSlotEntity>,
        referenceMondayEpochDay: Long
    ): List<TimetableSlotEntity> {
        val weekA = isWeekA(date, referenceMondayEpochDay)
        return slots.filter {
            !it.isDeleted && it.dayOfWeek == date.dayOfWeek.value && when (it.weekPattern) {
                WeekPattern.EVERY_WEEK -> true
                WeekPattern.WEEK_A -> weekA
                WeekPattern.WEEK_B -> !weekA
            }
        }.sortedWith(compareBy({ it.startMinuteOfDay }, { it.endMinuteOfDay }))
    }

    fun live(
        now: LocalDateTime,
        slots: List<TimetableSlotEntity>,
        referenceMondayEpochDay: Long
    ): LiveLessons {
        val today = now.toLocalDate()
        val minute = now.hour * 60 + now.minute
        val todays = lessonsOn(today, slots, referenceMondayEpochDay)
        val current = todays.firstOrNull { minute >= it.startMinuteOfDay && minute < it.endMinuteOfDay }
        var next = todays.firstOrNull { it.startMinuteOfDay > minute }
        // Back-to-back lessons: the next one starts exactly when this one ends.
        if (next == null && current != null) next = todays.firstOrNull { it.startMinuteOfDay >= current.endMinuteOfDay }
        var nextDate = next?.let { today }
        if (next == null) {
            for (ahead in 1L..14L) {
                val day = today.plusDays(ahead)
                val first = lessonsOn(day, slots, referenceMondayEpochDay).firstOrNull() ?: continue
                next = first
                nextDate = day
                break
            }
        }
        val length = current?.let { (it.endMinuteOfDay - it.startMinuteOfDay).coerceAtLeast(1) } ?: 1
        return LiveLessons(
            current = current,
            next = next,
            nextDate = nextDate,
            minutesLeftInCurrent = current?.let { it.endMinuteOfDay - minute } ?: 0,
            currentProgress = current?.let { (minute - it.startMinuteOfDay).toFloat() / length } ?: 0f,
            minutesToNext = if (next != null && nextDate != null) {
                (ChronoUnit.DAYS.between(today, nextDate) * 1440).toInt() + next.startMinuteOfDay - minute
            } else {
                0
            }
        )
    }

    /** From shortly before the first lesson to shortly after the last. Without a timetable: Mon-Sat, 7 to 17. */
    fun isSchoolTime(now: LocalDateTime, slots: List<TimetableSlotEntity>, referenceMondayEpochDay: Long): Boolean {
        val minute = now.hour * 60 + now.minute
        if (slots.isEmpty()) return now.dayOfWeek != DayOfWeek.SUNDAY && minute in 7 * 60 until 17 * 60
        val lessons = lessonsOn(now.toLocalDate(), slots, referenceMondayEpochDay)
        if (lessons.isEmpty()) return false
        return minute in lessons.first().startMinuteOfDay - 45..lessons.maxOf { it.endMinuteOfDay } + 15
    }

    /** Minutes until a lesson next starts or ends today, or until midnight. Used to refresh widgets. */
    fun minutesToNextChange(
        now: LocalDateTime,
        slots: List<TimetableSlotEntity>,
        referenceMondayEpochDay: Long
    ): Int {
        val minute = now.hour * 60 + now.minute
        val edges = lessonsOn(now.toLocalDate(), slots, referenceMondayEpochDay)
            .flatMap { listOf(it.startMinuteOfDay, it.endMinuteOfDay) }
        return ((edges.filter { it > minute }.minOrNull() ?: 1440) - minute).coerceAtLeast(1)
    }

    /** Side-by-side placement for overlapping lessons (typically week A and week B at the same hour). */
    fun layoutDay(slots: List<TimetableSlotEntity>): List<SlotLane> {
        val sorted = slots.sortedWith(compareBy({ it.startMinuteOfDay }, { it.weekPattern.ordinal }, { it.id }))
        val result = mutableListOf<SlotLane>()
        var cluster = mutableListOf<Pair<TimetableSlotEntity, Int>>()
        var clusterEnd = Int.MIN_VALUE
        fun flush() {
            val columns = (cluster.maxOfOrNull { it.second } ?: 0) + 1
            cluster.forEach { (slot, column) -> result += SlotLane(slot, column, columns) }
            cluster = mutableListOf()
        }
        for (slot in sorted) {
            if (slot.startMinuteOfDay >= clusterEnd && cluster.isNotEmpty()) flush()
            val busy = cluster.filter { it.first.endMinuteOfDay > slot.startMinuteOfDay }.map { it.second }.toSet()
            val column = generateSequence(0) { it + 1 }.first { it !in busy }
            cluster += slot to column
            clusterEnd = if (cluster.size == 1) slot.endMinuteOfDay else maxOf(clusterEnd, slot.endMinuteOfDay)
        }
        if (cluster.isNotEmpty()) flush()
        return result
    }

    fun overlaps(a: TimetableSlotEntity, b: TimetableSlotEntity): Boolean {
        if (a.id == b.id || a.dayOfWeek != b.dayOfWeek) return false
        val differentWeeks = a.weekPattern != b.weekPattern &&
            a.weekPattern != WeekPattern.EVERY_WEEK && b.weekPattern != WeekPattern.EVERY_WEEK
        return !differentWeeks && a.startMinuteOfDay < b.endMinuteOfDay && b.startMinuteOfDay < a.endMinuteOfDay
    }
}
