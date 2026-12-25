package com.valutami.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.AnimatedCircularGauge
import com.valutami.app.ui.components.CareerSwitcherChip
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.formatAvg
import com.valutami.app.ui.components.formatDayMonth
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.theme.parseHexColor
import androidx.compose.animation.animateContentSize
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onNavigateTab: (Int) -> Unit
) {
    val career = uiState.activeCareer ?: return
    val today = remember { LocalDate.now() }
    val nowMinutes = remember { LocalTime.now().let { it.hour * 60 + it.minute } }
    val weeksSinceA = ChronoUnit.WEEKS.between(
        LocalDate.ofEpochDay(uiState.preferences.weekAReferenceMondayEpochDay),
        today
    )
    val isWeekA = Math.floorMod(weeksSinceA, 2L) == 0L
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }

    var showAddGradeDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var eventToConvert by remember { mutableStateOf<AgendaEventEntity?>(null) }

    val schoolSummary = remember(career, uiState.subjects, uiState.schoolGrades) {
        if (career.type == CareerType.SCUOLA) {
            SchoolPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.schoolGrades)
        } else null
    }
    val uniSummary = remember(career, uiState.subjects, uiState.universityExams, uiState.partialExams) {
        if (career.type == CareerType.UNIVERSITA) {
            UniversityPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.universityExams, uiState.partialExams)
        } else null
    }
    val schoolAttendance = remember(career, uiState.attendanceRecords, uiState.subjects) {
        if (career.type == CareerType.SCUOLA) {
            AttendanceCalculator.computeSchoolSummary(uiState.attendanceRecords, uiState.subjects)
        } else null
    }

    val todayLessons = remember(uiState.timetableSlots, isWeekA, today) {
        uiState.timetableSlots.filter {
            it.dayOfWeek == today.dayOfWeek.value &&
                (it.weekPattern == WeekPattern.EVERY_WEEK ||
                    (isWeekA && it.weekPattern == WeekPattern.WEEK_A) ||
                    (!isWeekA && it.weekPattern == WeekPattern.WEEK_B))
        }.sortedBy { it.startMinuteOfDay }
    }

    val upcomingEvents = remember(uiState.agendaEvents, today) {
        uiState.agendaEvents.filter {
            !it.isCompleted && it.dateEpochDay in today.toEpochDay()..today.plusDays(7).toEpochDay()
        }.sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay ?: 0 }))
    }

    val pendingConversions = remember(uiState.agendaEvents, today) {
        uiState.agendaEvents.filter {
            it.type.isGradable && it.dateEpochDay <= today.toEpochDay() && it.convertedGradeOrExamId == null
        }.sortedByDescending { it.dateEpochDay }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (uiState.subjects.isNotEmpty()) showAddGradeDialog = true else showAddEventDialog = true
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CareerSwitcherChip(
                        careers = uiState.careers,
                        activeCareer = career,
                        onSelectCareer = { vm.selectCareer(it) },
                        onAddCareer = { onNavigateTab(4) },
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isWeekA) "Sett. A" else "Sett. B",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Hero KPI card with AnimatedCircularGauge
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .clickable { onNavigateTab(3) }
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (career.type == CareerType.SCUOLA && schoolSummary != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCircularGauge(
                                    progress = ((schoolSummary.overallAverage ?: 0.0) / 10.0).toFloat(),
                                    centerLabel = formatAvg(schoolSummary.overallAverage),
                                    subLabel = "su 10",
                                    accentColor = if ((schoolSummary.overallAverage ?: 6.0) >= career.passingGrade) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    sizeDp = 96
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                                    Text("Media scolastica generale", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (schoolSummary.insufficientSubjectsCount == 0) "Tutte sufficienti" else "${schoolSummary.insufficientSubjectsCount} insufficienti",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (schoolSummary.insufficientSubjectsCount == 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                                    )
                                    Text("${uiState.subjects.size} materie • ${uiState.agendas.size} agende", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    schoolSummary.creditEstimate?.let {
                                        Text("Crediti MIM: ${it.minCredits}–${it.maxCredits} pt", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        } else if (uniSummary != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCircularGauge(
                                    progress = (uniSummary.earnedCfu.toFloat() / career.totalTargetCfu.coerceAtLeast(1)),
                                    centerLabel = formatAvg(uniSummary.weightedAverage),
                                    subLabel = "media",
                                    sizeDp = 96
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                                    Text("Media ponderata CFU", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "Laurea: ${uniSummary.projectedDegreeGrade?.let { String.format(Locale.ITALY, "%.1f/110", it) } ?: "—"}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("CFU: ${uniSummary.earnedCfu} / ${career.totalTargetCfu}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${uiState.subjects.size} corsi • ${uiState.agendas.size} agende", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { showAddGradeDialog = true }, enabled = uiState.subjects.isNotEmpty()) {
                                Icon(Icons.Default.Grade, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (career.type == CareerType.SCUOLA) "Nuovo voto" else "Registra esame")
                            }
                            OutlinedButton(onClick = { showAddEventDialog = true }) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Impegno")
                            }
                        }
                    }
                }
            }

            // Past events waiting to be converted into grades
            if (pendingConversions.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text("Com'è andata? Da convertire in voto", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                            pendingConversions.take(2).forEach { ev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text("${formatDayMonth(ev.dateEpochDay)} • ${subjectMap[ev.subjectId]?.name ?: ev.type.labelIt}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Button(onClick = { eventToConvert = ev }) {
                                        Text("Inserisci voto")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Attendance warning banner (School)
            if (schoolAttendance != null && (schoolAttendance.unjustifiedCount > 0 || schoolAttendance.subjectsNearLimit.isNotEmpty())) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateTab(2) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = buildString {
                                    if (schoolAttendance.unjustifiedCount > 0) append("${schoolAttendance.unjustifiedCount} assenze/ritardi da giustificare")
                                    if (schoolAttendance.subjectsNearLimit.isNotEmpty()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Soglia vicina in ${schoolAttendance.subjectsNearLimit.joinToString { it.shortCode }}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Today's lessons
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Lezioni di oggi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Vedi orario", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onNavigateTab(1) })
                }
            }
            if (todayLessons.isEmpty()) {
                item {
                    EmptyStateCard("Giornata libera!", "Nessuna lezione programmata oggi per questa carriera.")
                }
            } else {
                items(todayLessons, key = { it.id }) { slot ->
                    val sub = subjectMap[slot.subjectId]
                    val isNow = nowMinutes in slot.startMinuteOfDay..slot.endMinuteOfDay
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isNow) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(54.dp)) {
                                Text(formatMinutes(slot.startMinuteOfDay), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(formatMinutes(slot.endMinuteOfDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SubjectDot(parseHexColor(sub?.colorHex ?: "#3949AB"), sizeDp = 10)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sub?.name ?: "Lezione", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val details = listOf(slot.room, slot.building, sub?.teacherName.orEmpty()).filter { it.isNotBlank() }.joinToString(" • ")
                                if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isNow) {
                                Text("IN CORSO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }

            // Upcoming 7 days events
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Prossimi 7 giorni", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Apri agenda", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onNavigateTab(1) })
                }
            }
            if (upcomingEvents.isEmpty()) {
                item {
                    EmptyStateCard("Tutto tranquillo", "Nessuna verifica, interrogazione o esame nei prossimi 7 giorni.")
                }
            } else {
                items(upcomingEvents, key = { it.id }) { ev ->
                    val sub = subjectMap[ev.subjectId]
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SubjectDot(parseHexColor(sub?.colorHex ?: "#00897B"), sizeDp = 12)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${formatDayMonth(ev.dateEpochDay)} • ${ev.type.labelIt}" + (sub?.let { " • ${it.name}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (ev.type.isGradable) {
                                OutlinedButton(onClick = { eventToConvert = ev }) {
                                    Text("Voto")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGradeDialog && uiState.subjects.isNotEmpty()) {
        if (career.type == CareerType.SCUOLA) {
            AddSchoolGradeDialog(
                career = career,
                subjects = uiState.subjects,
                periods = uiState.periods,
                onDismiss = { showAddGradeDialog = false },
                onSave = { subjectId, periodId, numeric, label, category, weight, countsInAvg, dateEpochDay, topic, notes ->
                    vm.saveSchoolGrade(
                        com.valutami.app.data.local.entities.SchoolGradeEntity(
                            id = java.util.UUID.randomUUID().toString(),
                            careerId = career.id,
                            subjectId = subjectId,
                            periodId = periodId,
                            numericValue = numeric,
                            displayLabel = label,
                            category = category,
                            weightPercent = weight,
                            countsInAverage = countsInAvg,
                            dateEpochDay = dateEpochDay,
                            topic = topic,
                            notes = notes
                        )
                    )
                    showAddGradeDialog = false
                }
            )
        } else {
            AddUniversityExamDialog(
                subjects = uiState.subjects,
                periods = uiState.periods,
                onDismiss = { showAddGradeDialog = false },
                onSave = { exam ->
                    vm.saveUniversityExam(exam)
                    showAddGradeDialog = false
                }
            )
        }
    }

    if (showAddEventDialog) {
        AddAgendaEventDialog(
            careerId = career.id,
            subjects = uiState.subjects,
            agendas = uiState.agendas,
            onDismiss = { showAddEventDialog = false },
            onSave = { ev ->
                vm.saveAgendaEvent(ev)
                showAddEventDialog = false
            }
        )
    }

    eventToConvert?.let { ev ->
        if (career.type == CareerType.SCUOLA && uiState.subjects.isNotEmpty()) {
            AddSchoolGradeDialog(
                career = career,
                subjects = uiState.subjects,
                periods = uiState.periods,
                initialSubjectId = ev.subjectId,
                initialTopic = ev.title,
                initialCategory = when (ev.type) {
                    com.valutami.app.data.local.entities.AgendaEventType.INTERROGAZIONE -> GradeCategory.ORALE
                    com.valutami.app.data.local.entities.AgendaEventType.PRATICO -> GradeCategory.PRATICO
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
