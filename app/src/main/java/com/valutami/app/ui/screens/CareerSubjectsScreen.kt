package com.valutami.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.AnimatedCircularGauge
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.GradeBadge
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.formatAvg
import com.valutami.app.ui.components.formatShortDate
import com.valutami.app.ui.theme.SubjectColorPalette
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

@Composable
fun CareerSubjectsScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel
) {
    val career = uiState.activeCareer ?: return
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }
    var sectionMode by remember { mutableIntStateOf(0) } // 0 = Materie, 1 = Assenze/Frequenza
    var selectedPeriodId by remember { mutableStateOf<String?>(null) }
    var showAddSubject by remember { mutableStateOf(false) }
    var showAddAttendance by remember { mutableStateOf(false) }

    val selectedSubject = uiState.subjects.firstOrNull { it.id == selectedSubjectId }
    AnimatedContent(
        targetState = selectedSubject,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "subjectMasterDetail"
    ) { activeSub ->
        if (activeSub != null) {
            SubjectDetailView(
                subject = activeSub,
                uiState = uiState,
                vm = vm,
                onBack = { selectedSubjectId = null }
            )
        } else {
            Scaffold(
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { if (sectionMode == 0) showAddSubject = true else showAddAttendance = true }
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
                            text = if (career.type == CareerType.SCUOLA) "Materie e Voti" else "Corsi ed Esami",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = { showAddSubject = true }) {
                            Text(if (career.type == CareerType.SCUOLA) "+ Materia" else "+ Corso")
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val labels = listOf(if (career.type == CareerType.SCUOLA) "Materie" else "Corsi & Esami", "Assenze / Presenze")
                        labels.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = sectionMode == idx,
                                onClick = { sectionMode = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, labels.size)
                            ) { Text(label) }
                        }
                    }

            if (sectionMode == 0) {
                if (uiState.periods.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedPeriodId == null, onClick = { selectedPeriodId = null }, label = { Text("Tutti") })
                        uiState.periods.forEach { p ->
                            FilterChip(selected = selectedPeriodId == p.id, onClick = { selectedPeriodId = p.id }, label = { Text(p.name) })
                        }
                    }
                }

                val filteredSubjects = if (career.type == CareerType.UNIVERSITA && selectedPeriodId != null) {
                    uiState.subjects.filter { it.periodId == selectedPeriodId }
                } else uiState.subjects

                if (filteredSubjects.isEmpty()) {
                    EmptyStateCard("Nessuna materia", "Tocca + per aggiungere la tua prima materia o insegnamento.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        items(filteredSubjects, key = { it.id }) { sub ->
                            if (career.type == CareerType.SCUOLA) {
                                val stats = SchoolPerformanceCalculator.computeSubjectStats(career, sub, uiState.schoolGrades, selectedPeriodId)
                                val avg = stats.overallAverage
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().clickable { selectedSubjectId = sub.id }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SubjectDot(parseHexColor(sub.colorHex), 14)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${stats.gradeCount} voti • Obiettivo ${String.format(Locale.ITALY, "%.1f", sub.targetGrade)}" +
                                                    if (sub.teacherName.isNotBlank()) " • ${sub.teacherName}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            LinearProgressIndicator(
                                                progress = { ((avg ?: 0.0) / 10.0).toFloat().coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth().height(6.dp)
                                            )
                                        }
                                        GradeBadge(
                                            label = formatAvg(avg),
                                            isPassing = avg == null || avg >= career.passingGrade
                                        )
                                    }
                                }
                            } else {
                                val exam = uiState.universityExams.firstOrNull { it.subjectId == sub.id }
                                val partials = if (exam != null) uiState.partialExams.filter { it.examId == exam.id } else emptyList()
                                val proposal = UniversityPerformanceCalculator.computePartialProposal(partials)
                                val badgeLabel = when {
                                    exam == null -> "Da fare"
                                    exam.status == ExamStatus.PIANIFICATO -> "Pian."
                                    exam.status == ExamStatus.IN_CORSO_PARZIALI -> proposal.roundedGrade?.let { "~$it" } ?: "Parz."
                                    exam.isIdoneita -> "Idoneo"
                                    exam.grade != null && exam.isLode -> "${exam.grade}L"
                                    exam.grade != null -> exam.grade.toString()
                                    else -> "—"
                                }
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().clickable { selectedSubjectId = sub.id }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SubjectDot(parseHexColor(sub.colorHex), 14)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${sub.cfu} CFU • ${exam?.status?.labelIt ?: "Da pianificare"}" +
                                                    if (!sub.countsInAverage) " • Fuori media" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        GradeBadge(
                                            label = badgeLabel,
                                            isPassing = true,
                                            isLode = exam?.isLode == true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Attendance & Frequency tab
                val schoolSummary = if (career.type == CareerType.SCUOLA) {
                    AttendanceCalculator.computeSchoolSummary(uiState.attendanceRecords, uiState.subjects)
                } else null
                val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    if (schoolSummary != null) {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${String.format(Locale.ITALY, "%.1f", schoolSummary.totalAbsenceHours)}h", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text("Assenze", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(schoolSummary.totalDelays.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text("Ritardi", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            schoolSummary.unjustifiedCount.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (schoolSummary.unjustifiedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                        )
                                        Text("Da giust.", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    } else {
                        items(uiState.subjects, key = { "freq_${it.id}" }) { sub ->
                            val st = AttendanceCalculator.computeSubjectStats(sub, uiState.attendanceRecords, isUniversity = true)
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(sub.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            st.attendancePercent?.let { "${String.format(Locale.ITALY, "%.0f", it)}%" } ?: "N/D",
                                            fontWeight = FontWeight.Bold,
                                            color = if (st.isBelowThreshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text("Soglia minima: ${sub.minAttendancePercent}% • Presenze: ${st.presentHours}h • Assenze: ${st.absenceHours}h", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    st.attendancePercent?.let { pct ->
                                        LinearProgressIndicator(progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Storico presenze e assenze", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    if (uiState.attendanceRecords.isEmpty()) {
                        item { EmptyStateCard("Nessuna registrazione", "Tocca + per annotare un'assenza, un ritardo o una presenza.") }
                    } else {
                        items(uiState.attendanceRecords, key = { it.id }) { rec ->
                            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (rec.type != AttendanceType.PRESENZA_LEZIONE) {
                                        Checkbox(checked = rec.isJustified, onCheckedChange = { vm.toggleAttendanceJustified(rec) })
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${rec.type.labelIt} (${String.format(Locale.ITALY, "%.1f", rec.hoursOrSlots)}h)" +
                                                (subjectMap[rec.subjectId]?.let { " • ${it.name}" } ?: ""),
                                            fontWeight = FontWeight.Medium,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            "${formatShortDate(rec.dateEpochDay)}" +
                                                (if (rec.type != AttendanceType.PRESENZA_LEZIONE) if (rec.isJustified) " • Giustificata" else " • Da giustificare" else "") +
                                                if (rec.notes.isNotBlank()) " • ${rec.notes}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { vm.deleteAttendance(rec.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Elimina")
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

    if (showAddSubject) {
        AddSubjectDialog(
            careerId = career.id,
            isUniversity = career.type == CareerType.UNIVERSITA,
            periods = uiState.periods,
            onDismiss = { showAddSubject = false },
            onSave = { sub ->
                vm.saveSubject(sub)
                showAddSubject = false
            }
        )
    }

    if (showAddAttendance) {
        AddAttendanceDialog(
            careerId = career.id,
            isUniversity = career.type == CareerType.UNIVERSITA,
            subjects = uiState.subjects,
            onDismiss = { showAddAttendance = false },
            onSave = { rec ->
                vm.saveAttendance(rec)
                showAddAttendance = false
            }
        )
    }
}

@Composable
private fun SubjectDetailView(
    subject: SubjectEntity,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onBack: () -> Unit
) {
    val career = uiState.activeCareer ?: return
    var showAddGrade by remember { mutableStateOf(false) }
    var showAddPartial by remember { mutableStateOf(false) }
    var showAddExam by remember { mutableStateOf(false) }
    var showEditSubject by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var newTopicText by remember { mutableStateOf("") }

    val subjectGrades = uiState.schoolGrades.filter { it.subjectId == subject.id }.sortedByDescending { it.dateEpochDay }
    val exam = uiState.universityExams.firstOrNull { it.subjectId == subject.id }
    val partials = if (exam != null) uiState.partialExams.filter { it.examId == exam.id } else emptyList()
    val syllabusItems = remember(subject.syllabusNotes) {
        subject.syllabusNotes.lines().filter { it.isNotBlank() }.map { line ->
            val parts = line.split("|", limit = 2)
            if (parts.size == 2) (parts[0] == "1") to parts[1] else false to line
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (career.type == CareerType.SCUOLA) showAddGrade = true else showAddExam = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                    SubjectDot(parseHexColor(subject.colorHex), 14)
                    Spacer(Modifier.width(8.dp))
                    Text(subject.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showEditSubject = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Modifica dettagli")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Elimina materia")
                    }
                }
            }

            // Interactive Syllabus / Topics Checklist
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val doneCnt = syllabusItems.count { it.first }
                        Text("Programma e argomenti ($doneCnt/${syllabusItems.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        syllabusItems.forEachIndexed { idx, (done, text) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    val updated = syllabusItems.toMutableList()
                                    updated[idx] = !done to text
                                    vm.saveSubject(subject.copy(syllabusNotes = updated.joinToString("\n") { (d, t) -> "${if (d) "1" else "0"}|$t" }))
                                }
                            ) {
                                Checkbox(checked = done, onCheckedChange = {
                                    val updated = syllabusItems.toMutableList()
                                    updated[idx] = it to text
                                    vm.saveSubject(subject.copy(syllabusNotes = updated.joinToString("\n") { (d, t) -> "${if (d) "1" else "0"}|$t" }))
                                })
                                Text(text, textDecoration = if (done) TextDecoration.LineThrough else null, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newTopicText,
                                onValueChange = { newTopicText = it },
                                label = { Text("Nuovo argomento") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(enabled = newTopicText.isNotBlank(), onClick = {
                                val updated = syllabusItems + (false to newTopicText.trim())
                                vm.saveSubject(subject.copy(syllabusNotes = updated.joinToString("\n") { (d, t) -> "${if (d) "1" else "0"}|$t" }))
                                newTopicText = ""
                            }) { Text("+") }
                        }
                    }
                }
            }

            if (career.type == CareerType.SCUOLA) {
                val stats = SchoolPerformanceCalculator.computeSubjectStats(career, subject, uiState.schoolGrades)
                item {
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                AnimatedCircularGauge(
                                    progress = ((stats.overallAverage ?: 0.0) / 10.0).toFloat(),
                                    centerLabel = formatAvg(stats.overallAverage),
                                    subLabel = "media",
                                    accentColor = parseHexColor(subject.colorHex),
                                    sizeDp = 78,
                                    strokeDp = 7f
                                )
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (subject.teacherName.isNotBlank()) Text(subject.teacherName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    val loc = listOf(subject.defaultRoom, subject.building).filter { it.isNotBlank() }.joinToString(" • ")
                                    if (loc.isNotBlank()) Text(loc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (subject.teacherEmail.isNotBlank()) Text(subject.teacherEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Scritto: ${formatAvg(stats.writtenAverage)}", style = MaterialTheme.typography.bodySmall)
                                Text("Orale: ${formatAvg(stats.oralAverage)}", style = MaterialTheme.typography.bodySmall)
                                Text("Pratico: ${formatAvg(stats.practicalAverage)}", style = MaterialTheme.typography.bodySmall)
                            }
                            val req = SchoolPerformanceCalculator.calculateRequiredGrade(stats.weightedSum, stats.totalWeight, subject.targetGrade)
                            Text("Per obiettivo ${String.format(Locale.ITALY, "%.1f", subject.targetGrade)}: ${req.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item { Text("Valutazioni (${subjectGrades.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (subjectGrades.isEmpty()) {
                    item { EmptyStateCard("Nessun voto", "Tocca + per inserire il primo voto di ${subject.name}.") }
                } else {
                    items(subjectGrades, key = { it.id }) { g ->
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                GradeBadge(g.displayLabel, isPassing = g.numericValue >= career.passingGrade)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.topic.ifBlank { g.category.labelIt }, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${formatShortDate(g.dateEpochDay)} • ${g.category.labelIt} • Peso ${g.weightPercent.toInt()}%" +
                                            if (!g.countsInAverage) " • Non fa media" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { vm.deleteSchoolGrade(g.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina voto")
                                }
                            }
                        }
                    }
                }
            } else {
                // University Course Detail + Partial Exams
                val proposal = UniversityPerformanceCalculator.computePartialProposal(partials)
                item {
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${subject.cfu} CFU • Obiettivo ${subject.targetGrade.toInt()}/30", style = MaterialTheme.typography.bodyMedium)
                            Text("Stato: ${exam?.status?.labelIt ?: "Da pianificare"}", fontWeight = FontWeight.SemiBold)
                            if (exam?.status == ExamStatus.SUPERATO) {
                                Text(
                                    "Esito: " + when {
                                        exam.isIdoneita -> "Idoneo"
                                        exam.isLode -> "30 e Lode"
                                        else -> "${exam.grade}/30"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showAddExam = true }) { Text(if (exam == null) "Registra esame" else "Modifica esame") }
                                if (exam != null) {
                                    OutlinedButton(onClick = { showAddPartial = true }) { Text("+ Prova parziale") }
                                }
                            }
                        }
                    }
                }

                if (partials.isNotEmpty() || exam?.status == ExamStatus.IN_CORSO_PARZIALI) {
                    item {
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Prove parziali / Esoneri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Media parziali: ${formatAvg(proposal.average)} • Voto proposto: ${proposal.roundedGrade ?: "—"} (peso totale ${proposal.totalWeightPercent.toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (proposal.remainingWeightPercent > 0.0) {
                                    UniversityPerformanceCalculator.requiredScoreForRemainingPartial(partials, subject.targetGrade)?.let { req ->
                                        Text(
                                            "Per ${subject.targetGrade.toInt()} ti serve ${String.format(Locale.ITALY, "%.1f", req)} nel restante ${proposal.remainingWeightPercent.toInt()}%.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items(partials, key = { it.id }) { pe ->
                        Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pe.title, fontWeight = FontWeight.Medium)
                                    Text("Voto: ${String.format(Locale.ITALY, "%.1f", pe.score)} • Peso ${pe.weightPercent.toInt()}% • ${formatShortDate(pe.dateEpochDay)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { vm.deletePartialExam(pe.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina parziale")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGrade) {
        AddSchoolGradeDialog(
            career = career,
            subjects = listOf(subject),
            periods = uiState.periods,
            initialSubjectId = subject.id,
            onDismiss = { showAddGrade = false },
            onSave = { subjectId, periodId, numeric, label, category, weight, countsInAvg, dateEpochDay, topic, notes ->
                vm.saveSchoolGrade(
                    SchoolGradeEntity(
                        id = UUID.randomUUID().toString(),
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
                showAddGrade = false
            }
        )
    }

    if (showAddExam) {
        AddUniversityExamDialog(
            subjects = listOf(subject),
            periods = uiState.periods,
            initialSubjectId = subject.id,
            existingExam = exam,
            onDismiss = { showAddExam = false },
            onSave = { updated ->
                vm.saveUniversityExam(updated)
                showAddExam = false
            }
        )
    }

    if (showAddPartial && exam != null) {
        var title by remember { mutableStateOf("${partials.size + 1}° Esonero") }
        var scoreText by remember { mutableStateOf("27") }
        var weightText by remember { mutableStateOf("50") }
        AlertDialog(
            onDismissRequest = { showAddPartial = false },
            title = { Text("Nuova Prova Parziale") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titolo") }, singleLine = true)
                    OutlinedTextField(value = scoreText, onValueChange = { scoreText = it }, label = { Text("Voto (0–30)") }, singleLine = true)
                    OutlinedTextField(value = weightText, onValueChange = { weightText = it }, label = { Text("Peso %") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val s = scoreText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 30.0) ?: 24.0
                    val w = weightText.replace(",", ".").toDoubleOrNull()?.coerceIn(1.0, 100.0) ?: 50.0
                    vm.savePartialExam(
                        PartialExamEntity(
                            id = UUID.randomUUID().toString(),
                            careerId = career.id,
                            examId = exam.id,
                            title = title.trim().ifBlank { "Prova parziale" },
                            score = s,
                            weightPercent = w,
                            dateEpochDay = LocalDate.now().toEpochDay()
                        )
                    )
                    showAddPartial = false
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showAddPartial = false }) { Text("Annulla") } }
        )
    }

    if (showEditSubject) {
        AddSubjectDialog(
            careerId = career.id,
            isUniversity = career.type == CareerType.UNIVERSITA,
            periods = uiState.periods,
            existing = subject,
            onDismiss = { showEditSubject = false },
            onSave = { updated ->
                vm.saveSubject(updated)
                showEditSubject = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminare ${subject.name}?") },
            text = { Text("Verranno rimossi anche i voti, esami e lezioni collegati a questa materia.") },
            confirmButton = {
                Button(onClick = {
                    vm.deleteSubject(subject.id)
                    showDeleteConfirm = false
                    onBack()
                }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Annulla") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSubjectDialog(
    careerId: String,
    isUniversity: Boolean,
    periods: List<com.valutami.app.data.local.entities.AcademicPeriodEntity>,
    existing: SubjectEntity? = null,
    onDismiss: () -> Unit,
    onSave: (SubjectEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var teacher by remember { mutableStateOf(existing?.teacherName.orEmpty()) }
    var teacherEmail by remember { mutableStateOf(existing?.teacherEmail.orEmpty()) }
    var room by remember { mutableStateOf(existing?.defaultRoom.orEmpty()) }
    var building by remember { mutableStateOf(existing?.building.orEmpty()) }
    var target by remember { mutableStateOf(existing?.targetGrade?.toString() ?: if (isUniversity) "27" else "7.5") }
    var cfu by remember { mutableStateOf((existing?.cfu ?: 6).toString()) }
    var countsInAvg by remember { mutableStateOf(existing?.countsInAverage ?: true) }
    var selectedColor by remember { mutableStateOf(existing?.colorHex ?: SubjectColorPalette.first()) }
    var selectedPeriodId by remember { mutableStateOf(existing?.periodId ?: periods.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> if (isUniversity) "Modifica Corso" else "Modifica Materia"
                    isUniversity -> "Nuovo Corso / Insegnamento"
                    else -> "Nuova Materia"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("Docente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacherEmail, onValueChange = { teacherEmail = it }, label = { Text("Email docente (opzionale)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Aula") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = building, onValueChange = { building = it }, label = { Text("Edificio / Ala") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Voto obiettivo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (isUniversity) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = cfu, onValueChange = { cfu = it }, label = { Text("CFU") }, singleLine = true, modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Fa media", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = countsInAvg, onCheckedChange = { countsInAvg = it })
                        }
                    }
                    if (periods.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            periods.forEach { p ->
                                FilterChip(selected = selectedPeriodId == p.id, onClick = { selectedPeriodId = p.id }, label = { Text(p.name) })
                            }
                        }
                    }
                }
                Text("Colore materia", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectColorPalette.take(8).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(if (selectedColor == hex) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                onSave(
                    (existing ?: SubjectEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = careerId,
                        name = name.trim(),
                        shortCode = name.trim().take(3).uppercase(),
                        colorHex = selectedColor
                    )).copy(
                        periodId = selectedPeriodId.takeIf { isUniversity },
                        name = name.trim(),
                        shortCode = name.trim().take(3).uppercase(),
                        colorHex = selectedColor,
                        teacherName = teacher.trim(),
                        teacherEmail = teacherEmail.trim(),
                        defaultRoom = room.trim(),
                        building = building.trim(),
                        targetGrade = target.replace(",", ".").toDoubleOrNull() ?: if (isUniversity) 27.0 else 7.0,
                        cfu = cfu.toIntOrNull()?.coerceIn(1, 60) ?: 6,
                        countsInAverage = countsInAvg
                    )
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun AddAttendanceDialog(
    careerId: String,
    isUniversity: Boolean,
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecordEntity) -> Unit
) {
    var type by remember { mutableStateOf(if (isUniversity) AttendanceType.PRESENZA_LEZIONE else AttendanceType.ASSENZA) }
    var subjectId by remember { mutableStateOf(subjects.firstOrNull()?.id) }
    var hoursText by remember { mutableStateOf(if (isUniversity) "2" else "1") }
    var justified by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuova Registrazione") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttendanceType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                    }
                }
                if (subjects.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = subjectId == null, onClick = { subjectId = null }, label = { Text("Generale") })
                        subjects.forEach { s ->
                            FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.name) })
                        }
                    }
                }
                OutlinedTextField(value = hoursText, onValueChange = { hoursText = it }, label = { Text("Ore / moduli") }, singleLine = true)
                if (type != AttendanceType.PRESENZA_LEZIONE) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Giustificata")
                        Switch(checked = justified, onCheckedChange = { justified = it })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") })
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    AttendanceRecordEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = careerId,
                        subjectId = subjectId,
                        dateEpochDay = LocalDate.now().toEpochDay(),
                        type = type,
                        hoursOrSlots = hoursText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.25, 24.0) ?: 1.0,
                        isJustified = justified || type == AttendanceType.PRESENZA_LEZIONE,
                        notes = notes.trim()
                    )
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
