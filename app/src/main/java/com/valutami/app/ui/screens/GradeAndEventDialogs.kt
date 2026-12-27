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
import com.valutami.app.ui.components.DatePill
import com.valutami.app.ui.components.EditorSheet
import com.valutami.app.ui.components.FieldLabel
import com.valutami.app.ui.components.GradePicker
import com.valutami.app.ui.components.MoreOptions
import com.valutami.app.ui.components.SubjectPicker
import com.valutami.app.ui.components.SwitchRow
import com.valutami.app.ui.components.TimePill
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.domain.timetable.TimetableLogic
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
    titleText: String = if (existingGrade != null) "Modifica voto" else "Che voto hai preso?",
    onSaveEstimate: ((subjectId: String, periodId: String, numeric: Double, label: String, category: GradeCategory) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (subjectId: String, periodId: String, numeric: Double, label: String, category: GradeCategory, weight: Double, countsInAvg: Boolean, dateEpochDay: Long, topic: String, notes: String) -> Unit
) {
    // No subject is guessed: a grade must never land in the wrong one by accident.
    var selectedSubjectId by remember { mutableStateOf(existingGrade?.subjectId ?: initialSubjectId ?: subjects.singleOrNull()?.id.orEmpty()) }
    var dateEpochDay by remember { mutableStateOf(existingGrade?.dateEpochDay ?: initialDateEpochDay) }
    var selectedPeriodId by remember {
        mutableStateOf(
            existingGrade?.periodId
                ?: (periods.firstOrNull { dateEpochDay in it.startDateEpochDay..it.endDateEpochDay } ?: periods.firstOrNull())?.id.orEmpty()
        )
    }
    var gradeInput by remember { mutableStateOf(existingGrade?.displayLabel.orEmpty()) }
    var category by remember { mutableStateOf(existingGrade?.category ?: initialCategory) }
    var weightInput by remember { mutableStateOf(existingGrade?.weightPercent?.toInt()?.toString() ?: "100") }
    var countsInAverage by remember { mutableStateOf(existingGrade?.countsInAverage ?: true) }
    var topic by remember { mutableStateOf(existingGrade?.topic ?: initialTopic) }
    var notes by remember { mutableStateOf(existingGrade?.notes.orEmpty()) }
    var isEstimate by remember { mutableStateOf(false) }

    val parsedValue = GradeModifierParser.parse(gradeInput, career.plusModifier, career.minusModifier, career.halfModifier)

    EditorSheet(
        title = if (isEstimate) "Quanto credi di aver preso?" else titleText,
        confirmLabel = when {
            selectedSubjectId.isBlank() -> "Scegli la materia"
            parsedValue == null -> "Scegli un voto"
            isEstimate -> "Salva la stima"
            else -> "Salva ${gradeInput.trim()}"
        },
        confirmEnabled = parsedValue != null && selectedSubjectId.isNotBlank(),
        onDismiss = onDismiss,
        onConfirm = {
            parsedValue?.let { value ->
                val period = selectedPeriodId.ifBlank { "default" }
                val label = GradeModifierParser.format(value, career.plusModifier, career.minusModifier, career.halfModifier)
                if (isEstimate && onSaveEstimate != null) {
                    onSaveEstimate(selectedSubjectId, period, value, label, category)
                } else {
                    val weight = parsePositiveFiniteDouble(weightInput)?.coerceIn(1.0, 500.0) ?: 100.0
                    onSave(selectedSubjectId, period, value, label, category, weight, countsInAverage, dateEpochDay, topic.trim(), notes.trim())
                }
            }
        }
    ) {
        if (onSaveEstimate != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isEstimate, onClick = { isEstimate = false }, label = { Text("Voto vero") })
                FilterChip(selected = isEstimate, onClick = { isEstimate = true }, label = { Text("Una mia stima") })
            }
        }
        if (isEstimate) {
            Text(
                "La stima non cambia la tua media. Quando saprai il voto vero, la sostituirà.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (subjects.size > 1) SubjectPicker(subjects, selectedSubjectId, onSelect = { it?.let { id -> selectedSubjectId = id } })
        GradePicker(gradeInput, onChange = { gradeInput = it }, parsed = parsedValue, passing = career.passingGrade)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GradeCategory.entries.forEach { cat ->
                FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelIt) })
            }
        }
        if (!isEstimate) {
            DatePill(dateEpochDay, onChange = { dateEpochDay = it })
            OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Argomento (facoltativo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            MoreOptions(initiallyOpen = existingGrade != null && (!countsInAverage || weightInput != "100" || notes.isNotBlank())) {
                if (periods.size > 1) {
                    FieldLabel("Periodo")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        periods.forEach { p ->
                            FilterChip(selected = p.id == selectedPeriodId, onClick = { selectedPeriodId = p.id }, label = { Text(p.name) })
                        }
                    }
                }
                SwitchRow("Conta nella media", countsInAverage, { countsInAverage = it })
                FieldLabel("Quanto pesa")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("50" to "Metà", "100" to "Normale", "150" to "Una volta e mezza", "200" to "Doppio").forEach { (value, label) ->
                        FilterChip(selected = weightInput == value, onClick = { weightInput = value }, label = { Text(label) })
                    }
                }
                OutlinedTextField(value = weightInput, onValueChange = { weightInput = it }, label = { Text("Peso preciso (%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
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
    isNew: Boolean = existing == null,
    isUniversity: Boolean = false,
    defaultReminderOffsetsCsv: String = "60,1440",
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (AgendaEventEntity) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: if (isUniversity) AgendaEventType.ESAME else AgendaEventType.VERIFICA) }
    val offTrack = if (isUniversity) setOf(AgendaEventType.VERIFICA, AgendaEventType.INTERROGAZIONE) else setOf(AgendaEventType.ESAME, AgendaEventType.PARZIALE)
    var agendaId by remember { mutableStateOf(existing?.agendaId ?: initialAgendaId ?: agendas.firstOrNull()?.id) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 1) }
    var subjectId by remember { mutableStateOf(existing?.subjectId) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var desc by remember { mutableStateOf(existing?.description.orEmpty()) }
    var dateEpochDay by remember { mutableStateOf(existing?.dateEpochDay ?: initialDateEpochDay) }
    var startMinute by remember { mutableStateOf(existing?.startMinuteOfDay) }
    var energyLevel by remember { mutableIntStateOf(existing?.energyLevel ?: 1) }
    var estimatedMinutes by remember { mutableIntStateOf(existing?.estimatedMinutes ?: 45) }
    var selectedOffsets by remember(existing?.id, defaultReminderOffsetsCsv) {
        mutableStateOf(ExactAlarmScheduler.parseReminderOffsetsMinutes(existing?.reminderOffsetsCsv ?: defaultReminderOffsetsCsv).toSet())
    }
    var urgentCallAlert by remember(existing?.id) { mutableStateOf(existing?.urgentCallAlert ?: false) }
    // Subject and type already say enough: the title is optional.
    val automaticTitle = subjects.firstOrNull { it.id == subjectId }?.let { "${type.labelIt} di ${it.name}" }
    val finalTitle = title.trim().ifBlank { automaticTitle.orEmpty() }

    EditorSheet(
        title = if (isNew) "Nuovo impegno" else "Modifica impegno",
        confirmLabel = if (finalTitle.isBlank()) "Scegli la materia o un titolo" else if (isNew) "Aggiungi" else "Salva",
        confirmEnabled = finalTitle.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onConfirm = {
            onSave(
                (existing ?: AgendaEventEntity(
                    id = UUID.randomUUID().toString(),
                    careerId = careerId,
                    type = type,
                    title = finalTitle,
                    dateEpochDay = dateEpochDay
                )).copy(
                    agendaId = agendaId,
                    subjectId = subjectId,
                    type = type,
                    priority = priority,
                    title = finalTitle,
                    description = desc.trim(),
                    dateEpochDay = dateEpochDay,
                    startMinuteOfDay = startMinute,
                    endMinuteOfDay = startMinute?.let { (it + estimatedMinutes).coerceAtMost(23 * 60 + 59) },
                    energyLevel = energyLevel,
                    estimatedMinutes = estimatedMinutes,
                    reminderOffsetsCsv = ExactAlarmScheduler.formatReminderOffsetsCsv(selectedOffsets),
                    urgentCallAlert = urgentCallAlert
                )
            )
        }
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AgendaEventType.entries.filter { it !in offTrack || it == type }.forEach { t ->
                FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
            }
        }
        if (subjects.isNotEmpty()) {
            FieldLabel("Materia")
            SubjectPicker(subjects, subjectId, onSelect = { subjectId = it }, allowNone = true)
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (automaticTitle == null) "Titolo" else "Titolo (facoltativo)") },
            placeholder = { Text(automaticTitle ?: "Es. Portare il modulo firmato") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FieldLabel("Quando")
        DatePill(dateEpochDay, onChange = { dateEpochDay = it }, quickChoices = isNew)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            startMinute?.let { minute ->
                TimePill(minute, onChange = { startMinute = it })
                TextButton(onClick = { startMinute = null }) { Text("Togli l'ora") }
            } ?: TextButton(onClick = { startMinute = 9 * 60 }) { Text("Aggiungi un'ora") }
        }
        FieldLabel("Ricordamelo")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExactAlarmScheduler.EVENT_OFFSET_PRESETS.forEach { offset ->
                val isSelected = offset in selectedOffsets
                FilterChip(
                    selected = isSelected,
                    enabled = isSelected || selectedOffsets.size < ExactAlarmScheduler.MAX_OFFSETS_PER_EVENT,
                    onClick = { selectedOffsets = if (isSelected) selectedOffsets - offset else selectedOffsets + offset },
                    label = { Text(ExactAlarmScheduler.formatOffsetLabelIt(offset)) }
                )
            }
        }
        if (type.isGradable) {
            SwitchRow(
                "Chiamami prima della prova",
                urgentCallAlert,
                { urgentCallAlert = it },
                if (startMinute == null) "Suona a schermo intero alle 7:30" else "Suona a schermo intero 15 minuti prima"
            )
        }
        MoreOptions(initiallyOpen = !isNew && desc.isNotBlank()) {
            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Argomenti e note") }, modifier = Modifier.fillMaxWidth())
            FieldLabel("Quanto è importante")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Normale", 1 to "Importante", 2 to "Molto importante").forEach { (value, label) ->
                    FilterChip(selected = priority == value, onClick = { priority = value }, label = { Text(label) })
                }
            }
            FieldLabel("Quanto è impegnativo")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.valutami.app.data.local.entities.EnergyLevel.entries.forEach { e ->
                    FilterChip(selected = energyLevel == e.level, onClick = { energyLevel = e.level }, label = { Text(e.labelIt) })
                }
            }
            FieldLabel("Tempo che ci vorrà")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90, 120).forEach { m ->
                    FilterChip(selected = estimatedMinutes == m, onClick = { estimatedMinutes = m }, label = { Text("$m min") })
                }
            }
            if (agendas.isNotEmpty()) {
                FieldLabel("Agenda")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    agendas.forEach { ag -> FilterChip(selected = agendaId == ag.id, onClick = { agendaId = ag.id }, label = { Text(ag.name) }) }
                }
            }
        }
    }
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
    initialStartMinute: Int = 8 * 60,
    initialLengthMinutes: Int = 60,
    allSlots: List<TimetableSlotEntity> = emptyList(),
    existingSlot: TimetableSlotEntity? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (TimetableSlotEntity) -> Unit
) {
    var subjectId by remember { mutableStateOf(existingSlot?.subjectId ?: subjects.singleOrNull()?.id.orEmpty()) }
    var dayOfWeek by remember { mutableIntStateOf(existingSlot?.dayOfWeek ?: initialDayOfWeek) }
    var start by remember { mutableIntStateOf(existingSlot?.startMinuteOfDay ?: initialStartMinute) }
    var end by remember { mutableIntStateOf(existingSlot?.endMinuteOfDay ?: (initialStartMinute + initialLengthMinutes)) }
    var pattern by remember { mutableStateOf(existingSlot?.weekPattern ?: WeekPattern.EVERY_WEEK) }
    var room by remember { mutableStateOf(existingSlot?.room ?: subjects.singleOrNull()?.defaultRoom.orEmpty()) }
    var building by remember { mutableStateOf(existingSlot?.building.orEmpty()) }
    var notes by remember { mutableStateOf(existingSlot?.notes.orEmpty()) }

    val draft = (existingSlot ?: TimetableSlotEntity(
        id = remember { UUID.randomUUID().toString() },
        careerId = careerId,
        subjectId = subjectId,
        dayOfWeek = dayOfWeek,
        startMinuteOfDay = start,
        endMinuteOfDay = end
    )).copy(
        subjectId = subjectId,
        dayOfWeek = dayOfWeek,
        startMinuteOfDay = start,
        endMinuteOfDay = end,
        weekPattern = pattern,
        room = room.trim(),
        building = building.trim(),
        notes = notes.trim()
    )
    val clash = allSlots.firstOrNull { TimetableLogic.overlaps(draft, it) }

    EditorSheet(
        title = if (existingSlot == null) "Nuova lezione" else "Modifica lezione",
        confirmLabel = if (subjectId.isBlank()) "Scegli la materia" else if (existingSlot == null) "Aggiungi" else "Salva",
        confirmEnabled = subjectId.isNotBlank() && end > start,
        onDismiss = onDismiss,
        onDelete = onDelete,
        onConfirm = { onSave(draft) }
    ) {
        SubjectPicker(subjects, subjectId, onSelect = { id ->
            if (id != null) {
                val previousRoom = subjects.firstOrNull { it.id == subjectId }?.defaultRoom.orEmpty()
                subjectId = id
                if (room.isBlank() || room == previousRoom) room = subjects.firstOrNull { it.id == id }?.defaultRoom.orEmpty()
            }
        })
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..7).forEach { d ->
                FilterChip(selected = dayOfWeek == d, onClick = { dayOfWeek = d }, label = { Text(italianDayName(d, short = true)) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TimePill(start, onChange = { val length = (end - start).coerceAtLeast(15); start = it; end = (it + length).coerceAtMost(23 * 60 + 59) }, description = "Inizio")
            Text("–", style = MaterialTheme.typography.titleLarge)
            TimePill(end, onChange = { end = it }, description = "Fine")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(50 to "50 min", 55 to "55 min", 60 to "1 ora", 120 to "2 ore").forEach { (minutes, label) ->
                FilterChip(selected = end - start == minutes, onClick = { end = (start + minutes).coerceAtMost(23 * 60 + 59) }, label = { Text(label) })
            }
        }
        if (end <= start) {
            Text("La lezione deve finire dopo l'inizio.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        } else if (clash != null) {
            Text(
                "Si sovrappone a ${subjects.firstOrNull { it.id == clash.subjectId }?.name ?: "un'altra lezione"} (${formatMinutes(clash.startMinuteOfDay)}–${formatMinutes(clash.endMinuteOfDay)}).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Aula (facoltativa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoreOptions(initiallyOpen = existingSlot != null && (pattern != WeekPattern.EVERY_WEEK || building.isNotBlank() || notes.isNotBlank())) {
            FieldLabel("Si ripete")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeekPattern.entries.forEach { p ->
                    FilterChip(selected = pattern == p, onClick = { pattern = p }, label = { Text(p.labelIt) })
                }
            }
            OutlinedTextField(value = building, onValueChange = { building = it }, label = { Text("Edificio o piano") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
        }
    }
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
        title = { Text(if (existing == null) "Nuova cosa da fare" else "Modifica attività", fontWeight = FontWeight.Bold) },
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
                    Text("Senza data: salvala tra le idee")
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
                Text("Priorità e impegno richiesto", style = MaterialTheme.typography.labelMedium)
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
                            "Senza un orario, il promemoria si basa sulle 16:00.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("A un'ora precisa")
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
