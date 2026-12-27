package com.valutami.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.SystemCalendarBridge
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.CountdownBadge
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.EnergyBadge
import com.valutami.app.ui.components.MonoDurationPill
import com.valutami.app.ui.components.StudyPlanGeneratorDialog
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.formatDayMonth
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.components.italianDayName
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun UnifiedCalendarScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    deepLinkOpenEventId: String? = null,
    deepLinkGradeConvEventId: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    val context = LocalContext.current
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }
    val agendaMap = remember(uiState.agendas) { uiState.agendas.associateBy { it.id } }

    var viewMode by remember { mutableIntStateOf(0) } // 0 = Agenda, 1 = Mese, 2 = Orario
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDayOfWeek by remember { mutableIntStateOf(LocalDate.now().dayOfWeek.value) }
    var filterWeek by remember { mutableStateOf<WeekPattern?>(null) }
    var selectedAgendaId by remember { mutableStateOf<String?>(null) }

    var showAddEvent by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var showAddAgenda by remember { mutableStateOf(false) }
    var editingAgenda by remember { mutableStateOf<AgendaBoardEntity?>(null) }
    var showAddLesson by remember { mutableStateOf(false) }
    var editingLesson by remember { mutableStateOf<TimetableSlotEntity?>(null) }
    var eventToConvert by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var showWeeklyGrid by remember { mutableStateOf(true) }
    var showStudyPlan by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(deepLinkOpenEventId, deepLinkGradeConvEventId, uiState.agendaEvents) {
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

    val selectedAgenda = selectedAgendaId?.let { agendaMap[it] }
    val today = remember { LocalDate.now() }

    val currentWeekIsA = remember(uiState.preferences.weekAReferenceMondayEpochDay) {
        val diff = ChronoUnit.WEEKS.between(
            LocalDate.ofEpochDay(uiState.preferences.weekAReferenceMondayEpochDay),
            LocalDate.now()
        )
        Math.floorMod(diff, 2L) == 0L
    }

    val filteredEvents = remember(uiState.agendaEvents, selectedAgendaId) {
        uiState.agendaEvents.filter { selectedAgendaId == null || it.agendaId == selectedAgendaId }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (viewMode == 2) showAddLesson = true else showAddEvent = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Calendario e Agende",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val ics = SystemCalendarBridge.exportEventsToIcs(context, career.name, uiState.agendaEvents, uiState.subjects)
                    FileShareHelper.shareFile(context, ics, "text/calendar", "Esporta calendario .ics")
                }) {
                    Icon(
                        Icons.Default.IosShare,
                        contentDescription = "Esporta .ics",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Custom Agendas filter & creation/editing bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedAgendaId == null,
                    onClick = { selectedAgendaId = null },
                    label = { Text("Tutte", maxLines = 1) }
                )
                uiState.agendas.forEach { ag ->
                    FilterChip(
                        selected = selectedAgendaId == ag.id,
                        onClick = { selectedAgendaId = ag.id },
                        leadingIcon = { SubjectDot(parseHexColor(ag.colorHex), 8) },
                        label = { Text(ag.name, maxLines = 1) }
                    )
                }
                if (selectedAgenda != null) {
                    OutlinedButton(
                        onClick = { editingAgenda = selectedAgenda },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Modifica", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { showAddAgenda = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("+ Agenda", maxLines = 1)
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val labels = listOf("Agenda", "Mese", "Orario")
                labels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = viewMode == idx,
                        onClick = { viewMode = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, labels.size)
                    ) {
                        Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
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
                    0 -> {
                        val sortedEvents = filteredEvents.sortedWith(compareBy({ it.isCompleted }, { it.dateEpochDay }, { it.startMinuteOfDay ?: 0 }))
                        if (sortedEvents.isEmpty()) {
                            EmptyStateCard("Agenda vuota", "Tocca + per pianificare verifiche, interrogazioni, esami o compiti.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 96.dp)
                            ) {
                                items(sortedEvents, key = { it.id }) { ev ->
                                    AgendaEventCard(
                                        event = ev,
                                        today = today,
                                        subjectName = subjectMap[ev.subjectId]?.name,
                                        agendaName = agendaMap[ev.agendaId]?.name,
                                        subjectColor = parseHexColor(agendaMap[ev.agendaId]?.colorHex ?: subjectMap[ev.subjectId]?.colorHex ?: "#3344A8"),
                                        onToggleDone = { vm.toggleEventCompleted(ev) },
                                        onEdit = { editingEvent = ev },
                                        onConvert = { eventToConvert = ev },
                                        onAddToDeviceCalendar = {
                                            SystemCalendarBridge.openAddEventIntent(context, ev, subjectMap[ev.subjectId])
                                        },
                                        onStartFocus = {
                                            vm.startFocusSession(
                                                context = context,
                                                title = ev.title,
                                                subjectId = ev.subjectId,
                                                minutes = ev.estimatedMinutes.coerceIn(10, 120),
                                                linkedEventId = ev.id,
                                                openFullScreen = true
                                            )
                                        },
                                        onDelete = { vm.deleteAgendaEvent(ev.id) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val monthTitle = visibleMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN))
                                .replaceFirstChar { it.uppercase() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Mese precedente", tint = MaterialTheme.colorScheme.onBackground)
                                }
                                Text(
                                    monthTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Mese successivo", tint = MaterialTheme.colorScheme.onBackground)
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("L", "M", "M", "G", "V", "S", "D").forEach { d ->
                                    Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            val firstDay = visibleMonth.atDay(1)
                            val leadingEmpty = firstDay.dayOfWeek.value - 1
                            val daysInMonth = visibleMonth.lengthOfMonth()
                            val eventDays = remember(uiState.agendaEvents) { uiState.agendaEvents.map { it.dateEpochDay }.toSet() }
                            val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (week in 0 until totalCells / 7) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        for (dow in 0 until 7) {
                                            val dayNum = week * 7 + dow - leadingEmpty + 1
                                            if (dayNum in 1..daysInMonth) {
                                                val date = visibleMonth.atDay(dayNum)
                                                val isSelected = date == selectedDate
                                                val isToday = date == LocalDate.now()
                                                val hasEvent = date.toEpochDay() in eventDays
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(40.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            when {
                                                                isSelected -> MaterialTheme.colorScheme.primary
                                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                                else -> Color.Transparent
                                                            }
                                                        )
                                                        .clickable { selectedDate = date }
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            dayNum.toString(),
                                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                        if (hasEvent) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(
                                                                        if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary
                                                                    )
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }

                            val dayEvents = uiState.agendaEvents.filter { it.dateEpochDay == selectedDate.toEpochDay() }
                            val dayLessons = uiState.timetableSlots.filter { it.dayOfWeek == selectedDate.dayOfWeek.value }.sortedBy { it.startMinuteOfDay }
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 96.dp)
                            ) {
                                item {
                                    Text(
                                        "Impegni del ${selectedDate.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ITALIAN))}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                if (dayEvents.isEmpty() && dayLessons.isEmpty()) {
                                    item { EmptyStateCard("Nessun impegno", "Giornata libera da lezioni ed eventi.") }
                                }
                                items(dayLessons, key = { "tt_${it.id}" }) { slot ->
                                    val sub = subjectMap[slot.subjectId]
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { editingLesson = slot }
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SubjectDot(parseHexColor(sub?.colorHex ?: "#3344A8"), 10)
                                            Text(
                                                "${formatMinutes(slot.startMinuteOfDay)}–${formatMinutes(slot.endMinuteOfDay)} • ${sub?.name ?: "Lezione"} (${slot.room.ifBlank { slot.weekPattern.shortIt }})",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(Icons.Default.Edit, contentDescription = "Modifica", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                items(dayEvents, key = { it.id }) { ev ->
                                    AgendaEventCard(
                                        event = ev,
                                        today = today,
                                        subjectName = subjectMap[ev.subjectId]?.name,
                                        subjectColor = parseHexColor(subjectMap[ev.subjectId]?.colorHex ?: "#3344A8"),
                                        onToggleDone = { vm.toggleEventCompleted(ev) },
                                        onEdit = { editingEvent = ev },
                                        onConvert = { eventToConvert = ev },
                                        onAddToDeviceCalendar = { SystemCalendarBridge.openAddEventIntent(context, ev, subjectMap[ev.subjectId]) },
                                        onStartFocus = {
                                            vm.startFocusSession(
                                                context = context,
                                                title = ev.title,
                                                subjectId = ev.subjectId,
                                                minutes = ev.estimatedMinutes.coerceIn(10, 120),
                                                linkedEventId = ev.id,
                                                openFullScreen = true
                                            )
                                        },
                                        onDelete = { vm.deleteAgendaEvent(ev.id) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        val isEditorial = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(selected = showWeeklyGrid, onClick = { showWeeklyGrid = true }, label = { Text("Griglia Sett.", maxLines = 1) })
                                FilterChip(selected = !showWeeklyGrid, onClick = { showWeeklyGrid = false }, label = { Text("Giorno", maxLines = 1) })
                                FilterChip(selected = filterWeek == null, onClick = { filterWeek = null }, label = { Text("Tutte", maxLines = 1) })
                                FilterChip(selected = filterWeek == WeekPattern.WEEK_A, onClick = { filterWeek = WeekPattern.WEEK_A }, label = { Text("Sett. A" + if (currentWeekIsA) " (ora)" else "", maxLines = 1) })
                                FilterChip(selected = filterWeek == WeekPattern.WEEK_B, onClick = { filterWeek = WeekPattern.WEEK_B }, label = { Text("Sett. B" + if (!currentWeekIsA) " (ora)" else "", maxLines = 1) })
                            }

                            if (showWeeklyGrid) {
                                val filteredSlots = uiState.timetableSlots.filter {
                                    filterWeek == null || it.weekPattern == WeekPattern.EVERY_WEEK || it.weekPattern == filterWeek
                                }
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(bottom = 96.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        WeeklyTimetableGrid(
                                            slots = filteredSlots,
                                            subjectMap = subjectMap,
                                            isEditorial = isEditorial,
                                            onSlotClick = { editingLesson = it }
                                        )
                                    }
                                    item {
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = visuals.paperCardColor),
                                            modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Piano di Studio Automatico", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text("Genera tappe giornaliere fino alla prossima verifica.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Button(onClick = { showStudyPlan = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                                                    Text("Genera", maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (1..7).forEach { d ->
                                        FilterChip(selected = selectedDayOfWeek == d, onClick = { selectedDayOfWeek = d }, label = { Text(italianDayName(d, short = true), maxLines = 1) })
                                    }
                                }

                                val slots = uiState.timetableSlots.filter {
                                    it.dayOfWeek == selectedDayOfWeek &&
                                        (filterWeek == null || it.weekPattern == WeekPattern.EVERY_WEEK || it.weekPattern == filterWeek)
                                }.sortedBy { it.startMinuteOfDay }

                                if (slots.isEmpty()) {
                                    EmptyStateCard("Nessuna lezione di ${italianDayName(selectedDayOfWeek)}", "Tocca + per aggiungere un'ora o blocco lezione.")
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 96.dp)
                                    ) {
                                        items(slots, key = { it.id }) { slot ->
                                            val sub = subjectMap[slot.subjectId]
                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                                                .pressScale(0.985f)
                                                .clickable { editingLesson = slot }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(modifier = Modifier.width(52.dp)) {
                                                    Text(formatMinutes(slot.startMinuteOfDay), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                                    Text(formatMinutes(slot.endMinuteOfDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                SubjectDot(parseHexColor(sub?.colorHex ?: "#3344A8"), 12)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sub?.name ?: "Lezione", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    val meta = listOf(slot.weekPattern.shortIt, slot.room, slot.building, slot.notes).filter { it.isNotBlank() }.joinToString(" • ")
                                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                                IconButton(onClick = { editingLesson = slot }, modifier = Modifier.size(34.dp)) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Modifica lezione", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { vm.deleteTimetableSlot(slot.id) }, modifier = Modifier.size(34.dp)) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Elimina lezione", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStudyPlan) {
        StudyPlanGeneratorDialog(
            careerId = career.id,
            subjects = uiState.subjects,
            upcomingEvents = uiState.agendaEvents.filter { !it.isCompleted },
            onDismiss = { showStudyPlan = false },
            onApplyPlan = { subId, examTitle, steps ->
                vm.applyGeneratedStudyPlan(career.id, subId, examTitle, steps)
                showStudyPlan = false
            }
        )
    }

    if (showAddEvent || editingEvent != null) {
        AddAgendaEventDialog(
            careerId = career.id,
            subjects = uiState.subjects,
            agendas = uiState.agendas,
            initialAgendaId = selectedAgendaId,
            initialDateEpochDay = selectedDate.toEpochDay(),
            existing = editingEvent,
            defaultReminderOffsetsCsv = uiState.preferences.defaultEventRemindersCsv,
            onDismiss = { showAddEvent = false; editingEvent = null },
            onSave = { ev ->
                vm.saveAgendaEvent(ev, isEdit = editingEvent != null)
                showAddEvent = false
                editingEvent = null
            }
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

    if ((showAddLesson || editingLesson != null) && uiState.subjects.isNotEmpty()) {
        AddTimetableSlotDialog(
            careerId = career.id,
            subjects = uiState.subjects,
            initialDayOfWeek = selectedDayOfWeek,
            existingSlot = editingLesson,
            onDismiss = { showAddLesson = false; editingLesson = null },
            onSave = { slot ->
                vm.saveTimetableSlot(slot, isEdit = editingLesson != null)
                showAddLesson = false
                editingLesson = null
            }
        )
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
                titleText = "Converti in voto",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgendaEventCard(
    event: AgendaEventEntity,
    today: LocalDate,
    subjectName: String?,
    subjectColor: Color,
    agendaName: String? = null,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onConvert: () -> Unit,
    onAddToDeviceCalendar: () -> Unit,
    onStartFocus: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    val priorityLabel = when (event.priority) {
        2 -> "Alta"
        0 -> "Normale"
        else -> "Media"
    }
    val daysUntil = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(event.dateEpochDay))
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
            .pressScale(0.985f)
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = event.isCompleted, onCheckedChange = { onToggleDone() })
                SubjectDot(subjectColor, 10)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (event.isCompleted) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val timePart = event.startMinuteOfDay?.let { " • ${formatMinutes(it)}" }.orEmpty()
                    val agendaPart = agendaName?.let { " • $it" }.orEmpty()
                    Text(
                        "${formatDayMonth(event.dateEpochDay)}$timePart • ${event.type.labelIt} • $priorityLabel$agendaPart" + (subjectName?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (event.urgentCallAlert && !event.isCompleted) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.NotificationsActive,
                        contentDescription = "Avviso urgente attivo",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp)
                    )
                }
                if (!event.isCompleted) {
                    CountdownBadge(daysUntil = daysUntil)
                }
            }
            if (event.description.isNotBlank()) {
                Text(
                    event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EnergyBadge(event.energyLevel)
                MonoDurationPill(event.estimatedMinutes)
                if (!event.isCompleted) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (visuals.designStyle == DesignStyle.ELLIE_EDITORIAL) visuals.inkPillColor else visuals.bentoBlueColor,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onStartFocus)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Focus", tint = if (visuals.designStyle == DesignStyle.ELLIE_EDITORIAL) visuals.onInkPillColor else Color.White, modifier = Modifier.size(12.dp))
                            Text("Focus", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (visuals.designStyle == DesignStyle.ELLIE_EDITORIAL) visuals.onInkPillColor else Color.White)
                        }
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Modifica", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onAddToDeviceCalendar, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Event, contentDescription = "Aggiungi al calendario Android", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Elimina", modifier = Modifier.size(18.dp))
                }
                if (event.type.isGradable && event.convertedGradeOrExamId == null) {
                    OutlinedButton(
                        onClick = onConvert,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Converti in voto", maxLines = 1)
                    }
                }
            }
            if (event.convertedGradeOrExamId != null) {
                Text(
                    "✓ Già convertito in voto",
                    style = MaterialTheme.typography.labelSmall,
                    color = visuals.successColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun WeeklyTimetableGrid(
    slots: List<TimetableSlotEntity>,
    subjectMap: Map<String, com.valutami.app.data.local.entities.SubjectEntity>,
    isEditorial: Boolean,
    onSlotClick: (TimetableSlotEntity) -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val hasSaturday = slots.any { it.dayOfWeek == 6 }
    val days = if (hasSaturday) (1..6).toList() else (1..5).toList()
    val minHour = (slots.minOfOrNull { it.startMinuteOfDay / 60 } ?: 8).coerceAtMost(8)
    val maxHour = (slots.maxOfOrNull { (it.endMinuteOfDay + 59) / 60 } ?: 14).coerceAtLeast(13).coerceAtMost(20)
    val hours = (minHour..maxHour).toList()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(38.dp))
                days.forEach { d ->
                    Text(
                        text = italianDayName(d, short = true),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            hours.forEach { hour ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = String.format(Locale.ITALY, "%02d", hour),
                        modifier = Modifier.width(34.dp),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    days.forEach { d ->
                        val slot = slots.firstOrNull {
                            it.dayOfWeek == d && it.startMinuteOfDay / 60 <= hour && it.endMinuteOfDay > hour * 60
                        }
                        if (slot != null) {
                            val isFirstHour = slot.startMinuteOfDay / 60 == hour
                            val isLastHour = (slot.endMinuteOfDay - 1) / 60 == hour
                            val blockShape = RoundedCornerShape(
                                topStart = if (isFirstHour) 8.dp else 2.dp,
                                topEnd = if (isFirstHour) 8.dp else 2.dp,
                                bottomStart = if (isLastHour) 8.dp else 2.dp,
                                bottomEnd = if (isLastHour) 8.dp else 2.dp
                            )
                            val sub = subjectMap[slot.subjectId]
                            val baseColor = parseHexColor(sub?.colorHex ?: "#3344A8")
                            val bg = if (isEditorial) baseColor.copy(alpha = if (visuals.isDark) 0.30f else 0.14f) else baseColor
                            val fg = if (isEditorial) { if (visuals.isDark) Color.White else baseColor } else Color.White
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (isLastHour) 44.dp else 48.dp)
                                    .clip(blockShape)
                                    .background(bg)
                                    .border(
                                        width = if (isEditorial) 1.dp else 0.dp,
                                        color = if (isEditorial) baseColor.copy(alpha = 0.42f) else Color.Transparent,
                                        shape = blockShape
                                    )
                                    .clickable { onSlotClick(slot) }
                                    .padding(horizontal = 3.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isFirstHour) {
                                    val durationHours = ((slot.endMinuteOfDay - slot.startMinuteOfDay) / 60f)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = sub?.shortCode ?: sub?.name?.take(4) ?: "Lez",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                        val subText = buildString {
                                            if (slot.room.isNotBlank()) append(slot.room.take(6))
                                            if (durationHours >= 1.5f) {
                                                if (isNotEmpty()) append("•")
                                                append("${durationHours.toInt()}h")
                                            }
                                        }
                                        if (subText.isNotBlank()) {
                                            Text(
                                                text = subText,
                                                fontSize = 8.sp,
                                                color = fg.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Clip
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(16.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(fg.copy(alpha = 0.35f))
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                            )
                        }
                    }
                }
            }
            Text(
                text = if (slots.isEmpty()) "Nessuna lezione in orario • Tocca + per aggiungere"
                else "Tocca una lezione per modificarla o eliminarla",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}

