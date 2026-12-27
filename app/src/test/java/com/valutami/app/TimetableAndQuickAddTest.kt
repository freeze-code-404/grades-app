package com.valutami.app

import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.domain.agenda.QuickEventParser
import com.valutami.app.domain.timetable.ImportedLesson
import com.valutami.app.domain.timetable.OcrWord
import com.valutami.app.domain.timetable.SubjectMatcher
import com.valutami.app.domain.timetable.TimetableLogic
import com.valutami.app.domain.timetable.TimetableOcrLayout
import com.valutami.app.domain.timetable.TimetableTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TimetableAndQuickAddTest {
    private val monday = LocalDate.of(2026, 9, 14)
    private val subjects = listOf("Matematica" to "MAT", "Italiano" to "ITA", "Scienze motorie" to "MOT", "Storia" to "STO", "Inglese" to "ING", "Scienze" to "SCI")
        .map { (name, code) -> SubjectEntity(id = code, careerId = "c", name = name, shortCode = code, colorHex = "#3344A8") }

    private fun slot(id: String, day: Int, start: Int, end: Int, week: WeekPattern = WeekPattern.EVERY_WEEK) =
        TimetableSlotEntity(id = id, careerId = "c", subjectId = "MAT", dayOfWeek = day, startMinuteOfDay = start, endMinuteOfDay = end, weekPattern = week)

    @Test
    fun weekAlternatesOnMondaysAlsoBeforeTheReference() {
        val ref = monday.toEpochDay()
        assertTrue(TimetableLogic.isWeekA(monday, ref))
        assertTrue(TimetableLogic.isWeekA(monday.plusDays(6), ref))
        assertFalse(TimetableLogic.isWeekA(monday.plusDays(7), ref))
        assertFalse(TimetableLogic.isWeekA(monday.minusDays(1), ref))
        assertTrue(TimetableLogic.isWeekA(monday.minusDays(8), ref))
    }

    @Test
    fun liveLessonsFollowQuarterPastHoursAndSkipToNextSchoolDay() {
        val slots = listOf(slot("a", 1, 495, 555), slot("b", 1, 555, 615), slot("c", 3, 500, 560))
        val ref = monday.toEpochDay()
        val during = TimetableLogic.live(LocalDateTime.of(monday, java.time.LocalTime.of(9, 0)), slots, ref)
        assertEquals("a", during.current?.id)
        assertEquals("b", during.next?.id)
        assertEquals(15, during.minutesLeftInCurrent)
        assertEquals(0.75f, during.currentProgress, 0.001f)
        // At the exact bell the new lesson is on.
        assertEquals("b", TimetableLogic.live(LocalDateTime.of(monday, java.time.LocalTime.of(9, 15)), slots, ref).current?.id)
        val after = TimetableLogic.live(LocalDateTime.of(monday, java.time.LocalTime.of(15, 0)), slots, ref)
        assertNull(after.current)
        assertEquals("c", after.next?.id)
        assertEquals(monday.plusDays(2), after.nextDate)
        assertNull(TimetableLogic.live(LocalDateTime.of(monday, java.time.LocalTime.NOON), emptyList(), ref).next)
    }

    @Test
    fun schoolTimeFollowsTheTimetable() {
        val ref = monday.toEpochDay()
        val slots = listOf(slot("a", 1, 495, 555), slot("b", 1, 555, 780))
        fun at(day: LocalDate, h: Int, m: Int = 0, s: List<TimetableSlotEntity> = slots) =
            TimetableLogic.isSchoolTime(LocalDateTime.of(day, java.time.LocalTime.of(h, m)), s, ref)
        assertTrue(at(monday, 7, 45))
        assertTrue(at(monday, 13, 10))
        assertFalse(at(monday, 13, 30))
        assertFalse(at(monday.plusDays(1), 10))
        assertTrue(at(monday.plusDays(1), 10, s = emptyList()))
        assertFalse(at(monday.plusDays(6), 10, s = emptyList()))
    }

    @Test
    fun overlappingWeeksAreDrawnSideBySideAndConsecutiveLessonsAreNot() {
        val lanes = TimetableLogic.layoutDay(
            listOf(slot("a", 1, 480, 540), slot("b", 1, 540, 600, WeekPattern.WEEK_A), slot("c", 1, 540, 600, WeekPattern.WEEK_B))
        ).associateBy { it.slot.id }
        assertEquals(1, lanes.getValue("a").columns)
        assertEquals(2, lanes.getValue("b").columns)
        assertEquals(setOf(0, 1), setOf(lanes.getValue("b").column, lanes.getValue("c").column))
        assertFalse(TimetableLogic.overlaps(lanes.getValue("b").slot, lanes.getValue("c").slot))
        assertTrue(TimetableLogic.overlaps(slot("x", 1, 500, 560), slot("y", 1, 540, 600)))
    }

    @Test
    fun parsesDayByDayListWithRoomsAndMergesDoubleHours() {
        val result = TimetableTextParser.parse(
            """
            Lunedì
            8:15-9:15 Matematica aula 12
            9.15 – 10.15 Matematica aula 12
            10:15-10:30 Intervallo
            10:30-11:30 Storia (Lab 2)
            Martedì: Italiano, Inglese
            """.trimIndent()
        )
        assertEquals(ImportedLesson(1, 495, 615, "Matematica", "aula 12"), result[0])
        assertEquals(ImportedLesson(1, 630, 690, "Storia", "Lab 2"), result[1])
        assertEquals(ImportedLesson(2, 480, 540, "Italiano", "", timeGuessed = true), result[2])
        assertEquals(ImportedLesson(2, 540, 600, "Inglese", "", timeGuessed = true), result[3])
        assertEquals(4, result.size)
    }

    @Test
    fun parsesPastedTableWithEmptyCellsAndMissingHeaderCorner() {
        val withCorner = "Ora\tLun\tMar\tMer\n8:00-9:00\tItaliano\t\tStoria\n9:00-10:00\tInglese\tMatematica\t-"
        val withoutCorner = "Lun\tMar\tMer\n8:00-9:00\tItaliano\t\tStoria\n9:00-10:00\tInglese\tMatematica\t-"
        val expected = listOf(
            ImportedLesson(1, 480, 540, "Italiano"),
            ImportedLesson(1, 540, 600, "Inglese"),
            ImportedLesson(2, 540, 600, "Matematica"),
            ImportedLesson(3, 480, 540, "Storia")
        )
        assertEquals(expected, TimetableTextParser.parse(withCorner))
        assertEquals(expected, TimetableTextParser.parse(withoutCorner))
    }

    @Test
    fun ordinalHoursAndGarbageAreHandled() {
        val result = TimetableTextParser.parse("Ven\n1ª ora Italiano\n3) Storia")
        assertEquals(listOf(480 to "Italiano", 600 to "Storia"), result.map { it.startMinute to it.subjectText })
        assertTrue(result.all { it.timeGuessed })
        assertEquals(emptyList<ImportedLesson>(), TimetableTextParser.parse("ciao come stai\n123"))
        assertEquals(emptyList<ImportedLesson>(), TimetableTextParser.parse(""))
    }

    private fun word(text: String, cx: Int, cy: Int, w: Int = 90, h: Int = 24) = OcrWord(text, cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)

    @Test
    fun rebuildsPhotographedGridFromWordPositions() {
        val header = listOf("LUN", "MAR", "MER").mapIndexed { i, d -> word(d, 300 + i * 200, 50 + i * 4) }
        val words = header + listOf(
            word("8:15-9:15", 80, 150), word("9:15-10:15", 80, 250),
            word("Italiano", 305, 152), word("Matematica", 495, 148), word("Scienze", 690, 140), word("motorie", 690, 168),
            word("Storia", 300, 250), word("Matematica", 500, 252)
        )
        val expected = listOf(
            ImportedLesson(1, 495, 555, "Italiano"),
            ImportedLesson(1, 555, 615, "Storia"),
            ImportedLesson(2, 495, 615, "Matematica"),
            ImportedLesson(3, 495, 555, "Scienze motorie")
        )
        assertEquals(expected, TimetableOcrLayout.parse(words))
    }

    @Test
    fun photographedGridWithoutTimesIsFlaggedForReview() {
        val words = listOf("Lunedì", "Martedì", "Mercoledì").mapIndexed { i, d -> word(d, 300 + i * 200, 50) } +
            listOf(word("Italiano", 300, 150), word("Storia", 500, 250))
        val result = TimetableOcrLayout.parse(words)
        assertEquals(listOf(480, 540), result.map { it.startMinute })
        assertTrue(result.all { it.timeGuessed })
    }

    @Test
    fun matchesSubjectsWrittenLikeAStudentOrMisreadByOcr() {
        assertEquals("MAT", SubjectMatcher.match("mate", subjects)?.id)
        assertEquals("MAT", SubjectMatcher.match("Matemat1ca", subjects)?.id)
        assertEquals("MOT", SubjectMatcher.match("Ed. Fisica", subjects)?.id)
        assertEquals("SCI", SubjectMatcher.match("scienze", subjects)?.id)
        assertNull(SubjectMatcher.match("Latino", subjects))
        assertNull(SubjectMatcher.match("", subjects))
    }

    @Test
    fun quickAddUnderstandsTypeSubjectDateAndTime() {
        val today = LocalDate.of(2026, 9, 16) // Wednesday
        fun q(text: String) = QuickEventParser.parse(text, subjects, today)!!

        val test = q("verifica mate venerdì alle 8:15 limiti")
        assertEquals(AgendaEventType.VERIFICA, test.type)
        assertEquals("MAT", test.subject?.id)
        assertEquals(LocalDate.of(2026, 9, 18), test.date)
        assertEquals(495, test.startMinute)
        assertEquals("Verifica di Matematica: limiti", test.title)

        val homework = q("compiti di inglese per domani pag 34")
        assertEquals(AgendaEventType.COMPITO, homework.type)
        assertEquals(today.plusDays(1), homework.date)
        assertNull(homework.startMinute)
        assertEquals("Compito di Inglese: pag 34", homework.title)

        assertEquals(LocalDate.of(2027, 1, 12), q("interrogazione storia 12/1").date)
        assertEquals(LocalDate.of(2026, 10, 3), q("tema italiano 3 ottobre").date)
        assertEquals(today.plusDays(3), q("verifica storia tra 3 giorni").date)
        assertEquals(today.plusWeeks(1), q("verifica storia mercoledì").date)

        val free = q("portare il modulo firmato")
        assertEquals("Portare il modulo firmato", free.title)
        assertFalse(free.dateRecognized)
        assertNull(QuickEventParser.parse("   ", subjects, today))
    }

    @Test
    fun newSubjectsGetColoursNotAlreadyInUse() {
        val used = mutableListOf("#3949AB", "#D81B60", "#6D4C41")
        repeat(8) { used += com.valutami.app.domain.timetable.SubjectColors.next(used) }
        assertEquals(used.size, used.distinct().size)
    }
}
