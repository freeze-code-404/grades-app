package com.valutami.app.ui.screens

import com.valutami.app.domain.help.HelpTopic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import com.valutami.app.ui.components.minutesLabel
import com.valutami.app.ui.components.plainNumber
import com.valutami.app.ui.components.UniversityGradePicker
import com.valutami.app.ui.components.StepperRow
import com.valutami.app.ui.components.SliderRow
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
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
        help = if (isEstimate) HelpTopic.ESTIMATE else HelpTopic.GRADE_SIGNS,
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
    titleText: String = "Che esame hai dato?",
    onDismiss: () -> Unit,
    onSave: (UniversityExamEntity) -> Unit
) {
    var subjectId by remember { mutableStateOf(existingExam?.subjectId ?: initialSubjectId ?: subjects.singleOrNull()?.id) }
    val subject = subjects.firstOrNull { it.id == subjectId }
    val periodId by remember { mutableStateOf(existingExam?.periodId ?: periods.firstOrNull()?.id) }
    var status by remember { mutableStateOf(existingExam?.status ?: ExamStatus.SUPERATO) }
    var grade by remember { mutableStateOf(existingExam?.grade) }
    var isLode by remember { mutableStateOf(existingExam?.isLode ?: false) }
    var isIdoneita by remember { mutableStateOf(existingExam?.isIdoneita ?: false) }
    var cfu by remember(subjectId) { mutableIntStateOf(existingExam?.cfu ?: subject?.cfu ?: 6) }
    var countsInAverage by remember { mutableStateOf(existingExam?.countsInAverage ?: true) }
    var dateEpochDay by remember { mutableLongStateOf(existingExam?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var notes by remember { mutableStateOf(existingExam?.notes.orEmpty()) }
    val passed = status == ExamStatus.SUPERATO
    val missingGrade = passed && !isIdoneita && grade == null

    EditorSheet(
        title = titleText,
        help = HelpTopic.UNI_AVERAGE,
        confirmLabel = when {
            subject == null -> "Scegli l'esame"
            missingGrade -> "Scegli il voto"
            passed && !isIdoneita -> "Salva $grade" + if (isLode) " e lode" else ""
            else -> "Salva"
        },
        confirmEnabled = subject != null && !missingGrade,
        onConfirm = {
            val chosen = subject ?: return@EditorSheet
            onSave(
                (existingExam ?: UniversityExamEntity(id = UUID.randomUUID().toString(), careerId = chosen.careerId, subjectId = chosen.id)).copy(
                    periodId = periodId,
                    status = status,
                    grade = grade.takeIf { passed && !isIdoneita },
                    isLode = passed && !isIdoneita && isLode && grade == 30,
                    isIdoneita = passed && isIdoneita,
                    cfu = cfu,
                    countsInAverage = !isIdoneita && countsInAverage,
                    dateEpochDay = dateEpochDay,
                    notes = notes.trim()
                )
            )
        },
        onDismiss = onDismiss
    ) {
        if (existingExam == null && subjects.size > 1) SubjectPicker(subjects, subjectId, { subjectId = it })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExamStatus.entries.forEach { st -> FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.labelIt) }) }
        }
        if (passed) {
            if (!isIdoneita) UniversityGradePicker(grade, isLode) { g, lode -> grade = g; isLode = lode }
            SwitchRow("Idoneità, senza voto", isIdoneita, { isIdoneita = it })
        }
        StepperRow("CFU", "$cfu", onLess = { cfu-- }, onMore = { cfu++ }, canLess = cfu > 1, canMore = cfu < 60)
        FieldLabel(if (passed) "Quando l'hai dato" else "Quando pensi di darlo")
        DatePill(dateEpochDay, { dateEpochDay = it })
        MoreOptions(initiallyOpen = notes.isNotEmpty() || !countsInAverage) {
            if (passed && !isIdoneita) SwitchRow("Conta nella media", countsInAverage, { countsInAverage = it })
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
        }
    }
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
        help = HelpTopic.EVENT_REMINDERS,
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
        help = HelpTopic.WEEKS_AB,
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
    var title by remember { mutableStateOf(existing?.title ?: "${defaultIndex}° parziale") }
    var score by remember { mutableFloatStateOf(existing?.score?.toFloat() ?: 18f) }
    var scoreChosen by remember { mutableStateOf(existing != null) }
    var weight by remember { mutableFloatStateOf(existing?.weightPercent?.toFloat() ?: 50f) }
    var dateEpochDay by remember { mutableLongStateOf(existing?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    EditorSheet(
        title = if (existing == null) "Nuovo parziale" else "Modifica parziale",
        help = HelpTopic.PARTIALS,
        confirmLabel = if (scoreChosen) "Salva ${plainNumber(score.toDouble())}" else "Scegli il voto",
        confirmEnabled = scoreChosen,
        onConfirm = {
            val name = title.trim().ifBlank { "Parziale" }
            onSave(
                (existing ?: PartialExamEntity(
                    id = UUID.randomUUID().toString(), careerId = careerId, examId = examId, title = name,
                    score = score.toDouble(), dateEpochDay = dateEpochDay
                )).copy(title = name, score = score.toDouble(), weightPercent = weight.toDouble(), dateEpochDay = dateEpochDay, notes = notes.trim())
            )
        },
        onDismiss = onDismiss
    ) {
        SliderRow("Voto", if (scoreChosen) plainNumber(score.toDouble()) else "–", score, 0f..30f, 59) {
            score = Math.round(it * 2) / 2f
            scoreChosen = true
        }
        SliderRow("Quanto conta nell'esame", "${weight.toInt()}%", weight, 5f..100f, 18) { weight = Math.round(it / 5) * 5f }
        DatePill(dateEpochDay, { dateEpochDay = it })
        MoreOptions(initiallyOpen = notes.isNotEmpty()) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
        }
    }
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
    var level by remember { mutableIntStateOf(existing?.priority ?: 1) }
    var isPinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var minutes by remember { mutableIntStateOf(existing?.estimatedMinutes ?: 30) }
    // Null means "an idea without a date".
    var dueDay by remember {
        mutableStateOf(if (existing == null) LocalDate.now().toEpochDay() else existing.dueDateEpochDay.takeIf { !existing.isBrainDump })
    }
    var startMinute by remember { mutableStateOf(existing?.scheduledStartMinute) }
    var reminder by remember { mutableStateOf(existing?.reminderMinutesBefore) }
    var steps by remember { mutableStateOf(StudyAnalyticsCalculator.parseSubtasks(existing?.subtasksText.orEmpty())) }
    var newStep by remember { mutableStateOf("") }
    fun addStep() {
        if (newStep.isNotBlank()) steps = steps + (false to newStep.trim())
        newStep = ""
    }

    EditorSheet(
        title = if (existing == null) "Cosa devi fare?" else "Modifica",
        help = HelpTopic.TODOS,
        confirmLabel = if (title.isBlank()) "Scrivi cosa devi fare" else if (existing == null) "Aggiungi" else "Salva",
        confirmEnabled = title.isNotBlank(),
        onConfirm = {
            // A step typed but not confirmed is kept too.
            val allSteps = if (newStep.isBlank()) steps else steps + (false to newStep.trim())
            onSave(
                (existing ?: StudentTodoEntity(id = UUID.randomUUID().toString(), careerId = careerId, title = title.trim())).copy(
                    subjectId = subjectId,
                    title = title.trim(),
                    notes = notes.trim(),
                    dueDateEpochDay = dueDay,
                    priority = level,
                    energyLevel = level,
                    isPinned = isPinned,
                    isBrainDump = dueDay == null,
                    estimatedMinutes = minutes,
                    scheduledStartMinute = startMinute.takeIf { dueDay != null },
                    subtasksText = StudyAnalyticsCalculator.serializeSubtasks(allSteps),
                    reminderMinutesBefore = reminder.takeIf { dueDay != null }
                )
            )
        },
        onDismiss = onDismiss,
        onDelete = onDelete.takeIf { existing != null }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text("Es. Finire gli esercizi di pagina 42") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth()
        )
        if (subjects.isNotEmpty()) SubjectPicker(subjects, subjectId, { subjectId = it }, allowNone = true)

        FieldLabel("Quando")
        dueDay?.let { day -> DatePill(day, { dueDay = it }, quickChoices = true) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (dueDay == null) {
                FilterChip(selected = true, onClick = { dueDay = LocalDate.now().toEpochDay() }, label = { Text("Senza data") })
                Text("La trovi tra le idee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                startMinute?.let { TimePill(it, { m -> startMinute = m }) }
                TextButton(onClick = { startMinute = if (startMinute == null) 15 * 60 else null }) { Text(if (startMinute == null) "Aggiungi un'ora" else "Togli l'ora") }
                TextButton(onClick = { dueDay = null }) { Text("Senza data") }
            }
        }
        FieldLabel("Quanto è importante")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Poco", 1 to "Normale", 2 to "Molto").forEach { (value, label) ->
                FilterChip(selected = level == value, onClick = { level = value }, label = { Text(label) })
            }
        }
        SliderRow("Quanto ci metti", minutesLabel(minutes), minutes.toFloat(), 5f..180f, 34) { minutes = Math.round(it / 5) * 5 }

        FieldLabel("Un passo alla volta")
        steps.forEachIndexed { index, (done, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = done, onCheckedChange = { checked -> steps = steps.toMutableList().also { it[index] = checked to text } })
                Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { steps = steps.filterIndexed { i, _ -> i != index } }) { Icon(Icons.Default.Close, contentDescription = "Togli $text") }
            }
        }
        OutlinedTextField(
            value = newStep,
            onValueChange = { newStep = it },
            placeholder = { Text("Aggiungi un passo") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addStep() }),
            trailingIcon = { if (newStep.isNotBlank()) IconButton(onClick = { addStep() }) { Icon(Icons.Default.Add, contentDescription = "Aggiungi il passo") } },
            modifier = Modifier.fillMaxWidth()
        )
        MoreOptions(initiallyOpen = notes.isNotEmpty() || reminder != null) {
            if (dueDay != null) {
                FieldLabel("Ricordamelo")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExactAlarmScheduler.TODO_OFFSET_PRESETS.forEach { offset ->
                        FilterChip(
                            selected = reminder == offset,
                            onClick = { reminder = offset },
                            label = { Text(if (offset == null) "No" else ExactAlarmScheduler.formatOffsetLabelIt(offset)) }
                        )
                    }
                }
                if (startMinute == null && reminder != null) {
                    Text("Senza un'ora precisa conto dalle 16:00.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SwitchRow("Tieni in alto", isPinned, { isPinned = it })
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note, pagine, link") }, modifier = Modifier.fillMaxWidth())
        }
    }
}
