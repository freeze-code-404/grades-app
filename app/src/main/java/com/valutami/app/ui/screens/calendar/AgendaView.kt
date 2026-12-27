package com.valutami.app.ui.screens.calendar

import com.valutami.app.ui.onboarding.tourTarget
import com.valutami.app.ui.onboarding.TourTarget
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.domain.agenda.QuickEvent
import com.valutami.app.domain.agenda.QuickEventParser
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.components.friendlyDate
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** What can be done with an event, so every view offers the same actions. */
class EventActions(
    val onToggleDone: (AgendaEventEntity) -> Unit,
    val onEdit: (AgendaEventEntity) -> Unit,
    val onGrade: (AgendaEventEntity) -> Unit,
    val onMoveTo: (AgendaEventEntity, LocalDate) -> Unit,
    val onFocus: (AgendaEventEntity) -> Unit,
    val onAddToPhoneCalendar: (AgendaEventEntity) -> Unit,
    val onDelete: (AgendaEventEntity) -> Unit
)

private const val WEEK_PAGES = 2_000
private const val CURRENT_WEEK_PAGE = WEEK_PAGES / 2

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AgendaView(
    events: List<AgendaEventEntity>,
    subjects: Map<String, SubjectEntity>,
    today: LocalDate,
    selectedDay: LocalDate?,
    onSelectDay: (LocalDate?) -> Unit,
    lessonsOn: (LocalDate) -> List<TimetableSlotEntity>,
    actions: EventActions,
    onQuickAdd: (QuickEvent) -> Unit,
    onQuickAddDetails: (QuickEvent) -> Unit,
    onLessonClick: (TimetableSlotEntity) -> Unit
) {
    var showDone by rememberSaveable { mutableStateOf(false) }
    val groups = remember(events, today) { groupEvents(events, today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item(key = "week") { WeekStrip(events, subjects, today, selectedDay, onSelectDay) }
        item(key = "quick") { Box(Modifier.tourTarget(TourTarget.QUICK_ADD)) { QuickAddBar(subjects.values.toList(), today, selectedDay, onQuickAdd, onQuickAddDetails) } }

        if (selectedDay != null) {
            item(key = "day-title") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    GroupTitle(
                        selectedDay.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)).replaceFirstChar { it.uppercase() },
                        Modifier.weight(1f)
                    )
                    TextButton(onClick = { onSelectDay(null) }) { Text("Mostra tutto") }
                }
            }
            dayContent(selectedDay, events, subjects, today, lessonsOn(selectedDay), actions, onLessonClick)
        } else {
            if (groups.open.isEmpty()) {
                item(key = "empty") {
                    EmptyStateCard("Niente in programma", "Scrivi qui sopra il prossimo impegno, per esempio: verifica mate venerdì 8:15")
                }
            }
            groups.open.forEach { (title, list) ->
                item(key = "g-$title") { GroupTitle(title, Modifier.padding(top = 6.dp)) }
                items(list, key = { it.id }) { ev -> EventRow(ev, subjects[ev.subjectId], today, actions, Modifier.animateItem()) }
            }
            if (groups.done.isNotEmpty()) {
                item(key = "done-toggle") {
                    TextButton(onClick = { showDone = !showDone }) {
                        Text(if (showDone) "Nascondi i completati" else "Completati (${groups.done.size})")
                    }
                }
                if (showDone) items(groups.done, key = { it.id }) { ev -> EventRow(ev, subjects[ev.subjectId], today, actions, Modifier.animateItem()) }
            }
        }
    }
}

/** Lessons and events of one day; shared by agenda and month. */
fun LazyListScope.dayContent(
    day: LocalDate,
    events: List<AgendaEventEntity>,
    subjects: Map<String, SubjectEntity>,
    today: LocalDate,
    lessons: List<TimetableSlotEntity>,
    actions: EventActions,
    onLessonClick: (TimetableSlotEntity) -> Unit
) {
    val dayEvents = events.filter { it.dateEpochDay == day.toEpochDay() }
        .sortedWith(compareBy({ it.isCompleted }, { it.startMinuteOfDay ?: -1 }))
    if (dayEvents.isEmpty() && lessons.isEmpty()) {
        item(key = "day-empty") { EmptyStateCard("Giornata libera", "Nessuna lezione e nessun impegno.") }
    }
    items(dayEvents, key = { it.id }) { ev -> EventRow(ev, subjects[ev.subjectId], today, actions, Modifier.animateItem()) }
    if (lessons.isNotEmpty()) {
        item(key = "day-lessons") { GroupTitle("Lezioni", Modifier.padding(top = 6.dp)) }
        items(lessons, key = { "l-${it.id}" }) { slot -> LessonRow(slot, subjects[slot.subjectId], isNow = false, onClick = { onLessonClick(slot) }) }
    }
}

private data class EventGroups(val open: List<Pair<String, List<AgendaEventEntity>>>, val done: List<AgendaEventEntity>)

private fun groupEvents(events: List<AgendaEventEntity>, today: LocalDate): EventGroups {
    val endOfWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    fun awaitingGrade(e: AgendaEventEntity) =
        e.type.isGradable && e.convertedGradeOrExamId == null && e.dateEpochDay < today.toEpochDay() &&
            today.toEpochDay() - e.dateEpochDay <= 30
    val order = listOf("Com'è andata?", "Rimasti indietro", "Oggi", "Domani", "Questa settimana", "Settimana prossima", "Più avanti")
    val open = events.filter { !it.isCompleted || awaitingGrade(it) }.groupBy { e ->
        val date = LocalDate.ofEpochDay(e.dateEpochDay)
        when {
            awaitingGrade(e) -> order[0]
            date < today -> order[1]
            date == today -> order[2]
            date == today.plusDays(1) -> order[3]
            date <= endOfWeek -> order[4]
            date <= endOfWeek.plusWeeks(1) -> order[5]
            else -> order[6]
        }
    }
    val sorter = compareBy<AgendaEventEntity>({ it.dateEpochDay }, { it.startMinuteOfDay ?: -1 })
    return EventGroups(
        open = order.mapNotNull { name -> open[name]?.let { name to it.sortedWith(sorter) } },
        done = events.filter { it.isCompleted && !awaitingGrade(it) }.sortedByDescending { it.dateEpochDay }.take(30)
    )
}

@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = modifier)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeekStrip(
    events: List<AgendaEventEntity>,
    subjects: Map<String, SubjectEntity>,
    today: LocalDate,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    val monday = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val pager = rememberPagerState(initialPage = CURRENT_WEEK_PAGE) { WEEK_PAGES }
    val dots = remember(events, subjects) {
        events.filter { !it.isCompleted }.groupBy({ it.dateEpochDay }, { parseHexColor(subjects[it.subjectId]?.colorHex ?: "#7A7D86") })
            .mapValues { it.value.distinct().take(3) }
    }
    val shown = monday.plusWeeks((pager.currentPage - CURRENT_WEEK_PAGE).toLong())
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            shown.plusDays(3).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN)).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalPager(state = pager, pageSpacing = 12.dp) { page ->
            val start = monday.plusWeeks((page - CURRENT_WEEK_PAGE).toLong())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0L..6L).forEach { offset ->
                    val day = start.plusDays(offset)
                    val isSelected = day == selected
                    val background = when {
                        isSelected -> visuals.inkPillColor
                        day == today -> visuals.highlightMarkerColor
                        else -> Color.Transparent
                    }
                    val foreground = when {
                        isSelected -> visuals.onInkPillColor
                        day == today -> visuals.onHighlightMarkerColor
                        else -> MaterialTheme.colorScheme.onBackground
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(background)
                            .clickable {
                                haptics?.trigger(HapticStyle.TICK)
                                onSelect(if (isSelected) null else day)
                            }
                            .semantics { contentDescription = day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(day.format(DateTimeFormatter.ofPattern("EEEEE", Locale.ITALIAN)).uppercase(), style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.7f))
                        Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = foreground)
                        EventDots(dots[day.toEpochDay()].orEmpty())
                    }
                }
            }
        }
    }
}

@Composable
fun EventDots(colors: List<Color>) {
    Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        colors.forEach { Box(Modifier.size(6.dp).clip(CircleShape).background(it)) }
    }
}

@Composable
private fun QuickAddBar(
    subjects: List<SubjectEntity>,
    today: LocalDate,
    selectedDay: LocalDate?,
    onAdd: (QuickEvent) -> Unit,
    onDetails: (QuickEvent) -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    var text by rememberSaveable { mutableStateOf("") }
    fun parse(): QuickEvent? =
        QuickEventParser.parse(text, subjects, today)?.let { if (!it.dateRecognized && selectedDay != null) it.copy(date = selectedDay) else it }
    // Off the main thread, so typing stays smooth on slow phones.
    val parsed by produceState<QuickEvent?>(null, text, subjects, today, selectedDay) {
        value = if (text.isBlank()) null else withContext(Dispatchers.Default) { delay(80); parse() }
    }
    fun submit() {
        parse()?.let {
            haptics?.trigger(HapticStyle.SUCCESS)
            onAdd(it)
            text = ""
        }
    }
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, visuals.cardBorderColor)) {
        Column {
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Es. verifica mate venerdì 8:15", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = {
                    if (parsed != null) {
                        IconButton(onClick = { submit() }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Salva quello che hai scritto", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            AnimatedVisibility(visible = parsed != null) {
                parsed?.let { event ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubjectBar(event.subject, 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(event.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                friendlyDate(event.date, today) + (event.startMinute?.let { " alle ${formatMinutes(it)}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onDetails(event); text = "" }) { Text("Dettagli") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectBar(subject: SubjectEntity?, height: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.width(4.dp).height(height).clip(RoundedCornerShape(2.dp))
            .background(subject?.let { parseHexColor(it.colorHex) } ?: MaterialTheme.colorScheme.outline)
    )
}

/** Swipe right to tick, left to delete (both can be undone); everything else is in the menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventRow(event: AgendaEventEntity, subject: SubjectEntity?, today: LocalDate, actions: EventActions, modifier: Modifier = Modifier) {
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    val current by rememberUpdatedState(event)
    val swipe = rememberSwipeToDismissBoxState(
        positionalThreshold = { it * 0.35f },
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> { haptics?.trigger(HapticStyle.SUCCESS); actions.onToggleDone(current) }
                SwipeToDismissBoxValue.EndToStart -> { haptics?.trigger(HapticStyle.WARNING); actions.onDelete(current) }
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // The list itself removes or moves the row; keeping it settled lets an undone delete come back clean.
            false
        }
    )
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        backgroundContent = {
            val deleting = swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                    .background(if (deleting) MaterialTheme.colorScheme.errorContainer else visuals.successContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (deleting) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                if (deleting) Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                else Icon(Icons.Default.Check, contentDescription = null, tint = visuals.successColor)
            }
        }
    ) {
        EventCard(event, subject, today, actions)
    }
}

@Composable
private fun EventCard(event: AgendaEventEntity, subject: SubjectEntity?, today: LocalDate, actions: EventActions) {
    val visuals = LocalValutaMiVisuals.current
    val date = LocalDate.ofEpochDay(event.dateEpochDay)
    val needsGrade = event.type.isGradable && event.convertedGradeOrExamId == null && date <= today
    Surface(
        onClick = { actions.onEdit(event) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, visuals.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.heightIn(min = 72.dp).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { actions.onToggleDone(event) }) {
                Icon(
                    if (event.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (event.isCompleted) "Segna da fare" else "Segna fatto",
                    tint = if (event.isCompleted) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SubjectBar(subject, 40.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (event.urgentCallAlert && !event.isCompleted) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = "Ti chiamerà", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        event.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (event.isCompleted) TextDecoration.LineThrough else null,
                        color = if (event.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val whenText = friendlyDate(date, today) + (event.startMinuteOfDay?.let { ", ${formatMinutes(it)}" } ?: "")
                val kind = event.type.labelIt.takeIf { !event.title.startsWith(it, ignoreCase = true) }
                val name = subject?.name?.takeIf { !event.title.contains(it, ignoreCase = true) }
                Text(
                    listOfNotNull(whenText, kind, name).joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (needsGrade) {
                FilledTonalButton(onClick = { actions.onGrade(event) }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text(if (event.type == AgendaEventType.ESAME) "Esito" else "Voto")
                }
            }
            EventMenu(event, today, needsGrade, actions)
        }
    }
}

@Composable
private fun EventMenu(event: AgendaEventEntity, today: LocalDate, gradeShown: Boolean, actions: EventActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Altre azioni", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun action(label: String, run: () -> Unit) = DropdownMenuItem(text = { Text(label) }, onClick = { open = false; run() })
            if (!event.isCompleted) {
                action("Studia ora con il timer") { actions.onFocus(event) }
                if (event.dateEpochDay != today.toEpochDay() + 1) action("Sposta a domani") { actions.onMoveTo(event, today.plusDays(1)) }
                action("Rimanda di una settimana") { actions.onMoveTo(event, LocalDate.ofEpochDay(event.dateEpochDay).plusWeeks(1)) }
            }
            if (!gradeShown && event.type.isGradable && event.convertedGradeOrExamId == null) action("So già il voto") { actions.onGrade(event) }
            action("Copia nel calendario del telefono") { actions.onAddToPhoneCalendar(event) }
            action("Elimina") { actions.onDelete(event) }
        }
    }
}

@Composable
fun LessonRow(slot: TimetableSlotEntity, subject: SubjectEntity?, isNow: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val visuals = LocalValutaMiVisuals.current
    val color = parseHexColor(subject?.colorHex ?: "#3344A8")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isNow) color.copy(alpha = if (visuals.isDark) 0.30f else 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isNow) 2.dp else 1.dp, if (isNow) color else visuals.cardBorderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.Start) {
                Text(formatMinutes(slot.startMinuteOfDay), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(formatMinutes(slot.endMinuteOfDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SubjectBar(subject, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(subject?.name ?: "Lezione", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = listOf(slot.room, slot.building, subject?.teacherName.orEmpty()).filter { it.isNotBlank() }.joinToString(" • ")
                if (detail.isNotBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (isNow) {
                Text("Ora", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (visuals.isDark) Color.White else color, textAlign = TextAlign.End)
            }
        }
    }
}
