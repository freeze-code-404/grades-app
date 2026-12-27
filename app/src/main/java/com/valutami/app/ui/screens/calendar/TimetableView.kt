package com.valutami.app.ui.screens.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.domain.timetable.TimetableLogic
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.components.friendlyDate
import com.valutami.app.ui.components.italianDayName
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Ticks at every new minute, only while visible. */
@Composable
fun rememberCurrentMinute(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
            now = LocalDateTime.now()
        }
    }
    return now
}

@Composable
fun TimetableView(
    slots: List<TimetableSlotEntity>,
    events: List<AgendaEventEntity>,
    subjects: Map<String, SubjectEntity>,
    weekAReferenceMonday: Long,
    onLessonClick: (TimetableSlotEntity) -> Unit,
    onAddAt: (dayOfWeek: Int, startMinute: Int) -> Unit,
    onImport: () -> Unit
) {
    val now = rememberCurrentMinute()
    val today = now.toLocalDate()
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    var dayView by rememberSaveable { mutableIntStateOf(0) } // 0 = whole week, 1..7 = that day
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(weekOffset.toLong())
    val alternates = remember(slots) { slots.any { it.weekPattern != WeekPattern.EVERY_WEEK } }
    val lessonsByDay = remember(slots, monday, weekAReferenceMonday) {
        (0..6).associate { i -> (i + 1) to TimetableLogic.lessonsOn(monday.plusDays(i.toLong()), slots, weekAReferenceMonday) }
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
        if (slots.isEmpty()) {
            item(key = "empty") { EmptyTimetable(onImport) { onAddAt(1, 8 * 60) } }
            return@LazyColumn
        }
        item(key = "live") { LiveLessonCard(now, slots, subjects, weekAReferenceMonday) }
        item(key = "nav") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val formatter = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)
                    Text(
                        when (weekOffset) {
                            0 -> "Questa settimana"
                            1 -> "Settimana prossima"
                            -1 -> "Settimana scorsa"
                            else -> "${monday.format(formatter)} – ${monday.plusDays(6).format(formatter)}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (alternates) {
                        Text(
                            if (TimetableLogic.isWeekA(monday, weekAReferenceMonday)) "Settimana A" else "Settimana B",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { weekOffset-- }) { Icon(Icons.Default.ChevronLeft, contentDescription = "Settimana precedente") }
                IconButton(onClick = { weekOffset++ }) { Icon(Icons.Default.ChevronRight, contentDescription = "Settimana successiva") }
            }
        }
        if (dayView == 0) {
            item(key = "grid") {
                WeekGrid(lessonsByDay, events, subjects, monday, now, onLessonClick, onAddAt, onDayClick = { dayView = it })
            }
            item(key = "hint") {
                Text(
                    "Tocca uno spazio vuoto per aggiungere una lezione, o un giorno per vederlo in grande.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            item(key = "days") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = false, onClick = { dayView = 0 }, label = { Text("Settimana") })
                    IconButton(onClick = { dayView = if (dayView == 1) 7 else dayView - 1 }) { Icon(Icons.Default.ChevronLeft, contentDescription = "Giorno precedente") }
                    Text(italianDayName(dayView), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).align(Alignment.CenterVertically))
                    IconButton(onClick = { dayView = if (dayView == 7) 1 else dayView + 1 }) { Icon(Icons.Default.ChevronRight, contentDescription = "Giorno successivo") }
                }
            }
            val lessons = lessonsByDay[dayView].orEmpty()
            if (lessons.isEmpty()) item(key = "free") { EmptyStateCard("Nessuna lezione", "${italianDayName(dayView)} è libero.") }
            val isToday = monday.plusDays(dayView - 1L) == today
            val minute = now.hour * 60 + now.minute
            items(lessons, key = { it.id }) { slot ->
                LessonRow(slot, subjects[slot.subjectId], isToday && minute in slot.startMinuteOfDay until slot.endMinuteOfDay, { onLessonClick(slot) }, Modifier.animateItem())
            }
            item(key = "add") {
                OutlinedButton(onClick = { onAddAt(dayView, lessons.lastOrNull()?.endMinuteOfDay ?: (8 * 60)) }, modifier = Modifier.fillMaxWidth()) { Text("Aggiungi una lezione") }
            }
        }
    }
}

@Composable
private fun EmptyTimetable(onImport: () -> Unit, onManual: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, visuals.cardBorderColor)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text("Fai una foto al tuo orario", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "ValutaMi riconosce giorni, ore e materie. Tu controlli e confermi. La foto non lascia il telefono.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Importa l'orario") }
            OutlinedButton(onClick = onManual, modifier = Modifier.fillMaxWidth()) { Text("Aggiungi una lezione a mano") }
        }
    }
}

private fun durationText(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

@Composable
private fun LiveLessonCard(now: LocalDateTime, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>, reference: Long) {
    val visuals = LocalValutaMiVisuals.current
    val live = remember(now, slots, reference) { TimetableLogic.live(now, slots, reference) }
    val main = live.current ?: live.next ?: return
    val subject = subjects[main.subjectId]
    val color = parseHexColor(subject?.colorHex ?: "#3344A8")
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = color.copy(alpha = if (visuals.isDark) 0.28f else 0.12f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    live.current != null -> "Ora • ancora ${durationText(live.minutesLeftInCurrent)}"
                    live.nextDate == now.toLocalDate() -> "Tra ${durationText(live.minutesToNext)}"
                    else -> "Prossima lezione: ${friendlyDate(live.nextDate!!, now.toLocalDate()).lowercase(Locale.ITALIAN)}, ${formatMinutes(main.startMinuteOfDay)}"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(subject?.name ?: "Lezione", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (main.room.isNotBlank()) Text(main.room, style = MaterialTheme.typography.titleMedium)
            }
            if (live.current != null) {
                LinearProgressIndicator(
                    progress = { live.currentProgress },
                    color = color,
                    trackColor = color.copy(alpha = 0.2f),
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                )
                val next = live.next?.takeIf { live.nextDate == now.toLocalDate() }
                Text(
                    next?.let { "Poi ${subjects[it.subjectId]?.name ?: "Lezione"} alle ${formatMinutes(it.startMinuteOfDay)}" + if (it.room.isNotBlank()) ", ${it.room}" else "" }
                        ?: "È l'ultima di oggi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val HourHeight = 64.dp
private val HourGutter = 30.dp

@Composable
private fun WeekGrid(
    lessonsByDay: Map<Int, List<TimetableSlotEntity>>,
    events: List<AgendaEventEntity>,
    subjects: Map<String, SubjectEntity>,
    monday: LocalDate,
    now: LocalDateTime,
    onLessonClick: (TimetableSlotEntity) -> Unit,
    onAddAt: (Int, Int) -> Unit,
    onDayClick: (Int) -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val all = lessonsByDay.values.flatten()
    val days = (1..maxOf(5, all.maxOfOrNull { it.dayOfWeek } ?: 5)).toList()
    val firstHour = minOf(8, all.minOfOrNull { it.startMinuteOfDay / 60 } ?: 8)
    val lastHour = maxOf(14, all.maxOfOrNull { (it.endMinuteOfDay + 59) / 60 } ?: 14).coerceAtMost(24)
    val lineColor = visuals.cardBorderColor
    val tests = remember(events) { events.filter { it.type.isGradable && !it.isCompleted }.groupBy { it.dateEpochDay } }

    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, visuals.cardBorderColor)) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Spacer(Modifier.width(HourGutter))
                days.forEach { d ->
                    val date = monday.plusDays(d - 1L)
                    val isToday = date == now.toLocalDate()
                    Column(
                        Modifier.weight(1f).padding(horizontal = 2.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (isToday) visuals.highlightMarkerColor else Color.Transparent)
                            .clickable { onDayClick(d) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val foreground = if (isToday) visuals.onHighlightMarkerColor else MaterialTheme.colorScheme.onSurface
                        Text(italianDayName(d, short = true), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = foreground)
                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.7f))
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(HourHeight * (lastHour - firstHour) + 8.dp)) {
                val columnWidth = (maxWidth - HourGutter) / days.size
                fun top(minute: Int) = HourHeight * ((minute - firstHour * 60) / 60f)
                for (hour in firstHour..lastHour) {
                    Box(Modifier.offset(x = HourGutter, y = top(hour * 60)).width(maxWidth - HourGutter).height(1.dp).background(lineColor))
                    if (hour < lastHour) {
                        Text(hour.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.offset(x = 4.dp, y = top(hour * 60) + 2.dp))
                    }
                }
                val minute = now.hour * 60 + now.minute
                val todayColumn = days.indexOfFirst { monday.plusDays(it - 1L) == now.toLocalDate() }
                if (todayColumn >= 0 && minute in firstHour * 60..lastHour * 60) {
                    val red = MaterialTheme.colorScheme.error
                    Box(Modifier.offset(x = HourGutter + columnWidth * todayColumn, y = top(minute) - 1.dp).size(columnWidth, 2.dp).background(red))
                    Box(Modifier.offset(x = HourGutter + columnWidth * todayColumn - 4.dp, y = top(minute) - 4.dp).size(8.dp).background(red, CircleShape))
                }
                days.forEachIndexed { index, d ->
                    val lessons = lessonsByDay[d].orEmpty()
                    Box(
                        Modifier
                            .offset(x = HourGutter + columnWidth * index)
                            .size(columnWidth, HourHeight * (lastHour - firstHour))
                            .pointerInput(d, lessons, firstHour) {
                                detectTapGestures { tap ->
                                    val minute = firstHour * 60 + (tap.y / HourHeight.toPx() * 60).toInt()
                                    // Start where the previous lesson ends when the tap is right after it.
                                    val previousEnd = lessons.map { it.endMinuteOfDay }.filter { it <= minute }.maxOrNull()
                                    onAddAt(d, previousEnd?.takeIf { minute - it < 60 } ?: (minute / 60 * 60))
                                }
                            }
                    )
                    val dayTests = tests[monday.plusDays(d - 1L).toEpochDay()].orEmpty()
                    TimetableLogic.layoutDay(lessons).forEach { (slot, lane, lanes) ->
                        val subject = subjects[slot.subjectId]
                        val laneWidth = (columnWidth - 3.dp) / lanes
                        LessonBlock(
                            slot = slot,
                            subject = subject,
                            hasTest = dayTests.any { it.subjectId == slot.subjectId },
                            narrow = laneWidth < 46.dp,
                            onClick = { onLessonClick(slot) },
                            modifier = Modifier
                                .offset(x = HourGutter + columnWidth * index + 1.5.dp + laneWidth * lane, y = top(slot.startMinuteOfDay) + 1.dp)
                                .size(laneWidth, HourHeight * ((slot.endMinuteOfDay - slot.startMinuteOfDay) / 60f) - 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonBlock(slot: TimetableSlotEntity, subject: SubjectEntity?, hasTest: Boolean, narrow: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val visuals = LocalValutaMiVisuals.current
    val color = parseHexColor(subject?.colorHex ?: "#3344A8")
    val solid = visuals.designStyle == com.valutami.app.data.local.entities.DesignStyle.APPSCUOLA_BENTO
    val background = if (solid) color else color.copy(alpha = if (visuals.isDark) 0.34f else 0.16f)
    val foreground = if (solid || visuals.isDark) Color.White else Color(0xFF17181C)
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .then(if (hasTest) Modifier.border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(8.dp)) else Modifier)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "${subject?.name ?: "Lezione"}, ${formatMinutes(slot.startMinuteOfDay)}–${formatMinutes(slot.endMinuteOfDay)}" + if (hasTest) ", c'è una prova" else ""
            }
    ) {
        if (!solid) Box(Modifier.width(3.dp).height(400.dp).background(color))
        Column(Modifier.fillMaxSize().padding(start = 6.dp, end = 2.dp, top = 4.dp)) {
            Text(
                subject?.shortCode ?: "Lez",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = foreground,
                maxLines = 1,
                softWrap = false
            )
            if (!narrow) {
                Text(formatMinutes(slot.startMinuteOfDay), style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.8f), maxLines = 1, softWrap = false)
                if (slot.room.isNotBlank() && slot.endMinuteOfDay - slot.startMinuteOfDay >= 55) {
                    Text(slot.room.replace("Aula ", "", ignoreCase = true), style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (hasTest) Text("Prova", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (solid) Color.White else MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
        }
    }
}
