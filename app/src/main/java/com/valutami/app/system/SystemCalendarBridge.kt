package com.valutami.app.system

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.SubjectEntity
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object SystemCalendarBridge {

    fun openAddEventIntent(context: Context, event: AgendaEventEntity, subject: SubjectEntity?) {
        val date = LocalDate.ofEpochDay(event.dateEpochDay)
        val startMin = event.startMinuteOfDay ?: (9 * 60)
        val endMin = event.endMinuteOfDay ?: (startMin + 60)
        val startMillis = LocalDateTime.of(date, LocalTime.of(startMin / 60, startMin % 60))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMillis = LocalDateTime.of(date, LocalTime.of((endMin / 60).coerceAtMost(23), endMin % 60))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val title = if (subject != null) "${event.type.labelIt} ${subject.name}: ${event.title}" else event.title
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, event.description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            putExtra(CalendarContract.Events.EVENT_LOCATION, subject?.defaultRoom ?: "")
        }
        runCatching { context.startActivity(intent) }
    }

    fun exportEventsToIcs(
        context: Context,
        careerName: String,
        events: List<AgendaEventEntity>,
        subjects: List<SubjectEntity>
    ): File {
        val subjectMap = subjects.associateBy { it.id }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "ValutaMi_Calendario_${LocalDate.now()}.ics")
        val utcFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
        val dayFmt = DateTimeFormatter.ofPattern("yyyyMMdd")
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//ValutaMi//Agenda Scolastica//IT")
        sb.appendLine("X-WR-CALNAME:$careerName")

        events.forEach { ev ->
            val date = LocalDate.ofEpochDay(ev.dateEpochDay)
            val subName = subjectMap[ev.subjectId]?.name
            val summary = if (subName != null) "${ev.type.labelIt} $subName: ${ev.title}" else ev.title
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:${ev.id}@valutami.app")
            if (ev.startMinuteOfDay != null) {
                val endMin = ev.endMinuteOfDay ?: (ev.startMinuteOfDay + 60)
                val dtStart = LocalDateTime.of(date, LocalTime.of(ev.startMinuteOfDay / 60, ev.startMinuteOfDay % 60))
                    .atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("UTC"))
                val dtEnd = LocalDateTime.of(date, LocalTime.of((endMin / 60).coerceAtMost(23), endMin % 60))
                    .atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("UTC"))
                sb.appendLine("DTSTART:${dtStart.format(utcFmt)}")
                sb.appendLine("DTEND:${dtEnd.format(utcFmt)}")
            } else {
                sb.appendLine("DTSTART;VALUE=DATE:${date.format(dayFmt)}")
                sb.appendLine("DTEND;VALUE=DATE:${date.plusDays(1).format(dayFmt)}")
            }
            sb.appendLine("SUMMARY:${summary.replace(",", "\\,").replace(";", "\\;")}")
            if (ev.description.isNotBlank()) {
                sb.appendLine("DESCRIPTION:${ev.description.replace("\n", "\\n")}")
            }
            sb.appendLine("END:VEVENT")
        }
        sb.appendLine("END:VCALENDAR")
        file.writeText(sb.toString())
        return file
    }
}
