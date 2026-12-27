package com.valutami.app.domain.planner

import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.domain.timetable.TimetableLogic
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

enum class Readiness(val labelIt: String, val learnMinutes: Int, val practiceMinutes: Int) {
    FROM_ZERO("Da zero", 40, 25),
    HALFWAY("A metà", 25, 20),
    ALMOST_THERE("Quasi alla fine", 15, 20)
}

enum class StudyPhase(val labelIt: String, val reasonIt: String, val energyLevel: Int) {
    LEARN("Studio", "Un argomento alla volta, senza fretta", 1),
    PRACTICE("Pratica", "Provare da soli fissa quello che hai studiato", 2),
    REVIEW("Ripasso", "Rivederlo dopo qualche giorno lo fa restare in memoria", 1),
    REHEARSAL("Prova generale", "Scopri adesso cosa non sai, non durante la prova", 2),
    EVE("Vigilia", "Poco e leggero: arrivi con la testa riposata", 0)
}

data class StudyPlanStep(
    val dateEpochDay: Long,
    /** Null when no free moment was found that day. */
    val startMinuteOfDay: Int?,
    val durationMinutes: Int,
    val title: String,
    val phase: StudyPhase
)

data class StudyPlanRequest(
    val examTitle: String,
    val examDate: LocalDate,
    val topics: List<String> = emptyList(),
    val isOral: Boolean = false,
    val readiness: Readiness = Readiness.HALFWAY,
    val maxMinutesPerDay: Int = 60,
    val restDays: Set<DayOfWeek> = emptySet(),
    val preferredStartMinute: Int = StudyCalendar.DEFAULT_START
)

/** [notes] tell the student, in plain words, what the planner had to give up. */
data class StudyPlan(val steps: List<StudyPlanStep>, val notes: List<String> = emptyList())

/**
 * Something to be moved to the first good moment between [firstDay] and [lastDay]. Items of the same
 * [sequence] keep their order: nobody practises a topic before studying it.
 */
data class SpreadItem(
    val id: String,
    val minutes: Int,
    val lastDay: LocalDate? = null,
    val firstDay: LocalDate? = null,
    val sequence: String? = null
)

data class SpreadPlacement(val id: String, val day: LocalDate, val startMinuteOfDay: Int?)

/** What the student already has to do: lessons, timed events, to-dos and other study sessions. */
class StudyCalendar(
    private val now: LocalDateTime,
    private val lessons: List<TimetableSlotEntity> = emptyList(),
    private val weekAReferenceMondayEpochDay: Long = 0L,
    events: List<AgendaEventEntity> = emptyList(),
    todos: List<StudentTodoEntity> = emptyList()
) {
    private val events = events.filter { !it.isDeleted && !it.isCompleted }.groupBy { it.dateEpochDay }
    private val todos = todos.filter { !it.isDeleted && !it.isCompleted && !it.isBrainDump && it.dueDateEpochDay != null }
        .groupBy { it.dueDateEpochDay!! }

    val today: LocalDate get() = now.toLocalDate()

    fun studyMinutesAlreadyPlanned(day: LocalDate): Int =
        events[day.toEpochDay()].orEmpty().filter { it.type == AgendaEventType.STUDIO }.sumOf { it.estimatedMinutes }

    fun hasTestOn(day: LocalDate, exceptEventId: String? = null): Boolean =
        events[day.toEpochDay()].orEmpty().any { it.type.isGradable && it.id != exceptEventId }

    /**
     * First free moment of the day that lasts [minutes], or null. On school days it starts
     * [REST_AFTER_SCHOOL] minutes after the last lesson; if the afternoon is full, a day without
     * lessons offers its morning too.
     */
    fun findSlot(day: LocalDate, minutes: Int, preferredStart: Int, placed: List<StudyPlanStep> = emptyList()): Int? {
        val dayLessons = TimetableLogic.lessonsOn(day, lessons, weekAReferenceMondayEpochDay)
        val afterSchool = dayLessons.maxOfOrNull { it.endMinuteOfDay + REST_AFTER_SCHOOL } ?: 0
        val afterNow = if (day == today) roundUp(now.hour * 60 + now.minute + 10) else 0
        val busy = buildList {
            dayLessons.forEach { add(it.startMinuteOfDay to it.endMinuteOfDay) }
            events[day.toEpochDay()].orEmpty().forEach { e ->
                e.startMinuteOfDay?.let { add(it to (e.endMinuteOfDay?.takeIf { end -> end > it } ?: (it + 60))) }
            }
            todos[day.toEpochDay()].orEmpty().forEach { t -> t.scheduledStartMinute?.let { add(it to it + t.estimatedMinutes) } }
            placed.filter { it.dateEpochDay == day.toEpochDay() }.forEach { s -> s.startMinuteOfDay?.let { add(it to it + s.durationMinutes) } }
        }.sortedBy { it.first }

        fun firstFree(from: Int, until: Int): Int? {
            var start = roundUp(from)
            for ((busyStart, busyEnd) in busy) {
                if (start + minutes + BREAK <= busyStart) break
                if (busyEnd + BREAK > start) start = roundUp(busyEnd + BREAK)
            }
            return start.takeIf { it + minutes <= until }
        }
        return firstFree(maxOf(preferredStart, afterSchool, afterNow), DAY_END)
            ?: if (dayLessons.isEmpty()) firstFree(maxOf(MORNING_START, afterNow), DAY_END) else null
    }

    private fun roundUp(minute: Int): Int = (minute + 4) / 5 * 5

    companion object {
        const val DEFAULT_START = 15 * 60
        const val DAY_END = 21 * 60 + 30
        private const val MORNING_START = 9 * 60 + 30
        private const val REST_AFTER_SCHOOL = 60
        private const val BREAK = 10
    }
}

/**
 * Builds a study plan on the phone, with no AI and no network. The method is the classic one:
 * new topics first and spread out, practice from the day after, a short review days later, a full
 * rehearsal two days before and a light eve.
 */
object StudyPlanGenerator {
    private const val MAX_DAYS = 21
    private const val MIN_SESSION = 10
    private const val REVIEW_MINUTES = 10

    fun generate(request: StudyPlanRequest, calendar: StudyCalendar, examEventId: String? = null): StudyPlan {
        val exam = request.examTitle.trim().ifBlank { "Verifica" }
        val daysLeft = (request.examDate.toEpochDay() - calendar.today.toEpochDay()).toInt()
        if (daysLeft <= 0) return StudyPlan(emptyList(), listOf("La prova è oggi: è il momento di riposare, non di studiare cose nuove."))

        val notes = mutableListOf<String>()
        val cap = request.maxMinutesPerDay.coerceIn(15, 180)
        val calendarDays = (maxOf(0, daysLeft - MAX_DAYS) until daysLeft).map { calendar.today.plusDays(it.toLong()) }
        val wanted = calendarDays.filter { it.dayOfWeek !in request.restDays }
        if (wanted.isEmpty()) notes += "Prima della prova ci sono solo giorni liberi dallo studio: ho usato quelli."

        val room = LinkedHashMap<LocalDate, Int>()
        var lightened = false
        var alreadyFull = false
        for (day in wanted.ifEmpty { calendarDays }) {
            var minutes = cap - calendar.studyMinutesAlreadyPlanned(day)
            if (calendar.hasTestOn(day.plusDays(1), examEventId) && day.plusDays(1) != request.examDate) {
                minutes = minOf(minutes, cap / 2)
                lightened = true
            }
            when {
                minutes < MIN_SESSION -> alreadyFull = true
                calendar.findSlot(day, MIN_SESSION, request.preferredStartMinute) != null -> room[day] = minutes
            }
        }
        if (lightened) notes += "Il giorno prima delle altre prove ti ho lasciato più leggero."
        if (alreadyFull && room.isNotEmpty()) notes += "Alcuni giorni sono già pieni per altri piani: li ho saltati."
        if (room.isEmpty()) {
            return StudyPlan(
                listOf(StudyPlanStep(calendarDays.last().toEpochDay(), null, minOf(20, cap), "Ripasso leggero: $exam", StudyPhase.EVE)),
                notes + "Le tue giornate sono già piene: ti propongo solo un ripasso breve, quando riesci."
            )
        }

        val days = room.keys.toList()
        val steps = mutableListOf<StudyPlanStep>()
        fun place(day: LocalDate, minutes: Int, title: String, phase: StudyPhase): Boolean {
            val length = minOf(minutes, room.getValue(day))
            // Half a session squeezed into the last minutes helps nobody.
            if (length < maxOf(MIN_SESSION, minutes * 6 / 10)) return false
            val start = calendar.findSlot(day, length, request.preferredStartMinute, steps) ?: return false
            steps += StudyPlanStep(day.toEpochDay(), start, length, title, phase)
            room[day] = room.getValue(day) - length
            return true
        }

        if (days.size == 1) {
            // One day only: what helps most is testing yourself, then stopping.
            place(days[0], (cap * 2 / 3).coerceAtLeast(MIN_SESSION), "Concetti chiave: $exam", StudyPhase.LEARN)
            place(days[0], (cap / 3).coerceAtLeast(MIN_SESSION), if (request.isOral) "Ripeti ad alta voce: $exam" else "Esercizi chiave: $exam", StudyPhase.PRACTICE)
            return StudyPlan(steps, notes + "C'è un solo giorno utile: punta sulle cose più importanti.")
        }

        val eve = days.last()
        val rehearsal = if (days.size >= 4) days[days.size - 2] else null
        val body = days.filter { it != eve && it != rehearsal }

        val given = request.topics.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val topics = given.ifEmpty { genericParts(exam, (body.size + 1) / 2) }

        val bodyRoom = body.sumOf { room.getValue(it) }
        val needed = topics.size * (request.readiness.learnMinutes + request.readiness.practiceMinutes)
        val scale = minOf(1.0, bodyRoom.toDouble() / needed)
        val learnMinutes = roundTo5(request.readiness.learnMinutes * scale).coerceAtLeast(MIN_SESSION)
        val practiceMinutes = roundTo5(request.readiness.practiceMinutes * scale).coerceAtLeast(MIN_SESSION)
        if (scale < 0.75) notes += "Il tempo è poco per tutti gli argomenti: ho accorciato le sessioni. Se puoi, aggiungi qualche minuto al giorno."

        val toLearn = ArrayDeque(topics)
        val learnedOn = LinkedHashMap<String, LocalDate>()
        val practisedOn = LinkedHashMap<String, LocalDate>()
        val reviewed = mutableSetOf<String>()
        val learningDays = maxOf(1, (body.size * 2 + 2) / 3)
        body.forEachIndexed { index, day ->
            // An even share of new topics each day, so the last ones are not crammed together.
            val daysToLearn = maxOf(1, learningDays - index)
            repeat((toLearn.size + daysToLearn - 1) / daysToLearn) {
                val topic = toLearn.firstOrNull() ?: return@repeat
                if (place(day, learnMinutes, learnTitle(topic, request.readiness), StudyPhase.LEARN)) {
                    learnedOn[toLearn.removeFirst()] = day
                }
            }
            learnedOn.keys.filter { it !in practisedOn && (learnedOn.getValue(it) < day || body.size == 1) }.forEach { topic ->
                if (place(day, practiceMinutes, practiceTitle(topic, request.isOral), StudyPhase.PRACTICE)) practisedOn[topic] = day
            }
            practisedOn.filter { (topic, on) -> topic !in reviewed && !on.plusDays(3).isAfter(day) }.keys.forEach { topic ->
                if (place(day, REVIEW_MINUTES, "Ripasso veloce: $topic", StudyPhase.REVIEW)) reviewed += topic
            }
        }

        if (rehearsal != null) {
            place(rehearsal, minOf(cap, 60), if (request.isOral) "Fatti interrogare: $exam" else "Simula la prova a tempo: $exam", StudyPhase.REHEARSAL)
        }
        val eveMinutes = (cap / 2).coerceIn(MIN_SESSION, 30)
        val missing = toLearn.toList()
        if (missing.isNotEmpty()) {
            notes += "Non sono entrati: ${missing.joinToString(", ")}. Aumenta i minuti al giorno o togli qualche argomento."
        }
        place(eve, minOf(eveMinutes, room.getValue(eve)), "Ripasso leggero: $exam", StudyPhase.EVE)
        return StudyPlan(steps.sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay })), notes)
    }

    /** Moves what was left behind into the next free moments, without filling a single day. */
    fun spread(
        items: List<SpreadItem>,
        calendar: StudyCalendar,
        maxMinutesPerDay: Int = 90,
        preferredStart: Int = StudyCalendar.DEFAULT_START
    ): List<SpreadPlacement> {
        val placed = mutableListOf<StudyPlanStep>()
        val lastOfSequence = mutableMapOf<String, StudyPlanStep>()
        return items.sortedWith(compareBy(nullsLast()) { it.lastDay }).map { item ->
            val minutes = item.minutes.coerceIn(5, 180)
            val previous = item.sequence?.let { lastOfSequence[it] }
            val first = maxOf(calendar.today, item.firstDay ?: calendar.today, previous?.let { LocalDate.ofEpochDay(it.dateEpochDay) } ?: calendar.today)
            val last = maxOf(first, item.lastDay ?: first.plusDays(14))

            fun search(limit: Int): Pair<LocalDate, Int>? =
                generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.firstNotNullOfOrNull { day ->
                    val used = calendar.studyMinutesAlreadyPlanned(day) +
                        placed.filter { it.dateEpochDay == day.toEpochDay() }.sumOf { it.durationMinutes }
                    if (used > 0 && used + minutes > limit) return@firstNotNullOfOrNull null
                    val afterPrevious = previous?.takeIf { it.dateEpochDay == day.toEpochDay() }
                        ?.let { (it.startMinuteOfDay ?: 0) + it.durationMinutes } ?: 0
                    calendar.findSlot(day, minutes, maxOf(preferredStart, afterPrevious), placed)?.takeIf { it >= afterPrevious }?.let { day to it }
                }

            // With little time left before a test, a fuller day beats a lost session.
            val match = search(maxMinutesPerDay) ?: search(Int.MAX_VALUE)
            val day = match?.first ?: first
            val step = StudyPlanStep(day.toEpochDay(), match?.second, minutes, item.id, StudyPhase.LEARN)
            placed += step
            item.sequence?.let { lastOfSequence[it] = step }
            SpreadPlacement(item.id, day, match?.second)
        }
    }

    private fun genericParts(exam: String, wanted: Int): List<String> {
        val names = listOf("prima", "seconda", "terza", "quarta")
        val count = wanted.coerceIn(1, names.size)
        return if (count == 1) listOf(exam) else names.take(count).map { "$exam, $it parte" }
    }

    private fun learnTitle(topic: String, readiness: Readiness) =
        if (readiness == Readiness.ALMOST_THERE) "Rivedi: $topic" else "Studia: $topic"

    private fun practiceTitle(topic: String, isOral: Boolean) = if (isOral) "Ripeti ad alta voce: $topic" else "Esercizi su: $topic"

    private fun roundTo5(minutes: Double): Int = (minutes / 5).toInt() * 5
}

/** Study sessions of a plan share a key in their id, so the plan can be replaced or removed as a whole. */
object StudyPlanIds {
    private const val PREFIX = "piano_"
    fun newId(key: String, suffix: String): String = "$PREFIX${key}_$suffix"
    fun keyOf(eventId: String): String? =
        eventId.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.substringBeforeLast('_', "")?.takeIf { it.isNotEmpty() }
}
