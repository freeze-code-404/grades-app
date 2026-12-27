package com.valutami.app

import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.system.CalendarEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class PhoneCalendarTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val subject = SubjectEntity("s", "c", name = "Fisica", shortCode = "FIS", colorHex = "#00897B", defaultRoom = "Aula 12")
    private fun event(day: LocalDate, start: Int?, end: Int? = null, type: AgendaEventType = AgendaEventType.VERIFICA) =
        AgendaEventEntity(id = "e", careerId = "c", type = type, title = "Verifica di Fisica", dateEpochDay = day.toEpochDay(), startMinuteOfDay = start, endMinuteOfDay = end)
    private fun CalendarEntry.local(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.of(timeZone)).toLocalDateTime().toString()

    @Test
    fun timesAreRightAlsoWhenTheClockChanges() {
        // 28 March 2027: at 2:00 the clock goes to 3:00.
        val entry = CalendarEntry.from(event(LocalDate.of(2027, 3, 28), 8 * 60 + 15), subject, rome)
        assertEquals("2027-03-28T08:15" to "2027-03-28T09:15", entry.local(entry.startMillis) to entry.local(entry.endMillis))
        assertEquals("Aula 12", entry.place)
    }

    @Test
    fun withoutATimeItLastsTheWholeDay() {
        val entry = CalendarEntry.from(event(LocalDate.of(2027, 1, 5), null, end = 600), subject, rome)
        assertTrue(entry.allDay)
        assertEquals("2027-01-05T00:00" to "2027-01-06T00:00", entry.local(entry.startMillis) to entry.local(entry.endMillis))
    }

    @Test
    fun studySessionsLastAsPlannedAndTheEndIsNeverBeforeTheStart() {
        val day = LocalDate.of(2027, 1, 5)
        val study = CalendarEntry.from(event(day, 900, type = AgendaEventType.STUDIO).copy(estimatedMinutes = 25), null, rome)
        assertEquals(25 * 60_000L, study.endMillis - study.startMillis)
        val wrong = CalendarEntry.from(event(day, 23 * 60 + 30, end = 60), subject, rome)
        assertEquals("2027-01-06T00:30", wrong.local(wrong.endMillis))
    }

    @Test
    fun onlyVisibleChangesAreWrittenAgain() {
        val event = event(LocalDate.of(2027, 1, 5), 495)
        val before = CalendarEntry.from(event, subject, rome).fingerprint
        assertEquals(before, CalendarEntry.from(event.copy(updatedAt = 1, needsSync = false), subject, rome).fingerprint)
        assertNotEquals(before, CalendarEntry.from(event.copy(isCompleted = true), subject, rome).fingerprint)
    }
}
