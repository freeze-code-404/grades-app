package com.valutami.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AgendaBoardEntity
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.UniversityExamEntity
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.domain.calculator.GradeModifierParser
import com.valutami.app.domain.calculator.parseFiniteDouble
import com.valutami.app.domain.calculator.parsePositiveFiniteDouble
import com.valutami.app.system.ExactAlarmScheduler
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.components.italianDayName
import com.valutami.app.ui.theme.SubjectColorPalette
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSchoolGradeDialog(
    career: CareerEntity,
    subjects: List<SubjectEntity>,
    periods: List<AcademicPeriodEntity>,
    initialSubjectId: String? = null,
    initialTopic: String = "",
    initialCategory: GradeCategory = GradeCategory.SCRITTO,
    initialDateEpochDay: Long = LocalDate.now().toEpochDay(),
    existingGrade: SchoolGradeEntity? = null,
    titleText: String = if (existingGrade != null) "Modifica Voto" else "Nuovo Voto",
    onDismiss: () -> Unit,
    onSave: (subjectId: String, periodId: String, numeric: Double, label: String, category: GradeCategory, weight: Double, countsInAvg: Boolean, dateEpochDay: Long, topic: String, notes: String) -> Unit
) {
    var selectedSubjectId by remember { mutableStateOf(existingGrade?.subjectId ?: initialSubjectId ?: subjects.firstOrNull()?.id.orEmpty()) }
    var selectedPeriodId by remember { mutableStateOf(existingGrade?.periodId ?: periods.firstOrNull()?.id.orEmpty()) }
    var gradeInput by remember { mutableStateOf(existingGrade?.displayLabel ?: "7+") }
    var category by remember { mutableStateOf(existingGrade?.category ?: initialCategory) }
    var weightInput by remember { mutableStateOf(existingGrade?.weightPercent?.toInt()?.toString() ?: "100") }
    var countsInAverage by remember { mutableStateOf(existingGrade?.countsInAverage ?: true) }
    var topic by remember { mutableStateOf(existingGrade?.topic ?: initialTopic) }
    var notes by remember { mutableStateOf(existingGrade?.notes.orEmpty()) }
    var dateText by remember {
        mutableStateOf(
            LocalDate.ofEpochDay(existingGrade?.dateEpochDay ?: initialDateEpochDay)
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        )
    }

    val parsedValue = GradeModifierParser.parse(gradeInput, career.plusModifier, career.minusModifier, career.halfModifier)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleText, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (subjects.size > 1) {
                    Text("Materia", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.forEach { s ->
                            FilterChip(selected = s.id == selectedSubjectId, onClick = { selectedSubjectId = s.id }, label = { Text(s.name) })
                        }
                    }
                }
                if (periods.isNotEmpty()) {
                    Text("Periodo", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        periods.forEach { p ->
                            FilterChip(selected = p.id == selectedPeriodId, onClick = { selectedPeriodId = p.id }, label = { Text(p.name) })
                        }
                    }
                }
                OutlinedTextField(
                    value = gradeInput,
                    onValueChange = { gradeInput = it },
                    label = { Text("Voto (es. 7+, 8-, 6½, 7.5)") },
                    isError = parsedValue == null,
                    supportingText = {
                        Text(
                            parsedValue?.let { "Valore calcolato: ${String.format(java.util.Locale.ITALY, "%.2f", it)}" }
                                ?: "Inserisci un voto tra 1 e 10"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                // Quick Italian symbol buttons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("+", "-", "½").forEach { sym ->
                        FilterChip(
                            selected = gradeInput.endsWith(sym),
                            onClick = {
                                val base = gradeInput.trimEnd('+', '-', '½')
                                if (base.isNotEmpty()) gradeInput = "$base$sym"
                            },
                            label = { Text(sym, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (4..10).forEach { v ->
                        FilterChip(selected = gradeInput == v.toString(), onClick = { gradeInput = v.toString() }, label = { Text(v.toString()) })
                    }
                }

                Text("Categoria", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GradeCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelIt) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("Peso %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Data (gg/mm/aaaa)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Fa media", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = countsInAverage, onCheckedChange = { countsInAverage = it })
                }
                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Argomento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note (opzionale)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = parsedValue != null && selectedSubjectId.isNotBlank(),
                onClick = {
                    val valNum = parsedValue ?: return@Button
                    val weight = parsePositiveFiniteDouble(weightInput)?.coerceIn(1.0, 500.0) ?: 100.0
                    val epoch = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy")).toEpochDay() }
                        .getOrDefault(initialDateEpochDay)
                    val label = GradeModifierParser.format(valNum, career.plusModifier, career.minusModifier, career.halfModifier)
                    onSave(selectedSubjectId, selectedPeriodId.ifBlank { "default" }, valNum, label, category, weight, countsInAverage, epoch, topic.trim(), notes.trim())
                }
            ) {
                Text("Salva")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
fun AddUniversityExamDialog(
    subjects: List<SubjectEntity>,
    periods: List<AcademicPeriodEntity>,
    initialSubjectId: String? = null,
    existingExam: UniversityExamEntity? = null,
    titleText: String = "Registra Esame",
    onDismiss: () -> Unit,
    onSave: (UniversityExamEntity) -> Unit
) {
    var subjectId by remember { mutableStateOf(existingExam?.subjectId ?: initialSubjectId ?: subjects.firstOrNull()?.id.orEmpty()) }
    var periodId by remember { mutableStateOf(existingExam?.periodId ?: periods.firstOrNull()?.id) }
    var status by remember { mutableStateOf(existingExam?.status ?: ExamStatus.SUPERATO) }
    var gradeText by remember { mutableStateOf(existingExam?.grade?.toString() ?: "28") }
    var isLode by remember { mutableStateOf(existingExam?.isLode ?: false) }
    var isIdoneita by remember { mutableStateOf(existingExam?.isIdoneita ?: false) }
    var cfuText by remember { mutableStateOf((existingExam?.cfu ?: subjects.firstOrNull { it.id == subjectId }?.cfu ?: 6).toString()) }
    var countsInAverage by remember { mutableStateOf(existingExam?.countsInAverage ?: true) }
    var dateText by remember {
        mutableStateOf(
            (existingExam?.dateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        )
    }
    var notes by remember { mutableStateOf(existingExam?.notes.orEmpty()) }

    val subject = subjects.firstOrNull { it.id == subjectId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleText, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existingExam == null && subjects.size > 1) {
                    Text("Insegnamento", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.forEach { s ->
                            FilterChip(
                                selected = s.id == subjectId,
                                onClick = {
                                    subjectId = s.id
                                    cfuText = s.cfu.toString()
                                },
                                label = { Text(s.name) }
                            )
                        }
                    }
                }
                Text("Stato esame", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExamStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.labelIt) })
                    }
                }
                if (status == ExamStatus.SUPERATO) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Idoneità (senza voto)")
                        Switch(checked = isIdoneita, onCheckedChange = {
                            isIdoneita = it
                            if (it) { isLode = false; countsInAverage = false }
                        })
                    }
                    if (!isIdoneita) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = gradeText,
                                onValueChange = { gradeText = it },
                                label = { Text("Voto (18–30)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = isLode, onCheckedChange = {
                                    isLode = it
                                    if (it) gradeText = "30"
                                })
                                Text("Lode")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Conta nella media")
                            Switch(checked = countsInAverage, onCheckedChange = { countsInAverage = it })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cfuText, onValueChange = { cfuText = it }, label = { Text("CFU") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Data") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = subject != null,
                onClick = {
                    val cfu = cfuText.toIntOrNull()?.coerceIn(1, 60) ?: 6
                    val g = gradeText.toIntOrNull()?.coerceIn(18, 30)
                    val epoch = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy")).toEpochDay() }
                        .getOrNull()
                    onSave(
                        (existingExam ?: UniversityExamEntity(
                            id = UUID.randomUUID().toString(),
                            careerId = subject!!.careerId,
                            subjectId = subject.id
                        )).copy(
                            periodId = periodId,
                            status = status,
                            grade = if (status == ExamStatus.SUPERATO && !isIdoneita) g else null,
                            isLode = status == ExamStatus.SUPERATO && !isIdoneita && isLode && g == 30,
                            isIdoneita = status == ExamStatus.SUPERATO && isIdoneita,
                            cfu = cfu,
                            countsInAverage = if (isIdoneita) false else countsInAverage,
                            dateEpochDay = epoch,
                            notes = notes.trim()
                        )
                    )
                }
            ) {
                Text("Salva")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddAgendaEventDialog(
    careerId: String,
    subjects: List<SubjectEntity>,
    agendas: List<AgendaBoardEntity> = emptyList(),
    initialAgendaId: String? = null,
    initialDateEpochDay: Long = LocalDate.now().toEpochDay(),
    existing: AgendaEventEntity? = null,
    defaultReminderOffsetsCsv: String = "60,1440",
    onDismiss: () -> Unit,
    onSave: (AgendaEventEntity) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: AgendaEventType.VERIFICA) }
    var agendaId by remember { mutableStateOf(existing?.agendaId ?: initialAgendaId ?: agendas.firstOrNull()?.id) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 1) }
    var subjectId by remember { mutableStateOf(existing?.subjectId ?: subjects.firstOrNull()?.id) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var desc by remember { mutableStateOf(existing?.description.orEmpty()) }
    var dateText by remember {
        mutableStateOf(LocalDate.ofEpochDay(existing?.dateEpochDay ?: initialDateEpochDay).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
    }
    var timeText by remember {
        mutableStateOf(existing?.startMinuteOfDay?.let { formatMinutes(it) } ?: "09:00")
    }
    var hasTime by remember { mutableStateOf(existing?.startMinuteOfDay != null) }
    var energyLevel by remember { mutableIntStateOf(existing?.energyLevel ?: 1) }
    var estimatedMinutes by remember { mutableIntStateOf(existing?.estimatedMinutes ?: 45) }
    var selectedOffsets by remember(existing?.id, defaultReminderOffsetsCsv) {
        mutableStateOf(
            ExactAlarmScheduler.parseReminderOffsetsMinutes(
                existing?.reminderOffsetsCsv ?: defaultReminderOffsetsCsv
            ).toSet()
        )
    }
    var urgentCallAlert by remember(existing?.id) { mutableStateOf(existing?.urgentCallAlert ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nuovo Impegno" else "Modifica Impegno", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (agendas.isNotEmpty()) {
                    Text("Agenda", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        agendas.forEach { ag ->
                            FilterChip(selected = agendaId == ag.id, onClick = { agendaId = ag.id }, label = { Text(ag.name) })
                        }
                    }
                }
                Text("Tipo", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AgendaEventType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                    }
                }
                Text("Priorità", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Normale", 1 to "Media", 2 to "Alta").forEach { (pVal, pLabel) ->
                        FilterChip(selected = priority == pVal, onClick = { priority = pVal }, label = { Text(pLabel) })
                    }
                }
                Text("Livello di Energia", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.valutami.app.data.local.entities.EnergyLevel.entries.forEach { e ->
                        FilterChip(
                            selected = energyLevel == e.level,
                            onClick = { energyLevel = e.level },
                            label = { Text("${e.emoji} ${e.labelIt}") }
                        )
                    }
                }
                Text("Durata stimata", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 45, 60, 90, 120).forEach { m ->
                        FilterChip(
                            selected = estimatedMinutes == m,
                            onClick = { estimatedMinutes = m },
                            label = { Text("${m}m") }
                        )
                    }
                }
                if (subjects.isNotEmpty()) {
                    Text("Materia (opzionale)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = subjectId == null, onClick = { subjectId = null }, label = { Text("Nessuna") })
                        subjects.forEach { s ->
                            FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.name) })
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titolo (es. Verifica Derivate)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Data (gg/mm/aaaa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Imposta orario")
                    Switch(checked = hasTime, onCheckedChange = { hasTime = it })
                }
                if (hasTime) {
                    OutlinedTextField(value = timeText, onValueChange = { timeText = it }, label = { Text("Ora inizio (HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Text("Promemoria (max ${ExactAlarmScheduler.MAX_OFFSETS_PER_EVENT})", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExactAlarmScheduler.EVENT_OFFSET_PRESETS.forEach { offset ->
                        val isSelected = offset in selectedOffsets
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedOffsets = if (isSelected) {
                                    selectedOffsets - offset
                                } else if (selectedOffsets.size < ExactAlarmScheduler.MAX_OFFSETS_PER_EVENT) {
                                    selectedOffsets + offset
                                } else {
                                    selectedOffsets
                                }
                            },
                            label = { Text(ExactAlarmScheduler.formatOffsetLabelIt(offset)) }
                        )
                    }
                }
                Text(
                    "Senza orario: riferimento ore 08:00 (sveglia urgente ore 07:30).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Avviso urgente (stile chiamata)")
                        Text(
                            "Schermo intero con suoneria 15 min prima della prova",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = urgentCallAlert, onCheckedChange = { urgentCallAlert = it })
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descrizione / Argomenti") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val epoch = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy")).toEpochDay() }
                        .getOrDefault(initialDateEpochDay)
                    val startMin = if (hasTime) {
                        val parts = timeText.trim().split(":")
                        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
                        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        h * 60 + m
                    } else null
                    val offsetsCsv = ExactAlarmScheduler.formatReminderOffsetsCsv(selectedOffsets)
                    onSave(
                        (existing ?: AgendaEventEntity(
                            id = UUID.randomUUID().toString(),
                            careerId = careerId,
                            type = type,
                            title = title.trim(),
                            dateEpochDay = epoch
                        )).copy(
                            agendaId = agendaId,
                            subjectId = subjectId,
                            type = type,
                            priority = priority,
                            title = title.trim(),
                            description = desc.trim(),
                            dateEpochDay = epoch,
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = startMin?.let { (it + estimatedMinutes).coerceAtMost(23 * 60 + 59) },
                            energyLevel = energyLevel,
                            estimatedMinutes = estimatedMinutes,
                            reminderOffsetsCsv = offsetsCsv,
                            urgentCallAlert = urgentCallAlert
                        )
                    )
                }
            ) {
                Text("Salva")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddAgendaBoardDialog(
    careerId: String,
    existing: AgendaBoardEntity? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (AgendaBoardEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var selectedColor by remember { mutableStateOf(existing?.colorHex ?: SubjectColorPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nuova Agenda" else "Modifica Agenda", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome agenda (es. Maturità, Ripasso)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Descrizione (opzionale)") }, modifier = Modifier.fillMaxWidth())
                Text("Colore identificativo", style = MaterialTheme.typography.labelMedium)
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
                if (existing != null && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Elimina agenda", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                onSave(
                    (existing ?: AgendaBoardEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = careerId,
                        name = name.trim()
                    )).copy(
                        name = name.trim(),
                        description = description.trim(),
                        colorHex = selectedColor
                    )
                )
            }) { Text(if (existing == null) "Crea" else "Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTimetableSlotDialog(
    careerId: String,
    subjects: List<SubjectEntity>,
    initialDayOfWeek: Int = LocalDate.now().dayOfWeek.value,
    existingSlot: TimetableSlotEntity? = null,
    onDismiss: () -> Unit,
    onSave: (TimetableSlotEntity) -> Unit
) {
    var subjectId by remember { mutableStateOf(existingSlot?.subjectId ?: subjects.firstOrNull()?.id.orEmpty()) }
    var dayOfWeek by remember { mutableIntStateOf(existingSlot?.dayOfWeek ?: initialDayOfWeek) }
    var startText by remember { mutableStateOf(existingSlot?.let { formatMinutes(it.startMinuteOfDay) } ?: "08:15") }
    var endText by remember { mutableStateOf(existingSlot?.let { formatMinutes(it.endMinuteOfDay) } ?: "09:15") }
    var pattern by remember { mutableStateOf(existingSlot?.weekPattern ?: WeekPattern.EVERY_WEEK) }
    var room by remember { mutableStateOf(existingSlot?.room ?: subjects.firstOrNull()?.defaultRoom.orEmpty()) }
    var building by remember { mutableStateOf(existingSlot?.building.orEmpty()) }
    var notes by remember { mutableStateOf(existingSlot?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingSlot == null) "Aggiungi Lezione" else "Modifica Lezione", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Materia", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    subjects.forEach { s ->
                        FilterChip(
                            selected = subjectId == s.id,
                            onClick = {
                                subjectId = s.id
                                if (room.isBlank()) room = s.defaultRoom
                            },
                            label = { Text(s.name) }
                        )
                    }
                }
                Text("Giorno", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d ->
                        FilterChip(selected = dayOfWeek == d, onClick = { dayOfWeek = d }, label = { Text(italianDayName(d, short = true)) })
                    }
                }
                Text("Preset orario rapido", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("08:15" to "09:15", "09:15" to "10:15", "10:30" to "11:30", "11:30" to "12:30", "14:00" to "16:00").forEach { (s, e) ->
                        FilterChip(selected = startText == s && endText == e, onClick = { startText = s; endText = e }, label = { Text("$s–$e") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startText, onValueChange = { startText = it }, label = { Text("Inizio (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endText, onValueChange = { endText = it }, label = { Text("Fine (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Frequenza settimane", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WeekPattern.entries.forEach { p ->
                        FilterChip(selected = pattern == p, onClick = { pattern = p }, label = { Text(p.shortIt) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Aula") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = building, onValueChange = { building = it }, label = { Text("Edificio / Ala") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note (opzionale)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = subjectId.isNotBlank(),
                onClick = {
                    fun parseMin(str: String, fallback: Int): Int {
                        val parts = str.trim().split(":")
                        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return fallback
                        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        return h * 60 + m
                    }
                    val startMin = parseMin(startText, 8 * 60 + 15)
                    val endMin = parseMin(endText, startMin + 60).coerceAtLeast(startMin + 15)
                    onSave(
                        (existingSlot ?: TimetableSlotEntity(
                            id = UUID.randomUUID().toString(),
                            careerId = careerId,
                            subjectId = subjectId,
                            dayOfWeek = dayOfWeek,
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin
                        )).copy(
                            subjectId = subjectId,
                            dayOfWeek = dayOfWeek,
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin,
                            weekPattern = pattern,
                            room = room.trim(),
                            building = building.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            ) {
                Text(if (existingSlot == null) "Aggiungi" else "Salva")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
fun AddEditPartialExamDialog(
    careerId: String,
    examId: String,
    defaultIndex: Int = 1,
    existing: PartialExamEntity? = null,
    onDismiss: () -> Unit,
    onSave: (PartialExamEntity) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "${defaultIndex}° Esonero") }
    var scoreText by remember { mutableStateOf(existing?.score?.toString() ?: "27") }
    var weightText by remember { mutableStateOf(existing?.weightPercent?.toInt()?.toString() ?: "50") }
    var dateText by remember {
        mutableStateOf(
            LocalDate.ofEpochDay(existing?.dateEpochDay ?: LocalDate.now().toEpochDay())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        )
    }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nuova Prova Parziale" else "Modifica Prova Parziale", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titolo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = scoreText, onValueChange = { scoreText = it }, label = { Text("Voto (0–30)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = weightText, onValueChange = { weightText = it }, label = { Text("Peso %") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Data (gg/mm/aaaa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note (opzionale)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val s = parseFiniteDouble(scoreText)?.coerceIn(0.0, 30.0) ?: 24.0
                val w = parsePositiveFiniteDouble(weightText)?.coerceIn(1.0, 100.0) ?: 50.0
                val epoch = runCatching { LocalDate.parse(dateText.trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy")).toEpochDay() }
                    .getOrDefault(existing?.dateEpochDay ?: LocalDate.now().toEpochDay())
                onSave(
                    (existing ?: PartialExamEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = careerId,
                        examId = examId,
                        title = title.trim().ifBlank { "Prova parziale" },
                        score = s,
                        weightPercent = w,
                        dateEpochDay = epoch
                    )).copy(
                        title = title.trim().ifBlank { "Prova parziale" },
                        score = s,
                        weightPercent = w,
                        dateEpochDay = epoch,
                        notes = notes.trim()
                    )
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditTodoDialog(
    careerId: String,
    subjects: List<SubjectEntity>,
    existing: StudentTodoEntity? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (StudentTodoEntity) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var subjectId by remember { mutableStateOf(existing?.subjectId) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 1) }
    var isPinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var isBrainDump by remember { mutableStateOf(existing?.isBrainDump ?: false) }
    var estimatedMinutes by remember { mutableIntStateOf(existing?.estimatedMinutes ?: 30) }
    var energyLevel by remember { mutableIntStateOf(existing?.energyLevel ?: 1) }
    var hasTimebox by remember { mutableStateOf(existing?.scheduledStartMinute != null) }
    var timeboxText by remember { mutableStateOf(existing?.scheduledStartMinute?.let { formatMinutes(it) } ?: "15:00") }
    var subtasksRaw by remember {
        mutableStateOf(
            com.valutami.app.domain.calculator.StudyAnalyticsCalculator.parseSubtasks(existing?.subtasksText.orEmpty())
                .joinToString("\n") { (done, txt) -> if (done) "[x] $txt" else txt }
        )
    }
    var hasDueDate by remember { mutableStateOf(existing?.dueDateEpochDay != null && !(existing.isBrainDump)) }
    var reminderMinutesBefore by remember(existing?.id) { mutableStateOf(existing?.reminderMinutesBefore) }
    var dueDateText by remember {
        mutableStateOf(
            LocalDate.ofEpochDay(existing?.dueDateEpochDay ?: LocalDate.now().toEpochDay())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nuova Attività / Brain Dump" else "Modifica Attività", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Cosa devi fare?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Salva in Brain Dump (senza data)")
                    Switch(checked = isBrainDump, onCheckedChange = {
                        isBrainDump = it
                        if (it) { hasDueDate = false; hasTimebox = false; reminderMinutesBefore = null }
                    })
                }
                if (subjects.isNotEmpty()) {
                    Text("Materia (opzionale)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = subjectId == null, onClick = { subjectId = null }, label = { Text("Generale") })
                        subjects.forEach { s ->
                            FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.shortCode) })
                        }
                    }
                }
                Text("Priorità & Energia", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Bassa", 1 to "Media", 2 to "Alta").forEach { (pVal, pLabel) ->
                        FilterChip(selected = priority == pVal, onClick = { priority = pVal }, label = { Text(pLabel) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.valutami.app.data.local.entities.EnergyLevel.entries.forEach { e ->
                        FilterChip(
                            selected = energyLevel == e.level,
                            onClick = { energyLevel = e.level },
                            label = { Text("${e.emoji} ${e.labelIt}") }
                        )
                    }
                }
                Text("Durata stimata", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        FilterChip(selected = estimatedMinutes == m, onClick = { estimatedMinutes = m }, label = { Text("${m}m") })
                    }
                }
                if (!isBrainDump) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Imposta scadenza")
                        Switch(checked = hasDueDate, onCheckedChange = {
                            hasDueDate = it
                            if (!it) reminderMinutesBefore = null
                        })
                    }
                    if (hasDueDate) {
                        OutlinedTextField(
                            value = dueDateText,
                            onValueChange = { dueDateText = it },
                            label = { Text("Data (gg/mm/aaaa)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Promemoria automatico", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExactAlarmScheduler.TODO_OFFSET_PRESETS.forEach { offset ->
                                FilterChip(
                                    selected = reminderMinutesBefore == offset,
                                    onClick = { reminderMinutesBefore = offset },
                                    label = {
                                        Text(
                                            if (offset == null) "Nessuno"
                                            else ExactAlarmScheduler.formatOffsetLabelIt(offset)
                                        )
                                    }
                                )
                            }
                        }
                        Text(
                            "Senza orario Timebox: riferimento ore 16:00.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Orario Timebox")
                        Switch(checked = hasTimebox, onCheckedChange = { hasTimebox = it })
                    }
                    if (hasTimebox) {
                        OutlinedTextField(
                            value = timeboxText,
                            onValueChange = { timeboxText = it },
                            label = { Text("Ora inizio (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                OutlinedTextField(
                    value = subtasksRaw,
                    onValueChange = { subtasksRaw = it },
                    label = { Text("Subtask (una riga ciascuno)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Appunti, pagine o dettagli") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Fissa in alto")
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }
                if (existing != null && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Elimina attività", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val dueEpoch = if (!isBrainDump && hasDueDate) {
                        runCatching { LocalDate.parse(dueDateText.trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy")).toEpochDay() }
                            .getOrNull()
                    } else null
                    val startMin = if (!isBrainDump && hasTimebox) {
                        val parts = timeboxText.trim().split(":")
                        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 15
                        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        h * 60 + m
                    } else null
                    val serializedSubtasks = subtasksRaw.lines()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString("\n") { line ->
                            if (line.startsWith("[x] ", ignoreCase = true)) "1|${line.substring(4).trim()}"
                            else "0|${line.removePrefix("[ ] ").trim()}"
                        }
                    onSave(
                        (existing ?: StudentTodoEntity(
                            id = UUID.randomUUID().toString(),
                            careerId = careerId,
                            title = title.trim()
                        )).copy(
                            subjectId = subjectId,
                            title = title.trim(),
                            notes = notes.trim(),
                            dueDateEpochDay = dueEpoch,
                            priority = priority,
                            isPinned = isPinned,
                            isBrainDump = isBrainDump,
                            estimatedMinutes = estimatedMinutes,
                            scheduledStartMinute = startMin,
                            energyLevel = energyLevel,
                            subtasksText = serializedSubtasks,
                            reminderMinutesBefore = if (!isBrainDump && hasDueDate) reminderMinutesBefore else null
                        )
                    )
                }
            ) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
