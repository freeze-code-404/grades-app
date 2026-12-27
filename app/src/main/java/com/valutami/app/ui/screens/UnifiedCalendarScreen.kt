package com.valutami.app.ui.screens

import androidx.compose.foundation.layout.Spacer
import com.valutami.app.ui.components.HelpDot
import com.valutami.app.domain.help.HelpTopic
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.domain.agenda.QuickEvent
import com.valutami.app.domain.timetable.TimetableLogic
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.SystemCalendarBridge
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.screens.calendar.AgendaView
import com.valutami.app.ui.screens.calendar.EventActions
import com.valutami.app.ui.screens.calendar.MonthView
import com.valutami.app.ui.screens.calendar.TimetableExportSheet
import com.valutami.app.ui.screens.calendar.TimetableImportSheet
import com.valutami.app.ui.screens.calendar.TimetableView
import com.valutami.app.ui.screens.calendar.rememberCurrentMinute
import com.valutami.app.ui.theme.parseHexColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID

@Composable
fun UnifiedCalendarScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    deepLinkOpenEventId: String? = null,
    deepLinkGradeConvEventId: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val career = uiState.activeCareer ?: return
    val context = LocalContext.current
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }
    val agendaMap = remember(uiState.agendas) { uiState.agendas.associateBy { it.id } }

    var viewMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Agenda, 1 = Mese, 2 = Orario
    var agendaDayEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    var monthDayEpoch by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var selectedAgendaId by rememberSaveable { mutableStateOf<String?>(null) }

    var showAddEvent by remember { mutableStateOf(false) }
    var draftEvent by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var editingEvent by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var showAddAgenda by remember { mutableStateOf(false) }
    var editingAgenda by remember { mutableStateOf<AgendaBoardEntity?>(null) }
    var newLessonAt by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editingLesson by remember { mutableStateOf<TimetableSlotEntity?>(null) }
    var eventToConvert by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showExport by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(deepLinkOpenEventId, deepLinkGradeConvEventId, uiState.agendaEvents) {
        if (!deepLinkGradeConvEventId.isNullOrBlank()) {
            val match = uiState.agendaEvents.firstOrNull { it.id == deepLinkGradeConvEventId }
            if (match != null) {
                viewMode = 0
                if (match.type.isGradable && match.convertedGradeOrExamId == null) {
                    eventToConvert = match
                } else {
                    editingEvent = match
                }
                onConsumeDeepLink()
            } else if (deepLinkGradeConvEventId == "sample_post_event") {
                val fallback = uiState.agendaEvents.firstOrNull { it.type.isGradable && it.convertedGradeOrExamId == null }
                if (fallback != null) {
                    viewMode = 0
                    eventToConvert = fallback
                } else {
                    vm.showMessage("Nessuna prova in sospeso da convertire: crea prima una verifica o un esame in Agenda.")
                }
                onConsumeDeepLink()
            } else if (uiState.isPrefsLoaded && uiState.activeCareer != null) {
                kotlinx.coroutines.delay(500L)
                vm.showMessage("Evento non più disponibile.")
                onConsumeDeepLink()
            }
        } else if (!deepLinkOpenEventId.isNullOrBlank()) {
            val match = uiState.agendaEvents.firstOrNull { it.id == deepLinkOpenEventId }
            if (match != null) {
                viewMode = 0
                editingEvent = match
                onConsumeDeepLink()
            } else if (uiState.isPrefsLoaded && uiState.activeCareer != null) {
                kotlinx.coroutines.delay(500L)
                vm.showMessage("Evento non più disponibile.")
                onConsumeDeepLink()
            }
        }
    }

    val today = rememberCurrentMinute().toLocalDate()
    val weekReference = uiState.preferences.weekAReferenceMondayEpochDay
    val lessonsOn = { day: LocalDate -> TimetableLogic.lessonsOn(day, uiState.timetableSlots, weekReference) }
    val visibleEvents = remember(uiState.agendaEvents, selectedAgendaId) {
        uiState.agendaEvents.filter { selectedAgendaId == null || it.agendaId == selectedAgendaId }
    }
    val actions = EventActions(
        onToggleDone = { vm.toggleEventCompleted(it) },
        onEdit = { editingEvent = it },
        onGrade = { eventToConvert = it },
        onMoveTo = { ev, day -> vm.moveEventTo(ev, day.toEpochDay()) },
        onFocus = { ev ->
            vm.startFocusSession(
                context = context,
                title = ev.title,
                subjectId = ev.subjectId,
                minutes = ev.estimatedMinutes.coerceIn(10, 120),
                linkedEventId = ev.id,
                openFullScreen = true
            )
        },
        onAddToPhoneCalendar = { SystemCalendarBridge.openAddEventIntent(context, it, subjectMap[it.subjectId]) },
        onDelete = { vm.deleteAgendaEvent(it.id) }
    )
    fun toEntity(quick: QuickEvent) = AgendaEventEntity(
        id = UUID.randomUUID().toString(),
        careerId = career.id,
        agendaId = selectedAgendaId ?: uiState.agendas.firstOrNull()?.id,
        subjectId = quick.subject?.id,
        type = quick.type,
        title = quick.title,
        dateEpochDay = quick.date.toEpochDay(),
        startMinuteOfDay = quick.startMinute,
        endMinuteOfDay = quick.startMinute?.let { (it + 45).coerceAtMost(23 * 60 + 59) },
        reminderOffsetsCsv = uiState.preferences.defaultEventRemindersCsv
    )

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (viewMode == 2) {
                        val day = today.dayOfWeek.value
                        newLessonAt = day to (uiState.timetableSlots.filter { it.dayOfWeek == day }.maxOfOrNull { it.endMinuteOfDay } ?: (8 * 60))
                    } else {
                        showAddEvent = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = if (viewMode == 2) "Aggiungi lezione" else "Aggiungi impegno")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOf("Agenda", "Calendario", "Orario")[viewMode],
                    style = MaterialTheme.typography.headlineMedium
                )
                HelpDot(listOf(HelpTopic.QUICK_ADD, HelpTopic.MONTH, HelpTopic.TIMETABLE)[viewMode])
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Importa, esporta e altro") }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        @Composable
                        fun entry(label: String, run: () -> Unit) = DropdownMenuItem(text = { Text(label) }, onClick = { showMenu = false; run() })
                        if (viewMode == 2) {
                            entry("Importa l'orario") { showImport = true }
                            if (uiState.timetableSlots.isNotEmpty()) {
                                entry("Esporta o stampa") { showExport = true }
                                entry(if (TimetableLogic.isWeekA(today, weekReference)) "Questa è una settimana B" else "Questa è una settimana A") {
                                    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                    vm.setWeekAMonday((if (TimetableLogic.isWeekA(today, weekReference)) monday.minusWeeks(1) else monday).toEpochDay())
                                }
                            }
                        } else {
                            entry("Condividi gli impegni") {
                                val ics = SystemCalendarBridge.exportEventsToIcs(context, career.name, uiState.agendaEvents, uiState.subjects)
                                FileShareHelper.shareFile(context, ics, "text/calendar", "Condividi gli impegni")
                            }
                            entry("Nuova agenda") { showAddAgenda = true }
                            selectedAgendaId?.let { agendaMap[it] }?.let { board -> entry("Modifica «${board.name}»") { editingAgenda = board } }
                        }
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val labels = listOf("Agenda", "Mese", "Orario")
                labels.forEachIndexed { idx, label ->
                    SegmentedButton(selected = viewMode == idx, onClick = { viewMode = idx }, shape = SegmentedButtonDefaults.itemShape(idx, labels.size), icon = {}) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            if (viewMode != 2 && uiState.agendas.size > 1) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedAgendaId == null, onClick = { selectedAgendaId = null }, label = { Text("Tutto") })
                    uiState.agendas.forEach { ag ->
                        FilterChip(
                            selected = selectedAgendaId == ag.id,
                            onClick = { selectedAgendaId = if (selectedAgendaId == ag.id) null else ag.id },
                            leadingIcon = { SubjectDot(parseHexColor(ag.colorHex), 10) },
                            label = { Text(ag.name) }
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = viewMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                label = "calendarSubView",
                modifier = Modifier.weight(1f)
            ) { mode ->
                when (mode) {
                    0 -> AgendaView(
                        events = visibleEvents,
                        subjects = subjectMap,
                        today = today,
                        selectedDay = agendaDayEpoch?.let(LocalDate::ofEpochDay),
                        onSelectDay = { agendaDayEpoch = it?.toEpochDay() },
                        lessonsOn = lessonsOn,
                        actions = actions,
                        onQuickAdd = { vm.saveAgendaEvent(toEntity(it)) },
                        onQuickAddDetails = { draftEvent = toEntity(it) },
                        onLessonClick = { editingLesson = it }
                    )
                    1 -> MonthView(
                        events = visibleEvents,
                        subjects = subjectMap,
                        today = today,
                        selectedDay = LocalDate.ofEpochDay(monthDayEpoch),
                        onSelectDay = { monthDayEpoch = it.toEpochDay() },
                        lessonsOn = lessonsOn,
                        actions = actions,
                        onLessonClick = { editingLesson = it }
                    )
                    else -> TimetableView(
                        slots = uiState.timetableSlots,
                        events = uiState.agendaEvents,
                        subjects = subjectMap,
                        weekAReferenceMonday = weekReference,
                        onLessonClick = { editingLesson = it },
                        onAddAt = { day, start -> newLessonAt = day to start },
                        onImport = { showImport = true }
                    )
                }
            }
        }
    }

    if (showImport) {
        TimetableImportSheet(
            career = career,
            subjects = uiState.subjects,
            existingCount = uiState.timetableSlots.size,
            onDismiss = { showImport = false },
            onImport = { created, slots, replace ->
                vm.importTimetable(career.id, created, slots, replace)
                showImport = false
            }
        )
    }
    if (showExport) {
        TimetableExportSheet(career, uiState.timetableSlots, subjectMap, onDismiss = { showExport = false }, onMessage = { vm.showMessage(it) })
    }

    if (showAddEvent || editingEvent != null || draftEvent != null) {
        val editing = editingEvent
        fun close() { showAddEvent = false; editingEvent = null; draftEvent = null }
        AddAgendaEventDialog(
            careerId = career.id,
            isUniversity = career.type == com.valutami.app.data.local.entities.CareerType.UNIVERSITA,
            subjects = uiState.subjects,
            agendas = uiState.agendas,
            initialAgendaId = selectedAgendaId,
            initialDateEpochDay = if (viewMode == 1) monthDayEpoch else agendaDayEpoch ?: today.plusDays(1).toEpochDay(),
            existing = editing ?: draftEvent,
            isNew = editing == null,
            defaultReminderOffsetsCsv = uiState.preferences.defaultEventRemindersCsv,
            onDismiss = { close() },
            onDelete = editing?.let { ev -> { vm.deleteAgendaEvent(ev.id); close() } },
            onSave = { ev -> vm.saveAgendaEvent(ev, isEdit = editing != null); close() }
        )
    }

    if (showAddAgenda || editingAgenda != null) {
        AddAgendaBoardDialog(
            careerId = career.id,
            existing = editingAgenda,
            onDismiss = { showAddAgenda = false; editingAgenda = null },
            onDelete = editingAgenda?.let { ag ->
                {
                    vm.deleteAgenda(ag.id)
                    if (selectedAgendaId == ag.id) selectedAgendaId = null
                    showAddAgenda = false
                    editingAgenda = null
                }
            },
            onSave = { ag ->
                vm.saveAgenda(ag)
                selectedAgendaId = ag.id
                showAddAgenda = false
                editingAgenda = null
            }
        )
    }

    if (newLessonAt != null || editingLesson != null) {
        val editing = editingLesson
        fun close() { newLessonAt = null; editingLesson = null }
        if (uiState.subjects.isEmpty()) {
            LaunchedEffect(Unit) {
                vm.showMessage("Aggiungi prima una materia, oppure importa l'orario: le crea da solo.")
                close()
            }
        } else {
            AddTimetableSlotDialog(
                careerId = career.id,
                subjects = uiState.subjects,
                initialDayOfWeek = newLessonAt?.first ?: today.dayOfWeek.value,
                initialStartMinute = (newLessonAt?.second ?: (8 * 60)).coerceAtMost(22 * 60),
                allSlots = uiState.timetableSlots,
                existingSlot = editing,
                onDismiss = { close() },
                onDelete = editing?.let { slot -> { vm.deleteTimetableSlot(slot.id); close() } },
                onSave = { slot -> vm.saveTimetableSlot(slot, isEdit = editing != null); close() }
            )
        }
    }

    eventToConvert?.let { ev ->
        if (career.type.isSchool1To10 && uiState.subjects.isNotEmpty()) {
            AddSchoolGradeDialog(
                career = career,
                subjects = uiState.subjects,
                periods = uiState.periods,
                initialSubjectId = ev.subjectId,
                initialTopic = ev.title,
                initialCategory = when (ev.type) {
                    AgendaEventType.INTERROGAZIONE -> GradeCategory.ORALE
                    AgendaEventType.PRATICO -> GradeCategory.PRATICO
                    else -> GradeCategory.SCRITTO
                },
                initialDateEpochDay = ev.dateEpochDay,
                titleText = "Che voto hai preso?",
                onSaveEstimate = { subjectId, periodId, value, label, category ->
                    vm.saveEstimatedGrade(ev, subjectId, periodId, value, label, category)
                    eventToConvert = null
                },
                onDismiss = { eventToConvert = null },
                onSave = { subjectId, periodId, numeric, label, category, weight, countsInAvg, _, _, notes ->
                    vm.convertEventToSchoolGrade(ev, subjectId, periodId, numeric, label, category, weight, countsInAvg, notes)
                    eventToConvert = null
                }
            )
        } else if (uiState.subjects.isNotEmpty()) {
            AddUniversityExamDialog(
                subjects = uiState.subjects,
                periods = uiState.periods,
                initialSubjectId = ev.subjectId,
                titleText = "Verbalizza esame",
                onDismiss = { eventToConvert = null },
                onSave = { exam ->
                    val sub = uiState.subjects.firstOrNull { it.id == exam.subjectId }
                    if (sub != null) {
                        vm.convertEventToUniversityExam(ev, sub, exam.periodId, exam.grade, exam.isLode, exam.isIdoneita, exam.countsInAverage, exam.notes)
                    }
                    eventToConvert = null
                }
            )
        }
    }
}
